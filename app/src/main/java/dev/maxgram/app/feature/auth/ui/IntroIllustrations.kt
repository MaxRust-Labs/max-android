package dev.maxgram.app.feature.auth.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.dp
import dev.maxgram.app.ui.theme.LocalMaxColors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Original procedural Canvas illustrations (200x150 dp) inspired by Telegram's IntroActivity
 * layout and motion rhythm. Branded for MaxGram with zero copied external assets.
 */
@Composable
fun IntroSlideIllustration(
    pageIndex: Int,
    pageOffset: Float,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMaxColors.current
    val pulse: Float
    val spin: Float
    if (reducedMotion) {
        pulse = 0.5f
        spin = 0f
    } else {
        val infinite = rememberInfiniteTransition(label = "intro_ambient_$pageIndex")
        val p by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "pulse",
        )
        val s by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 12000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "spin",
        )
        pulse = p
        spin = s
    }

    val clamped = pageOffset.coerceIn(-1f, 1f)
    val visibility = (1f - abs(clamped)).coerceIn(0f, 1f)

    Canvas(modifier = modifier.size(width = 200.dp, height = 150.dp)) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val parallaxX = clamped * 28.dp.toPx()

        translate(left = parallaxX) {
            when (pageIndex) {
                0 -> drawMaxGramEmblem(cx, cy, visibility, pulse, spin, colors.accent, colors.isDark)
                1 -> drawSpeedometer(cx, cy, visibility, pulse, colors.isDark)
                2 -> drawPrivacyBadge(cx, cy, visibility, pulse, colors.accent, colors.isDark)
                3 -> drawInfinityBubble(cx, cy, visibility, pulse, spin, colors.isDark)
                4 -> drawSafeLock(cx, cy, visibility, clamped, pulse, colors.isDark)
                5 -> drawCloudMedia(cx, cy, visibility, clamped, pulse, colors.accent, colors.isDark)
            }
        }
    }
}

private fun DrawScope.drawMaxGramEmblem(
    cx: Float,
    cy: Float,
    visibility: Float,
    pulse: Float,
    spin: Float,
    accent: Color,
    isDark: Boolean,
) {
    val baseRadius = 52.dp.toPx() * (0.92f + 0.08f * visibility)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(accent.copy(alpha = if (isDark) 0.30f else 0.20f), Color.Transparent),
            center = Offset(cx, cy),
            radius = baseRadius * (1.42f + 0.08f * pulse),
        ),
        radius = baseRadius * (1.42f + 0.08f * pulse),
        center = Offset(cx, cy),
    )

    rotate(degrees = spin * 360f, pivot = Offset(cx, cy)) {
        drawArc(
            color = accent.copy(alpha = 0.28f),
            startAngle = 20f,
            sweepAngle = 260f,
            useCenter = false,
            topLeft = Offset(cx - baseRadius * 1.18f, cy - baseRadius * 1.18f),
            size = Size(baseRadius * 2.36f, baseRadius * 2.36f),
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
        )
        val dotAngle = Math.toRadians(-35.0)
        val dx = cx + cos(dotAngle).toFloat() * baseRadius * 1.18f
        val dy = cy + sin(dotAngle).toFloat() * baseRadius * 1.18f
        drawCircle(color = Color(0xFF7FD1FF), radius = 4.dp.toPx(), center = Offset(dx, dy))
    }

    drawCircle(
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFF47B7FF), Color(0xFF1E88E5)),
            start = Offset(cx - baseRadius, cy - baseRadius),
            end = Offset(cx + baseRadius, cy + baseRadius),
        ),
        radius = baseRadius,
        center = Offset(cx, cy),
    )

    val mPath = Path().apply {
        val w = baseRadius * 0.54f
        val h = baseRadius * 0.40f
        val lift = (pulse - 0.5f) * 2.5.dp.toPx()
        moveTo(cx - w, cy + h * 0.65f + lift)
        lineTo(cx - w * 0.72f, cy - h * 0.68f + lift)
        lineTo(cx, cy + h * 0.14f + lift)
        lineTo(cx + w * 0.72f, cy - h * 0.68f + lift)
        lineTo(cx + w, cy + h * 0.65f + lift)
    }
    drawPath(
        path = mPath,
        color = Color.White,
        style = Stroke(width = 7.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.92f),
        radius = 4.2.dp.toPx(),
        center = Offset(cx, cy - baseRadius * 0.46f + (0.5f - pulse) * 2.dp.toPx()),
    )
}

