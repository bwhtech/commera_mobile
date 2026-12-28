package com.commera.mobile.ui.features.orders

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.commera.mobile.R
import com.commera.mobile.core.orders.DeliveryCollectionOption
import com.commera.mobile.core.orders.OrderDetail
import com.commera.mobile.core.orders.OrderPackage
import com.commera.mobile.core.orders.OrderPaymentFilter
import com.commera.mobile.core.orders.OrderSortOption
import com.commera.mobile.core.orders.OrdersRepository
import com.commera.mobile.core.orders.PaymentMethodOption
import com.commera.mobile.core.support.CurrencyFormatter
import com.commera.mobile.ui.components.MerchantHairlineDivider
import com.commera.mobile.ui.components.MerchantSheetHeader
import com.commera.mobile.ui.components.PrimaryCapsuleButton
import com.commera.mobile.ui.theme.CommeraSpacing
import com.commera.mobile.ui.theme.CommeraThemeTokens
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrderSortSheet(
    selected: OrderSortOption,
    onSelect: (OrderSortOption) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = CommeraThemeTokens.colors
    ModalBottomSheet(
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        onDismissRequest = onDismiss,
        containerColor = colors.paper,
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = CommeraSpacing.xl)
                .padding(bottom = CommeraSpacing.xxl),
            verticalArrangement = Arrangement.spacedBy(CommeraSpacing.sm),
        ) {
            MerchantSheetHeader(title = "Sort orders", onDismiss = onDismiss)
            OrderSortOption.entries.forEachIndexed { idx, option ->
                if (idx > 0) MerchantHairlineDivider()
                OrderChoiceRow(
                    title = option.title,
                    isSelected = option == selected,
                    onClick = {
                        onSelect(option)
                        onDismiss()
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrderPaymentFilterSheet(
    selected: OrderPaymentFilter,
    onSelect: (OrderPaymentFilter) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = CommeraThemeTokens.colors
    ModalBottomSheet(
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        onDismissRequest = onDismiss,
        containerColor = colors.paper,
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = CommeraSpacing.xl)
                .padding(bottom = CommeraSpacing.xxl),
            verticalArrangement = Arrangement.spacedBy(CommeraSpacing.sm),
        ) {
            MerchantSheetHeader(title = "Payment status", onDismiss = onDismiss)
            OrderPaymentFilter.entries.forEachIndexed { idx, option ->
                if (idx > 0) MerchantHairlineDivider()
                OrderChoiceRow(
                    title = option.title,
                    isSelected = option == selected,
                    onClick = {
                        onSelect(option)
                        onDismiss()
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MarkPaidSheet(
    order: OrderDetail,
    repository: OrdersRepository,
    onPaid: (OrderDetail) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = CommeraThemeTokens.colors
    val scope = rememberCoroutineScope()
    var method by remember { mutableStateOf(PaymentMethodOption.defaultForCurrency(order.currency)) }
    var isSubmitting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        containerColor = colors.paper,
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = CommeraSpacing.xl)
                .padding(bottom = CommeraSpacing.xxl),
            verticalArrangement = Arrangement.spacedBy(CommeraSpacing.md),
        ) {
            MerchantSheetHeader(title = "Mark as paid?", onDismiss = { if (!isSubmitting) onDismiss() })

            val dueText = CurrencyFormatter.format(order.amountDue, order.currency)
            Text(
                text = "Confirm you received $dueText from ${order.customerName} for order ${order.displayNumber}.",
                color = colors.ink,
                style = MaterialTheme.typography.bodyLarge,
            )

            Text(
                text = "Payment method",
                color = colors.sub,
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(top = CommeraSpacing.sm),
            )

            Column {
                PaymentMethodOption.entries.forEachIndexed { idx, option ->
                    if (idx > 0) MerchantHairlineDivider()
                    OrderChoiceRow(
                        title = option.title,
                        isSelected = option == method,
                        onClick = { method = option },
                    )
                }
            }

            errorMessage?.let { err ->
                Text(text = err, color = colors.bad, style = MaterialTheme.typography.bodySmall)
            }

            PrimaryCapsuleButton(
                title = "Confirm payment",
                isLoading = isSubmitting,
                onClick = {
                    scope.launch {
                        isSubmitting = true
                        errorMessage = null
                        try {
                            val updated = repository.markPaid(order.name, amount = null, method = method.wireValue)
                            onPaid(updated)
                            onDismiss()
                        } catch (e: Exception) {
                            errorMessage = formatOrderError(e)
                        } finally {
                            isSubmitting = false
                        }
                    }
                },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MarkDeliveredSheet(
    order: OrderDetail,
    pkg: OrderPackage,
    repository: OrdersRepository,
    onDelivered: (OrderDetail) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = CommeraThemeTokens.colors
    val scope = rememberCoroutineScope()
    var collection by remember { mutableStateOf(DeliveryCollectionOption.CASH) }
    var isSubmitting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        containerColor = colors.paper,
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = CommeraSpacing.xl)
                .padding(bottom = CommeraSpacing.xxl),
            verticalArrangement = Arrangement.spacedBy(CommeraSpacing.md),
        ) {
            MerchantSheetHeader(
                title = "Mark Package ${pkg.packageNumber} delivered?",
                onDismiss = { if (!isSubmitting) onDismiss() },
            )

            val dueText = CurrencyFormatter.format(order.amountDue, order.currency)
            Text(
                text = "Did you collect $dueText on delivery for order ${order.displayNumber}?",
                color = colors.ink,
                style = MaterialTheme.typography.bodyLarge,
            )

            Text(
                text = "Cash on delivery",
                color = colors.sub,
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(top = CommeraSpacing.sm),
            )

            Column {
                DeliveryCollectionOption.entries.forEachIndexed { idx, option ->
                    if (idx > 0) MerchantHairlineDivider()
                    OrderChoiceRow(
                        title = option.title,
                        isSelected = option == collection,
                        onClick = { collection = option },
                    )
                }
            }

            errorMessage?.let { err ->
                Text(text = err, color = colors.bad, style = MaterialTheme.typography.bodySmall)
            }

            PrimaryCapsuleButton(
                title = "Mark as delivered",
                isLoading = isSubmitting,
                onClick = {
                    scope.launch {
                        isSubmitting = true
                        errorMessage = null
                        try {
                            val updated = repository.markPackageDelivered(
                                orderId = order.name,
                                deliveryNote = pkg.deliveryNote,
                                collected = collection,
                                amount = if (collection.recordsPayment) order.amountDue else null,
                            )
                            onDelivered(updated)
                            onDismiss()
                        } catch (e: Exception) {
                            errorMessage = formatOrderError(e)
                        } finally {
                            isSubmitting = false
                        }
                    }
                },
            )
        }
    }
}

@Composable
private fun OrderChoiceRow(
    title: String,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val colors = CommeraThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .selectable(isSelected, role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            color = if (isSelected) colors.hot else colors.ink,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
            ),
            modifier = Modifier.weight(1f),
        )
        if (isSelected) {
            Icon(
                painter = painterResource(R.drawable.ic_commera_check),
                contentDescription = null,
                tint = colors.hot,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
