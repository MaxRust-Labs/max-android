package dev.maxgram.app.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import dev.maxgram.app.core.prefs.ThemePreset

/**
 * Semantic palette tokens aligned with Telegram Android (`day.attheme`, `night.attheme`, `darkblue.attheme`).
 */
@Immutable
data class MaxColors(
    val chatBackground: Color,
    val listBackground: Color,
    val surfaceBar: Color,
    val surfaceCard: Color,
    val outgoingBubble: Color,
    val incomingBubble: Color,
    val accent: Color,
    val onAccent: Color,
    val unreadBadge: Color,
    val mutedBadge: Color,
    val pinnedOverlay: Color,
    val antiDeleteBorder: Color,
    val e2eeAccent: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val outgoingMetaText: Color,
    val divider: Color,
    val onlineDot: Color,
    val isDark: Boolean,
)

/**
 * Measured layout constants from Telegram Android (`DialogCell`, `ActionBar`, `MessageDrawable`, `ChatActivityEnterView`).
 */
object MaxDimens {
    val actionBarHeight = 56.dp
    val dialogTwoLineHeight = 70.dp
    val dialogThreeLineHeight = 76.dp
    val dialogAvatarStart = 11.dp
    val dialogAvatarSizeTwoLine = 52.dp
    val dialogAvatarSizeThreeLine = 56.dp
    val dialogAvatarTopTwoLine = 9.dp
    val dialogAvatarTopThreeLine = 11.dp
    val dialogMessagePaddingStart = 72.dp
    val dialogTimeEndMargin = 15.dp
    val dialogBadgeHeight = 20.67.dp
    val dialogBadgeCornerRadius = 11.5.dp
    val dialogBadgeHorizontalPadding = 6.33.dp
    val dialogBadgeEndMargin = 15.67.dp
    val dialogPinnedTimeHeight = 17.dp
    val dialogPinnedTimeRadius = 8.5.dp

    val bubbleCornerRadius = 17.dp
    val bubbleNearCornerRadius = 6.dp
    val datePillCornerRadius = 11.dp
    val composerSingleLineHeight = 44.dp
    val composerButtonSize = 44.dp
    val swipeBackEdgeThreshold = 25.2.dp
}

object MaxTypographyTokens {
    val dialogTitleTwoLine = 17.sp
    val dialogTitleThreeLine = 16.sp
    val dialogPreviewTwoLine = 16.sp
    val dialogPreviewThreeLine = 15.sp
    val dialogTime = 12.sp
    val dialogBadge = 13.sp

    val chatHeaderTitle = 17.5.sp
    val chatHeaderSubtitle = 13.5.sp
    val messageBody = 16.sp
    val messageAuthorName = 14.sp
    val messageTime = 12.sp
    val datePill = 14.sp
    val composerInput = 18.sp
}

/**
 * Motion curves and durations from Telegram Android (`CubicBezierInterpolator.java`, `DialogsItemAnimator.java`,
 * `ActionBarLayout.java`, `ChatActivityEnterView.java`, `TextMessageEnterTransition.java`).
 */
object MaxMotion {
    val DefaultEasing = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1.0f)
    val EaseOutEasing = CubicBezierEasing(0.0f, 0.0f, 0.58f, 1.0f)
    val EaseOutQuintEasing = CubicBezierEasing(0.23f, 1.0f, 0.32f, 1.0f)
    val ChatListItemEasing = CubicBezierEasing(0.1992f, 0.0106f, 0.2792f, 0.9103f)

    const val DialogItemDurationMs = 180
    const val NavigationTransitionDurationMs = 150
    const val SendMorphDurationMs = 220
    const val SendPlaneFlyDurationMs = 320
    const val SendMorphReverseDurationMs = 150
    const val TextEnterTransitionDurationMs = 250
    const val ImeSyncDurationMs = 250
    const val SwipeBackFlingMinVelocityPxPerSec = 3500f
}

/**
 * Returns the exact Dp equivalent of 1 physical pixel (matching Telegram `Theme.dividerPaint.setStrokeWidth(1)`).
 */
@Composable
fun hairlineDp(): Dp {
    val density = LocalDensity.current.density.coerceAtLeast(1f)
    return (1f / density).dp
}

