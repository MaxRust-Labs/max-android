package dev.maxgram.app.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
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

val LocalMaxColors = staticCompositionLocalOf {
    MaxColors(
        chatBackground = Color(0xFF0E1621),
        surfaceBar = Color(0xFF17212B),
        surfaceCard = Color(0xFF1D2A3A),
        outgoingBubble = Color(0xFF2B5278),
        incomingBubble = Color(0xFF182533),
        accent = Color(0xFF5EB5F7),
        onAccent = Color(0xFFFFFFFF),
        unreadBadge = Color(0xFF5EB5F7),
        mutedBadge = Color(0xFF4C5B6B),
        antiDeleteBorder = Color(0xFFFF6B6B),
        e2eeAccent = Color(0xFF34D399),
        primaryText = Color(0xFFF5F7FA),
        secondaryText = Color(0xFF8A99A8),
        outgoingMetaText = Color(0xFFA8C9E8),
        divider = Color(0xFF101923),
        onlineDot = Color(0xFF4ADE80),
        isDark = true,
    )
}

@Composable
fun MaxGramTheme(
    preset: ThemePreset,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()

    val (m3Scheme, maxColors) = when (preset) {
        ThemePreset.MIDNIGHT -> {
            val colors = MaxColors(
                chatBackground = Color(0xFF0E1621),
                surfaceBar = Color(0xFF17212B),
                surfaceCard = Color(0xFF1F2D3D),
                outgoingBubble = Color(0xFF2B5278),
                incomingBubble = Color(0xFF182533),
                accent = Color(0xFF5EB5F7),
                onAccent = Color(0xFFFFFFFF),
                unreadBadge = Color(0xFF5EB5F7),
                mutedBadge = Color(0xFF4C5B6B),
                antiDeleteBorder = Color(0xFFFF6B6B),
                e2eeAccent = Color(0xFF34D399),
                primaryText = Color(0xFFF5F7FA),
                secondaryText = Color(0xFF8A99A8),
                outgoingMetaText = Color(0xFFA8C9E8),
                divider = Color(0xFF101923),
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
                secondaryContainer = colors.incomingBubble,
            ) to colors
        }

        ThemePreset.AMOLED -> {
            val colors = MaxColors(
                chatBackground = Color(0xFF000000),
                surfaceBar = Color(0xFF0E0F12),
                surfaceCard = Color(0xFF16181D),
                outgoingBubble = Color(0xFF1D3A5C),
                incomingBubble = Color(0xFF16181D),
                accent = Color(0xFF64B5F6),
                onAccent = Color(0xFF001424),
                unreadBadge = Color(0xFF64B5F6),
                mutedBadge = Color(0xFF3E4451),
                antiDeleteBorder = Color(0xFFFF6B6B),
                e2eeAccent = Color(0xFF34D399),
                primaryText = Color(0xFFF5F7FA),
                secondaryText = Color(0xFF8B929E),
                outgoingMetaText = Color(0xFFA2C4E8),
                divider = Color(0xFF14161B),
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
                secondaryContainer = colors.incomingBubble,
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
                unreadBadge = dynamic.primary,
                mutedBadge = dynamic.outline,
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
                chatBackground = Color(0xFFECEFF4),
                surfaceBar = Color(0xFFFFFFFF),
                surfaceCard = Color(0xFFF4F6FA),
                outgoingBubble = Color(0xFFEFFDDE),
                incomingBubble = Color(0xFFFFFFFF),
                accent = Color(0xFF2AABEE),
                onAccent = Color(0xFFFFFFFF),
                unreadBadge = Color(0xFF2AABEE),
                mutedBadge = Color(0xFF9AA5B1),
                antiDeleteBorder = Color(0xFFE53935),
                e2eeAccent = Color(0xFF059669),
                primaryText = Color(0xFF111827),
                secondaryText = Color(0xFF6B7280),
                outgoingMetaText = Color(0xFF4B7F52),
                divider = Color(0xFFE5E7EB),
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
                secondaryContainer = colors.incomingBubble,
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
            content = content,
        )
    }
}
