package com.yupay.app.core.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import com.yupay.app.core.design.shape.YupayShapes
import com.yupay.app.core.design.spacing.AppSpacing
import com.yupay.app.core.design.typography.YupayTypography
import com.yupay.app.core.utils.MoneyUtils
import com.yupay.app.domain.model.ProductUnit
import java.math.BigDecimal

@Composable
fun YupayPriceText(
    amount: BigDecimal,
    modifier: Modifier = Modifier,
    style: TextStyle = YupayTypography.PriceRow,
    color: Color = MaterialTheme.colorScheme.onSurface,
) {
    Text(
        text = MoneyUtils.formatPen(amount),
        style = style,
        color = color,
        maxLines = 1,
        modifier = modifier,
    )
}

@Composable
fun YupayUnitLabel(
    unit: ProductUnit,
    modifier: Modifier = Modifier,
) {
    Text(
        text = unit.code,
        style = YupayTypography.UnitLabel,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier
            .background(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = YupayShapes.ExtraSmall,
            )
            .padding(horizontal = AppSpacing.Xs, vertical = AppSpacing.Xxs),
    )
}

@Composable
fun YupayDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(
        modifier = modifier,
        thickness = AppSpacing.DividerThickness,
        color = MaterialTheme.colorScheme.outlineVariant,
    )
}