private fun DrawScope.drawSpeedometer(
    cx: Float,
    cy: Float,
    visibility: Float,
    pulse: Float,
    isDark: Boolean,
) {
    val r = 52.dp.toPx()
    val ringBg = if (isDark) Color(0xFF17212B) else Color(0xFFE4ECF3)
    drawCircle(color = ringBg, radius = r + 6.dp.toPx(), center = Offset(cx, cy))
    drawCircle(color = Color(0xFFF5F7FA), radius = r, center = Offset(cx, cy))
    drawCircle(
        color = Color(0xFFDDE3EA),
        radius = r - 7.dp.toPx(),
        center = Offset(cx, cy),
        style = Stroke(width = 1.5.dp.toPx()),
    )

    val arcSweep = 115f * visibility + 16f * pulse
    drawArc(
        brush = Brush.sweepGradient(
            0.0f to Color(0xFFFF7A59),
            0.4f to Color(0xFFEB4A3F),
            1.0f to Color(0xFFFF7A59),
            center = Offset(cx, cy),
        ),
        startAngle = -110f,
        sweepAngle = arcSweep,
        useCenter = false,
        topLeft = Offset(cx - r + 10.dp.toPx(), cy - r + 10.dp.toPx()),
        size = Size((r - 10.dp.toPx()) * 2f, (r - 10.dp.toPx()) * 2f),
        style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round),
    )

    for (i in 0..8) {
        val deg = -210.0 + i * 30.0
        val rad = Math.toRadians(deg)
        val inner = r - 18.dp.toPx()
        val outer = r - 13.dp.toPx()
        drawLine(
            color = Color(0xFFBAC3CE),
            start = Offset(cx + cos(rad).toFloat() * inner, cy + sin(rad).toFloat() * inner),
            end = Offset(cx + cos(rad).toFloat() * outer, cy + sin(rad).toFloat() * outer),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }

    val needleAngle = -140f + 170f * visibility + 18f * pulse
    rotate(degrees = needleAngle, pivot = Offset(cx, cy)) {
        drawLine(
            color = Color(0xFFEB4A3F),
            start = Offset(cx, cy + 12.dp.toPx()),
            end = Offset(cx, cy - r + 14.dp.toPx()),
            strokeWidth = 4.5.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
    drawCircle(color = Color(0xFF1F2B38), radius = 7.dp.toPx(), center = Offset(cx, cy))
    drawCircle(color = Color(0xFFEB4A3F), radius = 3.dp.toPx(), center = Offset(cx, cy))
}

private fun DrawScope.drawPrivacyBadge(
    cx: Float,
    cy: Float,
    visibility: Float,
    pulse: Float,
    accent: Color,
    isDark: Boolean,
) {
    val boxSize = 98.dp.toPx()
    val topLeft = Offset(cx - boxSize / 2f, cy - boxSize / 2f)
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFFFF634B), Color(0xFFE74635)),
            start = topLeft,
            end = Offset(cx + boxSize / 2f, cy + boxSize / 2f),
        ),
        topLeft = topLeft,
        size = Size(boxSize, boxSize),
        cornerRadius = CornerRadius(24.dp.toPx(), 24.dp.toPx()),
    )

    val subtle = Color(0x33FFFFFF)
    drawCircle(color = subtle, radius = 14.dp.toPx(), center = Offset(cx + 28.dp.toPx(), cy - 28.dp.toPx()))
    drawRoundRect(
        color = subtle,
        topLeft = Offset(cx - 34.dp.toPx(), cy + 14.dp.toPx()),
        size = Size(26.dp.toPx(), 20.dp.toPx()),
        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
    )
    drawCircle(color = subtle, radius = 12.dp.toPx(), center = Offset(cx + 22.dp.toPx(), cy + 26.dp.toPx()))

    val ribbonW = 8.dp.toPx()
    drawRect(
        color = Color.White,
        topLeft = Offset(cx - ribbonW / 2f, cy - boxSize / 2f - 4.dp.toPx()),
        size = Size(ribbonW, boxSize + 8.dp.toPx()),
    )
    drawRect(
        color = Color.White,
        topLeft = Offset(cx - boxSize / 2f - 6.dp.toPx(), cy - ribbonW / 2f),
        size = Size(boxSize + 12.dp.toPx(), ribbonW),
    )

    val bowScale = 0.9f + 0.1f * visibility + 0.04f * pulse
    val loopR = 14.dp.toPx() * bowScale
    val loopStroke = Stroke(width = 6.5.dp.toPx(), cap = StrokeCap.Round)
    drawCircle(
        color = Color.White,
        radius = loopR,
        center = Offset(cx - loopR * 0.85f, cy - loopR * 0.85f),
        style = loopStroke
    )
    drawCircle(
        color = Color.White,
        radius = loopR,
        center = Offset(cx + loopR * 0.85f, cy - loopR * 0.85f),
        style = loopStroke
    )
    drawCircle(
        color = Color.White,
        radius = loopR * 0.82f,
        center = Offset(cx - loopR * 0.72f, cy + loopR * 0.72f),
        style = loopStroke
    )
    drawCircle(
        color = Color.White,
        radius = loopR * 0.82f,
        center = Offset(cx + loopR * 0.72f, cy + loopR * 0.72f),
        style = loopStroke
    )
}

