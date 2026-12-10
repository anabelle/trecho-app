package org.trecho.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Crisp fine-ink vector icons (1.6dp stroke) matching Trecho's ink-and-watercolor aesthetic.
 */
@Composable
fun GearIcon(
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    tint: Color = LocalContentColor.current
) {
    Canvas(modifier = modifier.size(size)) {
        val sw = this.size.minDimension * 0.088f
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val rOuter = this.size.minDimension * 0.34f
        val rTooth = this.size.minDimension * 0.44f
        val rInner = this.size.minDimension * 0.14f

        // 8 short gear teeth
        for (i in 0 until 8) {
            val angle = i * (PI / 4.0)
            val cosA = cos(angle).toFloat()
            val sinA = sin(angle).toFloat()
            drawLine(
                color = tint,
                start = Offset(cx + cosA * rOuter, cy + sinA * rOuter),
                end = Offset(cx + cosA * rTooth, cy + sinA * rTooth),
                strokeWidth = sw * 1.15f,
                cap = StrokeCap.Round
            )
        }
        drawCircle(
            color = tint,
            radius = rOuter,
            center = Offset(cx, cy),
            style = Stroke(width = sw)
        )
        drawCircle(
            color = tint,
            radius = rInner,
            center = Offset(cx, cy),
            style = Stroke(width = sw)
        )
    }
}

@Composable
fun ArrowBackIcon(
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    tint: Color = LocalContentColor.current
) {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Canvas(
        modifier = modifier
            .size(size)
            .graphicsLayer { scaleX = if (isRtl) -1f else 1f }
    ) {
        val sw = this.size.minDimension * 0.085f
        val w = this.size.width
        val h = this.size.height
        val path = Path().apply {
            moveTo(w * 0.46f, h * 0.24f)
            lineTo(w * 0.20f, h * 0.50f)
            lineTo(w * 0.46f, h * 0.76f)
        }
        drawPath(path, tint, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawLine(tint, Offset(w * 0.22f, h * 0.50f), Offset(w * 0.80f, h * 0.50f), strokeWidth = sw, cap = StrokeCap.Round)
    }
}

@Composable
fun ChevronRightIcon(
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
    tint: Color = LocalContentColor.current
) {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Canvas(
        modifier = modifier
            .size(size)
            .graphicsLayer { scaleX = if (isRtl) -1f else 1f }
    ) {
        val sw = this.size.minDimension * 0.09f
        val w = this.size.width
        val h = this.size.height
        val path = Path().apply {
            moveTo(w * 0.38f, h * 0.24f)
            lineTo(w * 0.64f, h * 0.50f)
            lineTo(w * 0.38f, h * 0.76f)
        }
        drawPath(path, tint, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun CheckStrokeIcon(
    modifier: Modifier = Modifier,
    size: Dp = 15.dp,
    tint: Color = LocalContentColor.current
) {
    Canvas(modifier = modifier.size(size)) {
        val sw = this.size.minDimension * 0.13f
        val w = this.size.width
        val h = this.size.height
        val path = Path().apply {
            moveTo(w * 0.18f, h * 0.54f)
            lineTo(w * 0.41f, h * 0.76f)
            lineTo(w * 0.84f, h * 0.28f)
        }
        drawPath(path, tint, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun CrescentMoonIcon(
    modifier: Modifier = Modifier,
    size: Dp = 15.dp,
    tint: Color = LocalContentColor.current
) {
    Canvas(modifier = modifier.size(size)) {
        val sw = this.size.minDimension * 0.11f
        val w = this.size.width
        val h = this.size.height
        val path = Path().apply {
            moveTo(w * 0.62f, h * 0.20f)
            cubicTo(w * 0.34f, h * 0.22f, w * 0.22f, h * 0.46f, w * 0.30f, h * 0.68f)
            cubicTo(w * 0.38f, h * 0.86f, w * 0.64f, h * 0.88f, w * 0.78f, h * 0.72f)
            cubicTo(w * 0.56f, h * 0.74f, w * 0.46f, h * 0.46f, w * 0.62f, h * 0.20f)
            close()
        }
        drawPath(path, tint, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun SearchStrokeIcon(
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
    tint: Color = LocalContentColor.current
) {
    Canvas(modifier = modifier.size(size)) {
        val sw = this.size.minDimension * 0.095f
        val w = this.size.width
        val h = this.size.height
        drawCircle(
            color = tint,
            radius = w * 0.28f,
            center = Offset(w * 0.44f, h * 0.44f),
            style = Stroke(width = sw)
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.65f, h * 0.65f),
            end = Offset(w * 0.84f, h * 0.84f),
            strokeWidth = sw,
            cap = StrokeCap.Round
        )
    }
}