private val DarkBlueColors = MaxColors(
    chatBackground = Color(0xFF151E27),
    listBackground = Color(0xFF1D2733),
    surfaceBar = Color(0xFF242D39),
    surfaceCard = Color(0xFF212D3B),
    outgoingBubble = Color(0xFF3E618A),
    incomingBubble = Color(0xFF232E3B),
    accent = Color(0xFF64B5EF),
    onAccent = Color(0xFFFFFFFF),
    unreadBadge = Color(0xFF64B5EF),
    mutedBadge = Color(0xFF3E5263),
    pinnedOverlay = Color(0x08FFFFFF),
    antiDeleteBorder = Color(0xFFFF6B6B),
    e2eeAccent = Color(0xFF34D399),
    primaryText = Color(0xFFFFFFFF),
    secondaryText = Color(0xFF7D8B99),
    outgoingMetaText = Color(0xFFBBD7F4),
    divider = Color(0x95000000),
    onlineDot = Color(0xFF4ADE80),
    isDark = true,
)

private val NightColors = MaxColors(
    chatBackground = Color(0xFF0F0F10),
    listBackground = Color(0xFF181819),
    surfaceBar = Color(0xFF232326),
    surfaceCard = Color(0xFF1E1E1E),
    outgoingBubble = Color(0xFF366CAF),
    incomingBubble = Color(0xFF1F2123),
    accent = Color(0xFF64B5EF),
    onAccent = Color(0xFFFFFFFF),
    unreadBadge = Color(0xFF399EF3),
    mutedBadge = Color(0xFF454545),
    pinnedOverlay = Color(0x0BFFFFFF),
    antiDeleteBorder = Color(0xFFFF6B6B),
    e2eeAccent = Color(0xFF34D399),
    primaryText = Color(0xFFFFFFFF),
    secondaryText = Color(0xFF868686),
    outgoingMetaText = Color(0xFFC4DCF8),
    divider = Color(0xFF000000),
    onlineDot = Color(0xFF4ADE80),
    isDark = true,
)

val LocalMaxColors = staticCompositionLocalOf { DarkBlueColors }

private val MaxShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
)

private val BaseTypography = Typography()
private val MaxTypography = BaseTypography.copy(
    titleLarge = BaseTypography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
    titleMedium = BaseTypography.titleMedium.copy(fontWeight = FontWeight.Medium),
)

