package com.yupay.app.core.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Original minimal vector icon family for YupayApp (clean-room implementation).
 */
object YupayIcons {
    private const val STROKE_WIDTH = 2.0f
    private val strokeColor = SolidColor(Color.Black)

    /** Price tag icon for the Precios destination. */
    val Prices: ImageVector by lazy {
        ImageVector.Builder(
            name = "yupay_prices",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = strokeColor,
                strokeLineWidth = STROKE_WIDTH,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4f, 12.2f)
                verticalLineTo(5.5f)
                curveTo(4f, 4.67f, 4.67f, 4f, 5.5f, 4f)
                horizontalLineTo(12.2f)
                lineTo(19.6f, 11.4f)
                curveTo(20.15f, 11.95f, 20.15f, 12.85f, 19.6f, 13.4f)
                lineTo(13.4f, 19.6f)
                curveTo(12.85f, 20.15f, 11.95f, 20.15f, 11.4f, 19.6f)
                lineTo(4f, 12.2f)
                close()
                // Tag hole
                moveTo(8.5f, 8.5f)
                arcToRelative(0.8f, 0.8f, 0f, isMoreThanHalf = true, isPositiveArc = true, 0.01f, 0f)
            }
        }.build()
    }

    /** Receipt / list icon for the Pedidos destination. */
    val Orders: ImageVector by lazy {
        ImageVector.Builder(
            name = "yupay_orders",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = strokeColor,
                strokeLineWidth = STROKE_WIDTH,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(6f, 4.5f)
                curveTo(6f, 3.95f, 6.45f, 3.5f, 7f, 3.5f)
                horizontalLineTo(17f)
                curveTo(17.55f, 3.5f, 18f, 3.95f, 18f, 4.5f)
                verticalLineTo(20.5f)
                lineTo(15.5f, 18.8f)
                lineTo(13.2f, 20.5f)
                lineTo(10.8f, 18.8f)
                lineTo(8.5f, 20.5f)
                lineTo(6f, 18.8f)
                close()
                // Receipt lines
                moveTo(9.2f, 8.5f)
                horizontalLineTo(14.8f)
                moveTo(9.2f, 12.2f)
                horizontalLineTo(14.8f)
                moveTo(9.2f, 15.8f)
                horizontalLineTo(12.4f)
            }
        }.build()
    }

    /** Simple person badge icon for switching active worker. */
    val Worker: ImageVector by lazy {
        ImageVector.Builder(
            name = "yupay_worker",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = strokeColor,
                strokeLineWidth = STROKE_WIDTH,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 11.5f)
                arcToRelative(3.5f, 3.5f, 0f, isMoreThanHalf = true, isPositiveArc = false, 0f, -7f)
                arcToRelative(3.5f, 3.5f, 0f, isMoreThanHalf = true, isPositiveArc = false, 0f, 7f)
                moveTo(5.5f, 19.5f)
                curveTo(5.5f, 16.4f, 8.4f, 14.5f, 12f, 14.5f)
                curveTo(15.6f, 14.5f, 18.5f, 16.4f, 18.5f, 19.5f)
            }
        }.build()
    }
}
