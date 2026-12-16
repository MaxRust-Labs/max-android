package dev.maxgram.app.ui.theme

import android.app.Activity
import android.os.Build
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
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import dev.maxgram.app.core.prefs.ThemePreset

@Immutable
data class MaxColors(
    val chatBackground: Color,
    val surfaceBar: Color,
    val surfaceCard: Color,
    val outgoingBubble: Color,
    val incomingBubble: Color,
    val accent: Color,
    val onAccent: Color,
    val unreadBadge: Color,
    val mutedBadge: Color,
    val antiDeleteBorder: Color,
    val e2eeAccent: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val outgoingMetaText: Color,
    val divider: Color,
    val onlineDot: Color,
    val isDark: Boolean,
)

private val MidnightColors = MaxColors(
    chatBackground = Color(0xFF0D1020),
    surfaceBar = Color(0xFF171B30),
    surfaceCard = Color(0xFF202742),
    outgoingBubble = Color(0xFF343667),
    incomingBubble = Color(0xFF1B223D),
    accent = Color(0xFFBEC2FF),
    onAccent = Color(0xFF1C2050),
    unreadBadge = Color(0xFF424995),
    mutedBadge = Color(0xFF4A5671),
    antiDeleteBorder = Color(0xFFFF6B6B),
    e2eeAccent = Color(0xFF34D399),
    primaryText = Color(0xFFF5F7FA),
    secondaryText = Color(0xFFAAB5D0),
    outgoingMetaText = Color(0xFFCDD2F2),
    divider = Color(0xFF323A57),
    onlineDot = Color(0xFF4ADE80),
    isDark = true,
)

val LocalMaxColors = staticCompositionLocalOf { MidnightColors }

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
            val colors = MidnightColors
            darkColorScheme(
                primary = colors.accent,
                onPrimary = colors.onAccent,
                background = colors.chatBackground,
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
                surfaceBar = Color(0xFF10111B),
                surfaceCard = Color(0xFF191B29),
                outgoingBubble = Color(0xFF292C54),
                incomingBubble = Color(0xFF191B29),
                accent = Color(0xFFB8BFFF),
                onAccent = Color(0xFF101632),
                unreadBadge = Color(0xFF424995),
                mutedBadge = Color(0xFF4A5671),
                antiDeleteBorder = Color(0xFFFF6B6B),
                e2eeAccent = Color(0xFF34D399),
                primaryText = Color(0xFFF5F7FA),
                secondaryText = Color(0xFFA9B2CC),
                outgoingMetaText = Color(0xFFC6CDF5),
                divider = Color(0xFF2C3247),
                onlineDot = Color(0xFF4ADE80),
                isDark = true,
            )
            darkColorScheme(
                primary = colors.accent,
                onPrimary = colors.onAccent,
                background = colors.chatBackground,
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
                surfaceBar = dynamic.surfaceContainer,
                surfaceCard = dynamic.surfaceContainerHigh,
                outgoingBubble = dynamic.primaryContainer,
                incomingBubble = dynamic.surfaceContainerHigh,
                accent = dynamic.primary,
                onAccent = dynamic.onPrimary,
                unreadBadge = if (systemDark) dynamic.onPrimary else dynamic.primary,
                mutedBadge = Color(0xFF4A5671),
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
                chatBackground = Color(0xFFEEF1FB),
                surfaceBar = Color(0xFFFFFFFF),
                surfaceCard = Color(0xFFE7EBF7),
                outgoingBubble = Color(0xFFDFE3FF),
                incomingBubble = Color(0xFFFFFFFF),
                accent = Color(0xFF4A50A7),
                onAccent = Color(0xFFFFFFFF),
                unreadBadge = Color(0xFF4A50A7),
                mutedBadge = Color(0xFF4A5671),
                antiDeleteBorder = Color(0xFFE53935),
                e2eeAccent = Color(0xFF059669),
                primaryText = Color(0xFF111827),
                secondaryText = Color(0xFF465574),
                outgoingMetaText = Color(0xFF475285),
                divider = Color(0xFFCAD3EB),
                onlineDot = Color(0xFF22C55E),
                isDark = false,
            )
            lightColorScheme(
                primary = colors.accent,
                onPrimary = colors.onAccent,
                background = colors.chatBackground,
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
