package com.commera.mobile.ui.features.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.commera.mobile.R
import com.commera.mobile.core.metrics.MetricsRange
import com.commera.mobile.ui.components.MerchantHairlineDivider
import com.commera.mobile.ui.components.MerchantSheetHeader
import com.commera.mobile.ui.theme.CommeraSpacing
import com.commera.mobile.ui.theme.CommeraThemeTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SalesPeriodSheet(
    selectedRange: MetricsRange,
    onSelect: (MetricsRange) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = CommeraThemeTokens.colors
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.paper,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = CommeraSpacing.xl)
                .padding(bottom = CommeraSpacing.xxl),
            verticalArrangement = Arrangement.spacedBy(CommeraSpacing.lg),
        ) {
            MerchantSheetHeader(title = "Sales period", onDismiss = onDismiss)

            Column {
                MetricsRange.entries.forEachIndexed { index, range ->
                    if (index > 0) MerchantHairlineDivider()
                    val selected = range == selectedRange
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clickable {
                                onSelect(range)
                                onDismiss()
                            }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = range.displayLabel,
                            color = colors.ink,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            ),
                            modifier = Modifier.weight(1f),
                        )
                        if (selected) {
                            Icon(
                                painter = painterResource(R.drawable.ic_commera_check),
                                contentDescription = "Selected",
                                tint = colors.brand,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }

            Text(
                text = "The dashed line shows the previous period.",
                color = colors.sub,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}
