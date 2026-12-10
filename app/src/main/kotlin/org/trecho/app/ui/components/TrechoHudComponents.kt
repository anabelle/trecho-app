package org.trecho.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.trecho.app.ui.theme.BricolageFamily
import org.trecho.app.ui.theme.DmSansFamily

val AbetoInk = Color(0xFF161F1F)
val AbetoPaper = Color(0xFFFCFBF7)
val AbetoTerracotta = Color(0xFFE46743)
val AbetoSage = Color(0xFF2D7A56)

/**
 * Hand-inked cel-shaded wordmark for Trecho matching the messenger.abeto.co art direction:
 * sculptural Bricolage Grotesque ExtraBold ivory letterforms wrapped in a crisp charcoal-ink
 * sticker stroke + solid offset drop shadow, punctuated with a warm terracotta step-dot.
 * Delivers >16:1 contrast against any sky, tree foliage, or building background.
 */
@Composable
fun TrechoWordmark(
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 34.sp
) {
    val density = LocalDensity.current
    val strokePx = with(density) { 5.2.dp.toPx() }
    val baseStyle = TextStyle(
        fontFamily = BricolageFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = fontSize,
        lineHeight = fontSize * 1.05f,
        letterSpacing = (-1.1).sp,
        textDirection = TextDirection.Ltr
    )

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(
            modifier = modifier
                .graphicsLayer { rotationZ = -1.6f }
                .padding(end = 4.dp, bottom = 4.dp)
        ) {
            // Hard cel-shaded offset ink shadow (zero blurry halo — crisp for astigmatism)
            Text(
                text = "trecho.",
                style = baseStyle.copy(
                    color = AbetoInk,
                    drawStyle = Stroke(
                        width = strokePx,
                        join = StrokeJoin.Round,
                        cap = StrokeCap.Round
                    )
                ),
                modifier = Modifier.offset(x = 2.5.dp, y = 3.dp)
            )
            Text(
                text = "trecho.",
                style = baseStyle.copy(color = AbetoInk),
                modifier = Modifier.offset(x = 2.5.dp, y = 3.dp)
            )

            // Outer crisp charcoal ink contour
            Text(
                text = "trecho.",
                style = baseStyle.copy(
                    color = AbetoInk,
                    drawStyle = Stroke(
                        width = strokePx,
                        join = StrokeJoin.Round,
                        cap = StrokeCap.Round
                    )
                )
            )

            // Warm ivory letters + terracotta accent dot
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = AbetoPaper)) {
                        append("trecho")
                    }
                    withStyle(SpanStyle(color = AbetoTerracotta)) {
                        append(".")
                    }
                },
                style = baseStyle
            )
        }
    }
}

/**
 * Crisp cel-shaded outlined display text (for hero step counters floating over open sky).
 * Guarantees effortless legibility against clouds, wires, and bright turquoise sky.
 */
@Composable
fun CelOutlinedText(
    text: String,
    style: TextStyle,
    fillColor: Color = AbetoPaper,
    outlineColor: Color = AbetoInk,
    strokeWidth: Dp = 4.2.dp,
    shadowOffsetX: Dp = 2.dp,
    shadowOffsetY: Dp = 2.5.dp,
    modifier: Modifier = Modifier
) {
    val strokePx = with(LocalDensity.current) { strokeWidth.toPx() }
    Box(modifier = modifier.padding(end = shadowOffsetX, bottom = shadowOffsetY)) {
        Text(
            text = text,
            style = style.copy(
                color = outlineColor,
                drawStyle = Stroke(
                    width = strokePx,
                    join = StrokeJoin.Round,
                    cap = StrokeCap.Round
                )
            ),
            modifier = Modifier.offset(x = shadowOffsetX, y = shadowOffsetY)
        )
        Text(
            text = text,
            style = style.copy(color = outlineColor),
            modifier = Modifier.offset(x = shadowOffsetX, y = shadowOffsetY)
        )
        Text(
            text = text,
            style = style.copy(
                color = outlineColor,
                drawStyle = Stroke(
                    width = strokePx,
                    join = StrokeJoin.Round,
                    cap = StrokeCap.Round
                )
            )
        )
        Text(
            text = text,
            style = style.copy(color = fillColor)
        )
    }
}

/**
 * High-contrast Abeto-style warm-ivory ink-bordered badge with crisp hard offset shadow.
 * Eliminates thin black text floating over complex line-art backgrounds.
 */
@Composable
fun AbetoStatusPill(
    text: String,
    dotColor: Color? = AbetoTerracotta,
    modifier: Modifier = Modifier
) {
    AbetoHardShadowChip(
        shape = RoundedCornerShape(50),
        shadowOffset = 2.dp,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(
                start = if (dotColor != null) 10.dp else 13.dp,
                end = 13.dp,
                top = 6.dp,
                bottom = 6.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            if (dotColor != null) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
            }
            Text(
                text = text,
                style = TextStyle(
                    fontFamily = DmSansFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.5.sp,
                    lineHeight = 17.sp,
                    letterSpacing = (-0.1).sp
                ),
                color = AbetoInk
            )
        }
    }
}

/**
 * Reusable ink-bordered warm paper container with a crisp solid offset shadow (Abeto UI language).
 */
@Composable
fun AbetoHardShadowChip(
    shape: Shape = RoundedCornerShape(14.dp),
    shadowOffset: Dp = 2.5.dp,
    containerColor: Color = AbetoPaper,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit
) {
    Box(modifier = modifier.padding(end = shadowOffset, bottom = shadowOffset)) {
        // Hard solid offset ink shadow matching the foreground shape
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(x = shadowOffset, y = shadowOffset)
                .clip(shape)
                .background(AbetoInk)
        )

        if (onClick != null) {
            Surface(
                onClick = onClick,
                shape = shape,
                color = containerColor,
                border = BorderStroke(1.5.dp, AbetoInk)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    content = content
                )
            }
        } else {
            Surface(
                shape = shape,
                color = containerColor,
                border = BorderStroke(1.5.dp, AbetoInk)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    content = content
                )
            }
        }
    }
}
