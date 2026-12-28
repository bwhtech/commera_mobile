package com.commera.mobile.ui.features.scanner

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.imePadding
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.commera.mobile.R
import com.commera.mobile.core.catalog.CatalogRepository
import com.commera.mobile.core.catalog.CatalogRepositoryException
import com.commera.mobile.core.catalog.FlatInventorySku
import com.commera.mobile.core.catalog.StockAdjustMode
import com.commera.mobile.ui.components.AuthenticatedProductImage
import com.commera.mobile.ui.components.CommeraLoadingView
import com.commera.mobile.ui.components.MerchantCard
import com.commera.mobile.ui.components.MerchantHairlineDivider
import com.commera.mobile.ui.components.PrimaryCapsuleButton
import com.commera.mobile.ui.components.StockStepper
import com.commera.mobile.ui.components.SwatchDot
import com.commera.mobile.ui.components.ToastBanner
import com.commera.mobile.ui.components.announced
import com.commera.mobile.ui.components.asHeading
import com.commera.mobile.ui.features.orders.OrderTopBar
import com.commera.mobile.ui.features.products.StockModeSegmented
import com.commera.mobile.ui.features.products.StockPreviewText
import com.commera.mobile.ui.features.products.formatCatalogError
import com.commera.mobile.ui.state.LocalAppSession
import com.commera.mobile.ui.theme.CommeraSpacing
import com.commera.mobile.ui.theme.CommeraThemeTokens
import com.google.zxing.BinaryBitmap
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors

@Stable
class ScanInventoryState(initialBarcode: String? = null) {
    var code by mutableStateOf(initialBarcode)
        private set
    var currentSku by mutableStateOf<FlatInventorySku?>(null)
        private set
    var isSaving by mutableStateOf(false)
        private set
    var lookupError by mutableStateOf<String?>(null)
        private set
    var needsRescan by mutableStateOf(false)
        private set
    var saveError by mutableStateOf<String?>(null)
        private set
    var mode by mutableStateOf(StockAdjustMode.ADD)
    var quantity by mutableIntStateOf(0)
    var toastMessage by mutableStateOf<String?>(null)

    val canSave: Boolean
        get() {
            val sku = currentSku ?: return false
            if (isSaving || needsRescan) return false
            return if (mode == StockAdjustMode.ADD) quantity > 0 else quantity > sku.stock
        }

    fun scan(value: String) {
        if (code != null) return
        val trimmed = value.trim()
        if (trimmed.isNotEmpty()) code = trimmed
    }

    fun reset() {
        if (isSaving) return
        code = null
        currentSku = null
        needsRescan = false
        lookupError = null
        saveError = null
        toastMessage = null
        mode = StockAdjustMode.ADD
    }

    fun resetQuantity() {
        quantity = if (mode == StockAdjustMode.ADD) 1 else (currentSku?.stock ?: 0)
        if (!needsRescan) saveError = null
    }

    suspend fun lookup(repository: CatalogRepository) {
        val currentCode = code ?: return
        currentSku = null
        needsRescan = false
        lookupError = null
        try {
            val result = repository.lookupSKU(currentCode)
                ?: throw CatalogRepositoryException.SkuNotFound(currentCode)
            currentSku = result
            resetQuantity()
        } catch (e: Exception) {
            lookupError = formatCatalogError(e)
        }
    }

    suspend fun submit(repository: CatalogRepository) {
        val sku = currentSku ?: return
        val activeCode = code ?: return
        if (!canSave) return

        isSaving = true
        var sendingReceipt = false
        saveError = null
        try {
            // Commera accepts positive stock receipts; verify baseline before converting exact count.
            if (mode == StockAdjustMode.SET_EXACT) {
                val latest = repository.lookupSKU(activeCode)
                if (latest == null || latest.itemCode != sku.itemCode) {
                    currentSku = null
                    lookupError = "This code has changed. Scan the item again."
                    return
                }
                if (latest.stock != sku.stock) {
                    currentSku = latest
                    resetQuantity()
                    saveError = "Stock changed to ${latest.stock}. Review the new count before saving."
                    return
                }
            }
            sendingReceipt = true
            val updated = repository.adjustStock(sku, mode, quantity)
            currentSku = updated
            mode = StockAdjustMode.SET_EXACT
            resetQuantity()
            toastMessage = "Stock updated · ${updated.stock} in stock"
        } catch (e: Exception) {
            needsRescan = sendingReceipt
            saveError = if (sendingReceipt) {
                "${formatCatalogError(e)} Scan again to check the current stock before retrying."
            } else {
                formatCatalogError(e)
            }
        } finally {
            isSaving = false
        }
    }
}

