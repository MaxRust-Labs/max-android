package dev.maxgram.app.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Self-authored clean vector icons matching the visual silhouettes of modern chat UI controls
 * (chat bubble with plus for compose FAB, outlined camera for story/quick-camera FAB,
 * and outlined bookmark for Saved Messages).
 */
object MaxIcons {

    /** Solid rounded chat bubble with a `+` cutout (compose / new chat FAB). */
    val ChatComposePlus: ImageVector by lazy {
        ImageVector.Builder(
            name = "ChatComposePlus",
            defaultWidth = 26.dp,
            defaultHeight = 26.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                fill = SolidColor(Color.White),
                pathFillType = PathFillType.EvenOdd,
            ) {
                // Rounded bubble body with subtle bottom-left tail
                moveTo(12f, 3.2f)
                curveTo(17.1f, 3.2f, 21f, 6.75f, 21f, 11.2f)
                curveTo(21f, 15.65f, 17.1f, 19.2f, 12f, 19.2f)
                curveTo(10.5f, 19.2f, 9.05f, 18.88f, 7.8f, 18.3f)
                lineTo(4.15f, 19.65f)
                curveTo(3.62f, 19.84f, 3.12f, 19.34f, 3.33f, 18.82f)
                lineTo(4.78f, 15.32f)
                curveTo(3.66f, 14.12f, 3f, 12.71f, 3f, 11.2f)
                curveTo(3f, 6.75f, 6.9f, 3.2f, 12f, 3.2f)
                close()
                // Plus sign cutout (even-odd)
                moveTo(11.1f, 7.7f)
                lineTo(12.9f, 7.7f)
                lineTo(12.9f, 10.3f)
                lineTo(15.5f, 10.3f)
                lineTo(15.5f, 12.1f)
                lineTo(12.9f, 12.1f)
                lineTo(12.9f, 14.7f)
                lineTo(11.1f, 14.7f)
                lineTo(11.1f, 12.1f)
                lineTo(8.5f, 12.1f)
                lineTo(8.5f, 10.3f)
                lineTo(11.1f, 10.3f)
                close()
            }
        }.build()
    }

    /** Clean outlined camera icon (secondary circular FAB). */
    val CameraOutline: ImageVector by lazy {
        ImageVector.Builder(
            name = "CameraOutline",
            defaultWidth = 22.dp,
            defaultHeight = 22.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                fill = SolidColor(Color.Transparent),
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4f, 8.8f)
                curveTo(4f, 7.6f, 4.9f, 6.7f, 6.1f, 6.7f)
                lineTo(7.7f, 6.7f)
                lineTo(9.1f, 4.8f)
                curveTo(9.45f, 4.32f, 10.0f, 4.05f, 10.6f, 4.05f)
                lineTo(13.4f, 4.05f)
                curveTo(14.0f, 4.05f, 14.55f, 4.32f, 14.9f, 4.8f)
                lineTo(16.3f, 6.7f)
                lineTo(17.9f, 6.7f)
                curveTo(19.1f, 6.7f, 20f, 7.6f, 20f, 8.8f)
                lineTo(20f, 16.9f)
                curveTo(20f, 18.1f, 19.1f, 19f, 17.9f, 19f)
                lineTo(6.1f, 19f)
                curveTo(4.9f, 19f, 4f, 18.1f, 4f, 16.9f)
                close()
            }
            path(
                fill = SolidColor(Color.Transparent),
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(15.5f, 12.7f)
                arcTo(3.5f, 3.5f, 0f, true, true, 8.5f, 12.7f)
                arcTo(3.5f, 3.5f, 0f, true, true, 15.5f, 12.7f)
                close()
            }
        }.build()
    }

    /** Crisp outlined bookmark icon for Saved Messages avatar. */
    val BookmarkOutline: ImageVector by lazy {
        ImageVector.Builder(
            name = "BookmarkOutline",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                fill = SolidColor(Color.Transparent),
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(7.2f, 4.6f)
                curveTo(6.55f, 4.6f, 6f, 5.15f, 6f, 5.8f)
                lineTo(6f, 19.1f)
                curveTo(6f, 19.65f, 6.6f, 19.98f, 7.06f, 19.69f)
                lineTo(12f, 16.55f)
                lineTo(16.94f, 19.69f)
                curveTo(17.4f, 19.98f, 18f, 19.65f, 18f, 19.1f)
                lineTo(18f, 5.8f)
                curveTo(18f, 5.15f, 17.45f, 4.6f, 16.8f, 4.6f)
                close()
            }
        }.build()
    }
}