@Composable
fun MaxGramTheme(
    preset: ThemePreset,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()

    val (m3Scheme, maxColors) = when (preset) {
        ThemePreset.MIDNIGHT -> {
            val colors = DarkBlueColors
            darkColorScheme(
                primary = colors.accent,
                onPrimary = colors.onAccent,
                background = colors.listBackground,
                onBackground = colors.primaryText,
                surface = colors.surfaceBar,
                onSurface = colors.primaryText,
                surfaceVariant = colors.surfaceCard,
                onSurfaceVariant = colors.secondaryText,
                primaryContainer = colors.outgoingBubble,
                onPrimaryContainer = colors.primaryText,
                secondaryContainer = colors.incomingBubble,
                onSecondaryContainer = colors.primaryText,
                outline = colors.secondaryText,
                outlineVariant = colors.divider,
            ) to colors
        }

        ThemePreset.NIGHT -> {
            val colors = NightColors
            darkColorScheme(
                primary = colors.accent,
                onPrimary = colors.onAccent,
                background = colors.listBackground,
                onBackground = colors.primaryText,
                surface = colors.surfaceBar,
                onSurface = colors.primaryText,
                surfaceVariant = colors.surfaceCard,
                onSurfaceVariant = colors.secondaryText,
                primaryContainer = colors.outgoingBubble,
                onPrimaryContainer = colors.primaryText,
                secondaryContainer = colors.incomingBubble,
                onSecondaryContainer = colors.primaryText,
                outline = colors.secondaryText,
                outlineVariant = colors.divider,
            ) to colors
        }

        ThemePreset.AMOLED -> {
            val colors = MaxColors(
                chatBackground = Color(0xFF000000),
                listBackground = Color(0xFF000000),
                surfaceBar = Color(0xFF10111B),
                surfaceCard = Color(0xFF191B29),
                outgoingBubble = Color(0xFF292C54),
                incomingBubble = Color(0xFF191B29),
                accent = Color(0xFFB8BFFF),
                onAccent = Color(0xFF101632),
                unreadBadge = Color(0xFF424995),
                mutedBadge = Color(0xFF4A5671),
                pinnedOverlay = Color(0x0BFFFFFF),
                antiDeleteBorder = Color(0xFFFF6B6B),
                e2eeAccent = Color(0xFF34D399),
                primaryText = Color(0xFFF5F7FA),
                secondaryText = Color(0xFFA9B2CC),
                outgoingMetaText = Color(0xFFC6CDF5),
                divider = Color(0xFF1F222E),
                onlineDot = Color(0xFF4ADE80),
                isDark = true,
            )
            darkColorScheme(
                primary = colors.accent,
                onPrimary = colors.onAccent,
                background = colors.listBackground,
                onBackground = colors.primaryText,
                surface = colors.surfaceBar,
                onSurface = colors.primaryText,
                surfaceVariant = colors.surfaceCard,
                onSurfaceVariant = colors.secondaryText,
                primaryContainer = colors.outgoingBubble,
                onPrimaryContainer = colors.primaryText,
                secondaryContainer = colors.incomingBubble,
                onSecondaryContainer = colors.primaryText,
                outline = colors.secondaryText,
                outlineVariant = colors.divider,
            ) to colors
        }

        ThemePreset.MONET -> {
            val dynamic = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (systemDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            } else {
                if (systemDark) darkColorScheme() else lightColorScheme()
            }
            val colors = MaxColors(
                chatBackground = dynamic.background,
                listBackground = dynamic.background,
                surfaceBar = dynamic.surfaceContainer,
                surfaceCard = dynamic.surfaceContainerHigh,
                outgoingBubble = dynamic.primaryContainer,
                incomingBubble = dynamic.surfaceContainerHigh,
                accent = dynamic.primary,
                onAccent = dynamic.onPrimary,
                unreadBadge = if (systemDark) dynamic.onPrimary else dynamic.primary,
                mutedBadge = Color(0xFF4A5671),
                pinnedOverlay = if (systemDark) Color(0x0BFFFFFF) else Color(0x06000000),
                antiDeleteBorder = dynamic.error,
                e2eeAccent = Color(0xFF10B981),
                primaryText = dynamic.onSurface,
                secondaryText = dynamic.onSurfaceVariant,
                outgoingMetaText = dynamic.onPrimaryContainer.copy(alpha = 0.72f),
                divider = dynamic.outlineVariant.copy(alpha = 0.4f),
                onlineDot = Color(0xFF22C55E),
                isDark = systemDark,
            )
            dynamic to colors
        }

        ThemePreset.DAYLIGHT -> {
            val colors = MaxColors(
                chatBackground = Color(0xFFE7EEF6),
                listBackground = Color(0xFFFFFFFF),
                surfaceBar = Color(0xFFFFFFFF),
                surfaceCard = Color(0xFFF5F6F8),
                outgoingBubble = Color(0xFFE2F5D4),
                incomingBubble = Color(0xFFFFFFFF),
                accent = Color(0xFF3E96E8),
                onAccent = Color(0xFFFFFFFF),
                unreadBadge = Color(0xFF24AEF7),
                mutedBadge = Color(0xFFB3B6B9),
                pinnedOverlay = Color(0x06000000),
                antiDeleteBorder = Color(0xFFE53935),
                e2eeAccent = Color(0xFF059669),
                primaryText = Color(0xFF333333),
                secondaryText = Color(0xFF808384),
                outgoingMetaText = Color(0xFF4C8E4B),
                divider = Color(0xFFE6E6E6),
                onlineDot = Color(0xFF22C55E),
                isDark = false,
            )
            lightColorScheme(
                primary = colors.accent,
                onPrimary = colors.onAccent,
                background = colors.listBackground,
                onBackground = colors.primaryText,
                surface = colors.surfaceBar,
                onSurface = colors.primaryText,
                surfaceVariant = colors.surfaceCard,
                onSurfaceVariant = colors.secondaryText,
                primaryContainer = colors.outgoingBubble,
                onPrimaryContainer = colors.primaryText,
                secondaryContainer = colors.incomingBubble,
                onSecondaryContainer = colors.primaryText,
                outline = colors.secondaryText,
                outlineVariant = colors.divider,
            ) to colors
        }
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !maxColors.isDark
            insetsController.isAppearanceLightNavigationBars = !maxColors.isDark
        }
    }

    CompositionLocalProvider(LocalMaxColors provides maxColors) {
        MaterialTheme(
            colorScheme = m3Scheme,
            shapes = MaxShapes,
            typography = MaxTypography,
            content = content,
        )
    }
}