@Composable
fun ScanInventoryScreen(
    initialBarcode: String? = null,
    onBack: () -> Unit,
    onEditProduct: (listingId: String, focusSku: String) -> Unit,
    onCatalogMutated: () -> Unit = {},
) {
    val session = LocalAppSession.current
    val colors = CommeraThemeTokens.colors
    val scope = rememberCoroutineScope()
    val state = remember(initialBarcode) { ScanInventoryState(initialBarcode) }

    LaunchedEffect(state.code) {
        if (state.code != null) {
            state.lookup(session.makeCatalogRepository())
        }
    }

    LaunchedEffect(state.toastMessage) {
        if (state.toastMessage != null) {
            onCatalogMutated()
            delay(2400)
            state.toastMessage = null
        }
    }

    Scaffold(
        modifier = Modifier.imePadding(),
        containerColor = colors.surface,
        topBar = { OrderTopBar(title = "Scan inventory", onBack = onBack) },
        bottomBar = {
            if (state.currentSku != null) {
                Surface(color = colors.surface, modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .navigationBarsPadding()
                            .padding(horizontal = CommeraSpacing.xl, vertical = 10.dp),
                    ) {
                        PrimaryCapsuleButton(
                            title = if (state.mode == StockAdjustMode.ADD) "Add stock" else "Update stock",
                            enabled = state.canSave,
                            isLoading = state.isSaving,
                            modifier = Modifier.testTag("scannerSubmitButton"),
                            onClick = { scope.launch { state.submit(session.makeCatalogRepository()) } },
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = CommeraSpacing.lg)
                    .padding(top = CommeraSpacing.sm, bottom = CommeraSpacing.xl)
                    .alpha(if (state.isSaving) 0.7f else 1f),
                verticalArrangement = Arrangement.spacedBy(CommeraSpacing.lg),
            ) {
                val sku = state.currentSku
                when {
                    sku != null -> {
                        ScannerSkuCard(
                            sku = sku,
                            state = state,
                            onEdit = { onEditProduct(sku.variantName, sku.itemCode) },
                        )
                        ScanAgainButton(onClick = state::reset)
                    }
                    state.lookupError != null -> {
                        MerchantCard {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_commera_scan_barcode),
                                    contentDescription = null,
                                    tint = colors.sub,
                                    modifier = Modifier.size(36.dp),
                                )
                                Text(
                                    text = "Couldn't find item",
                                    color = colors.ink,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                )
                                Text(
                                    text = state.lookupError.orEmpty(),
                                    color = colors.sub,
                                    style = MaterialTheme.typography.bodyMedium,
                                    textAlign = TextAlign.Center,
                                )
                                ScanAgainButton(onClick = state::reset)
                            }
                        }
                    }
                    state.code != null -> {
                        CommeraLoadingView(title = "Finding variant", modifier = Modifier.padding(top = 60.dp))
                    }
                    else -> {
                        ScanViewfinderSection(onCode = state::scan)
                    }
                }
            }

            ToastBanner(
                message = state.toastMessage,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 16.dp),
            )
        }
    }
}

