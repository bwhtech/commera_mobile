package com.commera.mobile.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import com.commera.mobile.R
import com.commera.mobile.ui.state.LocalAppSession
import com.commera.mobile.ui.theme.CommeraThemeTokens
import com.commera.mobile.ui.theme.parseHexColor

/**
 * Product / order thumbnail that resolves relative Frappe `/files/...` paths and attaches the
 * store's same-origin Authorization header via the session's shared Coil ImageLoader.
 */
@Composable
fun AuthenticatedProductImage(
    path: String?,
    swatchHex: String?,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 12.dp,
) {
    val session = LocalAppSession.current
    val resolvedUrl = session.resolveMediaUrl(path)
    val shape = RoundedCornerShape(cornerRadius)

    if (resolvedUrl == null) {
        ImagePlaceholder(swatchHex = swatchHex, modifier = modifier.clip(shape))
        return
    }

    val imageLoader = session.authenticatedImageLoader()
    if (imageLoader == null) {
        ImagePlaceholder(swatchHex = swatchHex, modifier = modifier.clip(shape))
        return
    }

    SubcomposeAsyncImage(
        model = resolvedUrl,
        imageLoader = imageLoader,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier.clip(shape),
        loading = {
            ImagePlaceholder(swatchHex = swatchHex, modifier = Modifier.fillMaxSize())
        },
        error = {
            ImagePlaceholder(swatchHex = swatchHex, modifier = Modifier.fillMaxSize())
        },
    )
}

@Composable
fun ImagePlaceholder(
    swatchHex: String?,
    modifier: Modifier = Modifier,
) {
    val colors = CommeraThemeTokens.colors
    val parsedSwatch = parseHexColor(swatchHex)

    if (parsedSwatch != null) {
        Box(
            modifier = modifier.background(parsedSwatch.copy(alpha = 0.22f)),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(parsedSwatch)
                    .border(1.dp, colors.ink.copy(alpha = 0.14f), CircleShape),
            )
        }
    } else {
        Box(
            modifier = modifier.background(colors.light),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_commera_package),
                contentDescription = null,
                tint = colors.sub.copy(alpha = 0.55f),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