private fun DrawScope.drawInfinityBubble(
    cx: Float,
    cy: Float,
    visibility: Float,
    pulse: Float,
    spin: Float,
    isDark: Boolean,
) {
    val w = 114.dp.toPx()
    val h = 76.dp.toPx()
    val bubbleTop = cy - h / 2f - 6.dp.toPx()
    val bubbleLeft = cx - w / 2f
    val bubbleColor = if (isDark) Color(0xFF335B82) else Color(0xFF426E99)

    drawRoundRect(
        color = bubbleColor,
        topLeft = Offset(bubbleLeft, bubbleTop),
        size = Size(w, h),
        cornerRadius = CornerRadius(22.dp.toPx(), 22.dp.toPx()),
    )
    val tail = Path().apply {
        moveTo(bubbleLeft + 24.dp.toPx(), bubbleTop + h - 2.dp.toPx())
        lineTo(bubbleLeft + 18.dp.toPx(), bubbleTop + h + 16.dp.toPx())
        lineTo(bubbleLeft + 44.dp.toPx(), bubbleTop + h - 2.dp.toPx())
        close()
    }
    drawPath(tail, color = bubbleColor)

    for (i in 0..10) {
        val sx = bubbleLeft + (16f + (i * 29 % 82)).dp.toPx()
        val sy = bubbleTop + (12f + (i * 19 % 52)).dp.toPx()
        val twinkle = (0.25f + 0.55f * abs(sin((spin * 2f * PI + i * 0.9))).toFloat()) * visibility
        drawCircle(color = Color.White.copy(alpha = twinkle), radius = 1.2.dp.toPx(), center = Offset(sx, sy))
    }

    val infW = 36.dp.toPx()
    val infH = 18.dp.toPx()
    val iy = bubbleTop + h / 2f
    val infPath = Path().apply {
        moveTo(cx, iy)
        cubicTo(
            cx + infW * 0.45f,
            iy - infH * 1.45f,
            cx + infW,
            iy - infH * 0.95f,
            cx + infW,
            iy,
        )
        cubicTo(
            cx + infW,
            iy + infH * 0.95f,
            cx + infW * 0.45f,
            iy + infH * 1.45f,
            cx,
            iy,
        )
        cubicTo(
            cx - infW * 0.45f,
            iy - infH * 1.45f,
            cx - infW,
            iy - infH * 0.95f,
            cx - infW,
            iy,
        )
        cubicTo(
            cx - infW,
            iy + infH * 0.95f,
            cx - infW * 0.45f,
            iy + infH * 1.45f,
            cx,
            iy,
        )
    }
    drawPath(
        path = infPath,
        color = Color.White,
        style = Stroke(width = (8.5f + 0.6f * pulse).dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
}

private fun DrawScope.drawSafeLock(
    cx: Float,
    cy: Float,
    visibility: Float,
    offset: Float,
    pulse: Float,
    isDark: Boolean,
) {
    val s = 96.dp.toPx()
    val tl = Offset(cx - s / 2f, cy - s / 2f)
    val outer = if (isDark) Color(0xFFD0D7DF) else Color(0xFFBDC7D1)
    drawRoundRect(
        color = outer,
        topLeft = tl,
        size = Size(s, s),
        cornerRadius = CornerRadius(24.dp.toPx(), 24.dp.toPx()),
    )

    val rivetInset = 12.dp.toPx()
    val rivetColor = Color(0xFF9AA4B0)
    listOf(
        Offset(tl.x + rivetInset, tl.y + rivetInset),
        Offset(tl.x + s - rivetInset, tl.y + rivetInset),
        Offset(tl.x + rivetInset, tl.y + s - rivetInset),
        Offset(tl.x + s - rivetInset, tl.y + s - rivetInset),
    ).forEach { drawCircle(color = rivetColor, radius = 3.2.dp.toPx(), center = it) }

    drawCircle(color = Color(0xFF9BA4B0), radius = 36.dp.toPx(), center = Offset(cx, cy))
    rotate(degrees = offset * 110f + pulse * 18f, pivot = Offset(cx, cy)) {
        drawCircle(
            color = Color.White,
            radius = 33.dp.toPx(),
            center = Offset(cx, cy),
            style = Stroke(width = 6.dp.toPx()),
        )
        drawLine(
            color = Color(0xFF64B5EF),
            start = Offset(cx, cy - 36.dp.toPx()),
            end = Offset(cx, cy - 28.dp.toPx()),
            strokeWidth = 3.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }

    drawCircle(color = Color(0xFFBFC6CF), radius = 17.dp.toPx() * (0.94f + 0.06f * visibility), center = Offset(cx, cy))
    val keyholeColor = Color(0xFF3E4650)
    drawCircle(color = keyholeColor, radius = 5.dp.toPx(), center = Offset(cx, cy - 3.dp.toPx()))
    val slot = Path().apply {
        moveTo(cx - 2.6.dp.toPx(), cy - 1.dp.toPx())
        lineTo(cx + 2.6.dp.toPx(), cy - 1.dp.toPx())
        lineTo(cx + 4.dp.toPx(), cy + 9.dp.toPx())
        lineTo(cx - 4.dp.toPx(), cy + 9.dp.toPx())
        close()
    }
    drawPath(slot, color = keyholeColor)
}

private fun DrawScope.drawCloudMedia(
    cx: Float,
    cy: Float,
    visibility: Float,
    offset: Float,
    pulse: Float,
    accent: Color,
    isDark: Boolean,
) {
    val cloudColor = if (isDark) Color(0xFF32AEF2) else accent
    val floatY = (pulse - 0.5f) * 5.dp.toPx()
    translate(top = floatY) {
        drawCircle(color = cloudColor, radius = 26.dp.toPx(), center = Offset(cx - 38.dp.toPx(), cy + 12.dp.toPx()))
        drawCircle(color = cloudColor, radius = 34.dp.toPx(), center = Offset(cx - 12.dp.toPx(), cy - 8.dp.toPx()))
        drawCircle(color = cloudColor, radius = 30.dp.toPx(), center = Offset(cx + 24.dp.toPx(), cy - 2.dp.toPx()))
        drawCircle(color = cloudColor, radius = 22.dp.toPx(), center = Offset(cx + 44.dp.toPx(), cy + 16.dp.toPx()))
        drawRoundRect(
            color = cloudColor,
            topLeft = Offset(cx - 44.dp.toPx(), cy + 6.dp.toPx()),
            size = Size(92.dp.toPx(), 32.dp.toPx()),
            cornerRadius = CornerRadius(16.dp.toPx(), 16.dp.toPx()),
        )

        val glyph = Color(0x550D4F7A)
        val drift = offset * 8.dp.toPx()

        drawRoundRect(
            color = glyph,
            topLeft = Offset(cx - 24.dp.toPx() - drift, cy - 10.dp.toPx()),
            size = Size(24.dp.toPx(), 18.dp.toPx()),
            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
        )
        drawCircle(
            color = cloudColor,
            radius = 5.dp.toPx(),
            center = Offset(cx - 12.dp.toPx() - drift, cy - 1.dp.toPx()),
        )

        drawRoundRect(
            color = glyph,
            topLeft = Offset(cx - 40.dp.toPx() + drift * 0.5f, cy + 16.dp.toPx()),
            size = Size(22.dp.toPx(), 15.dp.toPx()),
            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
        )

        val smileCenter = Offset(cx + 16.dp.toPx() + drift * 0.6f, cy + 16.dp.toPx())
        drawCircle(
            color = glyph,
            radius = 12.dp.toPx() * (0.94f + 0.06f * visibility),
            center = smileCenter,
            style = Stroke(width = 2.5.dp.toPx()),
        )
        drawCircle(
            color = glyph,
            radius = 1.8.dp.toPx(),
            center = Offset(smileCenter.x - 4.dp.toPx(), smileCenter.y - 3.dp.toPx())
        )
        drawCircle(
            color = glyph,
            radius = 1.8.dp.toPx(),
            center = Offset(smileCenter.x + 4.dp.toPx(), smileCenter.y - 3.dp.toPx())
        )
        drawArc(
            color = glyph,
            startAngle = 20f,
            sweepAngle = 140f,
            useCenter = false,
            topLeft = Offset(smileCenter.x - 6.dp.toPx(), smileCenter.y - 4.dp.toPx()),
            size = Size(12.dp.toPx(), 10.dp.toPx()),
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
        )

        drawRoundRect(
            color = glyph,
            topLeft = Offset(cx + 12.dp.toPx() - drift * 0.4f, cy - 22.dp.toPx()),
            size = Size(20.dp.toPx(), 14.dp.toPx()),
            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
        )
    }
}