@Composable
private fun ScannerSkuCard(
    sku: FlatInventorySku,
    state: ScanInventoryState,
    onEdit: () -> Unit,
) {
    val colors = CommeraThemeTokens.colors
    MerchantCard(contentPadding = PaddingValues(CommeraSpacing.lg)) {
        Column(
            modifier = Modifier.alpha(if (state.needsRescan) 0.5f else 1f),
            verticalArrangement = Arrangement.spacedBy(CommeraSpacing.md),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(CommeraSpacing.md),
            ) {
                AuthenticatedProductImage(
                    path = sku.imagePath,
                    swatchHex = sku.swatchHex,
                    modifier = Modifier.size(52.dp),
                    cornerRadius = 12.dp,
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = sku.productTitle,
                        color = colors.ink,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (sku.optionLabel != null) SwatchDot(hex = sku.swatchHex)
                        Text(
                            text = "${sku.variantSubtitle} · ${sku.stock} in stock",
                            color = colors.sub,
                            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                TextButton(onClick = onEdit) {
                    Text("Edit", color = colors.hot, fontWeight = FontWeight.SemiBold)
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_commera_barcode),
                    contentDescription = null,
                    tint = colors.sub,
                    modifier = Modifier.size(16.dp),
                )
                val codeLabel = if (state.code == sku.itemCode) {
                    sku.itemCode
                } else {
                    "${state.code.orEmpty()} · ${sku.itemCode}"
                }
                Text(
                    text = codeLabel,
                    color = colors.sub,
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                )
            }

            MerchantHairlineDivider()

            StockModeSegmented(
                mode = state.mode,
                onSelect = { next ->
                    state.mode = next
                    state.resetQuantity()
                },
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (state.mode == StockAdjustMode.ADD) "Quantity to add" else "New on hand",
                    color = colors.ink,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f),
                )
                StockStepper(
                    value = state.quantity,
                    onValueChange = { state.quantity = it },
                    range = state.mode.minimumQuantity..99_999,
                    decreaseFloor = if (state.mode == StockAdjustMode.ADD) 1 else sku.stock,
                    label = if (state.mode == StockAdjustMode.ADD) "Quantity to add" else "Stock on hand",
                )
            }

            StockPreviewText(currentStock = sku.stock, mode = state.mode, quantity = state.quantity)

            if (state.mode == StockAdjustMode.SET_EXACT && state.quantity < sku.stock) {
                Text(
                    text = CatalogRepositoryException.StockDecreaseNotSupported.userMessage,
                    color = colors.bad,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.announced(),
                )
            } else if (state.saveError != null) {
                Text(
                    text = state.saveError.orEmpty(),
                    color = colors.bad,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.announced(),
                )
            }
        }
    }
}

@Composable
private fun ScanAgainButton(onClick: () -> Unit) {
    val colors = CommeraThemeTokens.colors
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        TextButton(onClick = onClick) {
            Icon(Icons.Default.QrCodeScanner, contentDescription = null, tint = colors.hot)
            Spacer(Modifier.size(8.dp))
            Text("Scan again", color = colors.hot, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun ScanViewfinderSection(onCode: (String) -> Unit) {
    val colors = CommeraThemeTokens.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    var cameraUnavailable by remember { mutableStateOf(false) }
    var manualCode by remember { mutableStateOf("") }
    var photoError by remember { mutableStateOf<String?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCameraPermission = granted
    }

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            photoError = null
            val decoded = decodeBarcodeFromUri(context, uri)
            if (decoded != null) {
                onCode(decoded)
            } else {
                photoError = "No barcode found. Try a clearer photo."
            }
        }
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(CommeraSpacing.lg)) {
        if (hasCameraPermission && !cameraUnavailable) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color.Black),
                contentAlignment = Alignment.Center,
            ) {
                CameraBarcodePreview(
                    onCodeDetected = onCode,
                    onUnavailable = { cameraUnavailable = true },
                    modifier = Modifier.fillMaxSize(),
                )
                ViewfinderBracketsOverlay(
                    modifier = Modifier
                        .size(width = 240.dp, height = 148.dp),
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 14.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.6f))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = "Center the barcode in the frame",
                        color = Color.White,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    )
                }
            }
        } else {
            MerchantCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(CommeraSpacing.sm),
                ) {
                    Icon(
                        imageVector = Icons.Default.CameraAlt,
                        contentDescription = null,
                        tint = colors.brand,
                        modifier = Modifier.size(40.dp),
                    )
                    Text(
                        text = if (!hasCameraPermission) "Camera access is off" else "Camera scanning unavailable",
                        color = colors.ink,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    )
                    if (!hasCameraPermission) {
                        Text(
                            text = "Allow camera access to scan barcodes.",
                            color = colors.sub,
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center,
                        )
                        PrimaryCapsuleButton(title = "Open settings", onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(
                                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                        Uri.fromParts("package", context.packageName, null),
                                    ),
                                )
                            }
                        })
                    } else {
                        Text(
                            text = "Choose a photo of a barcode or enter the code below.",
                            color = colors.sub,
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }

        Button(
            onClick = {
                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(containerColor = colors.tint, contentColor = colors.hot),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
        ) {
            Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(8.dp))
            Text("Scan from photo", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
        }

        photoError?.let { err ->
            Text(text = err, color = colors.bad, style = MaterialTheme.typography.bodySmall, modifier = Modifier.announced())
        }

        MerchantCard(contentPadding = PaddingValues(CommeraSpacing.lg)) {
            Column(verticalArrangement = Arrangement.spacedBy(CommeraSpacing.md)) {
                Text(
                    text = "Enter barcode or item code",
                    color = colors.ink,
                    modifier = Modifier.asHeading(),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 50.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.light)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_commera_barcode),
                        contentDescription = null,
                        tint = colors.sub,
                        modifier = Modifier.size(20.dp),
                    )
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (manualCode.isEmpty()) {
                            Text("Barcode or item code", color = colors.sub, style = MaterialTheme.typography.bodyLarge)
                        }
                        BasicTextField(
                            value = manualCode,
                            onValueChange = { manualCode = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.ink),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = {
                                manualCode.trim().takeIf { it.isNotEmpty() }?.let(onCode)
                            }),
                            cursorBrush = SolidColor(colors.brand),
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics { contentDescription = "Barcode or item code" }
                                .testTag("manualBarcodeField"),
                        )
                    }
                }

                val trimmed = manualCode.trim()
                PrimaryCapsuleButton(
                    title = "Find variant",
                    enabled = trimmed.isNotEmpty(),
                    modifier = Modifier.testTag("findVariantButton"),
                    onClick = { if (trimmed.isNotEmpty()) onCode(trimmed) },
                )
            }
        }
    }
}

@Composable
private fun ViewfinderBracketsOverlay(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val len = 28.dp.toPx()
        val r = 18.dp.toPx()
        val stroke = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)

        val corners = Path().apply {
            // Top-left
            moveTo(0f, len)
            lineTo(0f, r)
            quadraticTo(0f, 0f, r, 0f)
            lineTo(len, 0f)
            // Top-right
            moveTo(w - len, 0f)
            lineTo(w - r, 0f)
            quadraticTo(w, 0f, w, r)
            lineTo(w, len)
            // Bottom-right
            moveTo(w, h - len)
            lineTo(w, h - r)
            quadraticTo(w, h, w - r, h)
            lineTo(w - len, h)
            // Bottom-left
            moveTo(len, h)
            lineTo(r, h)
            quadraticTo(0f, h, 0f, h - r)
            lineTo(0f, h - len)
        }
        drawPath(corners, color = Color.White, style = stroke)
    }
}

@Composable
private fun CameraBarcodePreview(
    onCodeDetected: (String) -> Unit,
    onUnavailable: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val executor = remember { Executors.newSingleThreadExecutor() }
    val reader = remember { MultiFormatReader() }

    DisposableEffect(Unit) {
        onDispose { executor.shutdown() }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            val previewView = PreviewView(ctx)
            val providerFuture = ProcessCameraProvider.getInstance(ctx)
            providerFuture.addListener(
                {
                    try {
                        val cameraProvider = providerFuture.get()
                        val preview = Preview.Builder().build().also {
                            it.surfaceProvider = previewView.surfaceProvider
                        }
                        val analysis = ImageAnalysis.Builder()
                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                            .build()
                        analysis.setAnalyzer(executor) { imageProxy ->
                            decodeCameraFrame(imageProxy, reader)?.let { code ->
                                ContextCompat.getMainExecutor(ctx).execute { onCodeDetected(code) }
                            }
                            imageProxy.close()
                        }
                        cameraProvider.unbindAll()
                        cameraProvider.bindToLifecycle(
                            lifecycleOwner,
                            CameraSelector.DEFAULT_BACK_CAMERA,
                            preview,
                            analysis,
                        )
                    } catch (_: Exception) {
                        onUnavailable()
                    }
                },
                ContextCompat.getMainExecutor(ctx),
            )
            previewView
        },
    )
}

private fun decodeCameraFrame(image: ImageProxy, reader: MultiFormatReader): String? {
    val plane = image.planes.firstOrNull() ?: return null
    val buffer = plane.buffer
    val data = ByteArray(buffer.remaining())
    buffer.get(data)
    val source = PlanarYUVLuminanceSource(
        data,
        plane.rowStride,
        image.height,
        0,
        0,
        image.width,
        image.height,
        false,
    )
    return runCatching {
        reader.decodeWithState(BinaryBitmap(HybridBinarizer(source))).text
    }.getOrNull()?.takeIf { it.isNotEmpty() }
}

private suspend fun decodeBarcodeFromUri(context: android.content.Context, uri: Uri): String? =
    withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            } ?: return@withContext null
            val pixels = IntArray(bitmap.width * bitmap.height)
            bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
            val source = RGBLuminanceSource(bitmap.width, bitmap.height, pixels)
            MultiFormatReader().decode(BinaryBitmap(HybridBinarizer(source))).text
        }.getOrNull()?.takeIf { it.isNotEmpty() }
    }
