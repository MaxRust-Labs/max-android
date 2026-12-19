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
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import dev.maxgram.app.core.prefs.ThemePreset

/**
 * Semantic palette tokens aligned with Telegram Android 13.4.6 (`day.attheme`, `night.attheme`, `darkblue.attheme`)
 * and verified against live `BRP-NX1` captures.
 */
@Immutable
data class MaxColors(
    val chatBackground: Color,
    val listBackground: Color,
    val sectionBackground: Color,
    val surfaceBar: Color,
    val surfaceCard: Color,
    val outgoingBubble: Color,
    val incomingBubble: Color,
    val accent: Color,
    val onAccent: Color,
    val unreadBadge: Color,
    val mutedBadge: Color,
    val pinnedOverlay: Color,
    val pinnedTimePill: Color,
    val antiDeleteBorder: Color,
    val destructiveText: Color,
    val e2eeAccent: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val senderPrefixText: Color,
    val sectionHeaderText: Color,
    val outgoingMetaText: Color,
    val iconTint: Color,
    val divider: Color,
    val onlineDot: Color,
    val tabPillSelectedBg: Color,
    val tabPillSelectedText: Color,
    val tabBadgeBg: Color,
    val tabBadgeText: Color,
    val datePillBackground: Color,
    val datePillText: Color,
    val searchFieldBackground: Color,
    val glassPanelSurface: Color,
    val glassPanelBorderTop: Color,
    val glassPanelBorderBottom: Color,
    val glassPanelShadow: Color,
    val navBarSurface: Color,
    val navBarBorder: Color,
    val navBarActivePill: Color,
    val fabPrimary: Color,
    val fabSubSurface: Color,
    val selectionOverlay: Color,
    val swipeArchiveBg: Color,
    val swipePinBg: Color,
    val swipeMuteBg: Color,
    val swipeReadBg: Color,
    val swipeDeleteBg: Color,
    val scrimColor: Color,
    val isDark: Boolean,
)

/**
 * Measured layout constants from Telegram Android 13.4.6 (`DialogCell`, `ActionBar`, `MessageDrawable`,
 * `ChatActivityEnterView`, `TextSettingsCell`, `HeaderCell`, `MainTabsActivity`, `DialogsActivity`).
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
    val dialogPinnedTimeHeight = 18.dp
    val dialogPinnedTimeRadius = 9.dp

    val bubbleCornerRadius = 17.dp
    val bubbleNearCornerRadius = 6.dp
    val datePillCornerRadius = 11.dp
    val composerSingleLineHeight = 44.dp
    val composerButtonSize = 44.dp
    val swipeBackEdgeThreshold = 25.2.dp

    // TextSettingsCell / HeaderCell / ShadowSectionCell
    val settingsRowHeight = 50.dp
    val settingsHeaderHeight = 40.dp
    val settingsIconBoxSize = 28.dp
    val settingsIconBoxRadius = 8.dp
    val settingsTextStartWithIcon = 58.dp
    val settingsTextStartNoIcon = 21.dp
    val sectionGapHeight = 12.dp

    // FilterTabsView (TG 13.4.6 glass capsule pill tabs: 36 + 7 + 7 = 50 dp)
    val filterTabsBarHeight = 50.dp
    val filterTabsInnerHeight = 36.dp
    val filterTabsMarginH = 4.dp
    val filterTabsPaddingV = 7.dp
    val filterTabsCapsuleRadius = 18.dp
    val filterTabHeight = 30.dp
    val filterTabCornerRadius = 15.dp
    val filterTabCounterHeight = 17.33.dp

    // MainTabsActivity / DialogsActivity (TG 13.4.6 floating bottom navigation)
    val mainTabsHeight = 56.dp
    val mainTabsMargin = 8.dp
    val mainTabsMaxWidth = 344.dp // 328 + 8 * 2
    val mainTabsPadding = 4.dp
    val mainTabsCornerRadius = 28.dp
    val mainTabsTotalHeight = 72.dp // 56 + 8 * 2

    // FragmentSearchField (TG 13.4.6: 48 dp height, 7 dp side margin, 4 dp inner padding, 20 dp radius)
    val searchFieldHeight = 48.dp
    val searchFieldInnerPadding = 4.dp
    val searchFieldMarginH = 7.dp
    val searchPillHeight = 40.dp
    val searchPillRadius = 20.dp

    // FragmentFloatingButton (TG 13.4.6: 48 dp circles, 20 dp end margin, 14 dp bottom gap, 52 dp sub-button offset)
    val fabSize = 48.dp
    val fabEndMargin = 20.dp
    val fabBottomMargin = 14.dp
    val fabSubOffset = 52.dp

    // BlurredBackgroundProviderImpl stroke width (0.4 dp)
    val glassStrokeWidth = 0.4.dp

    // IntroActivity / LoginActivity / CustomPhoneKeyboardView / OutlineTextContainerView / BottomPagesView
    val authIntroButtonHeight = 48.dp
    val authIntroButtonMaxWidth = 320.dp
    val authIntroDotSize = 5.dp
    val authIntroDotStep = 11.dp
    val authFieldRadius = 8.dp
    val authKeypadHeight = 230.dp
    val authFabSize = 56.dp
}

object MaxTypographyTokens {
    val dialogTitleTwoLine = 16.5.sp
    val dialogTitleThreeLine = 16.sp
    val dialogPreviewTwoLine = 15.sp
    val dialogPreviewThreeLine = 14.5.sp
    val dialogTime = 12.5.sp
    val dialogBadge = 12.5.sp

    val chatHeaderTitle = 17.5.sp
    val chatHeaderSubtitle = 13.sp
    val messageBody = 16.sp
    val messageAuthorName = 14.sp
    val messageTime = 11.5.sp
    val datePill = 13.sp
    val composerInput = 17.sp

    val settingsTitle = 16.sp
    val settingsValue = 15.5.sp
    val settingsSubtitle = 13.sp
    val sectionHeader = 14.sp
    val tabLabel = 14.sp
    val navLabel = 11.sp
    val authTitle = 22.sp
    val authSubtitle = 14.5.sp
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
    const val FabToggleDurationMs = 380
    const val MainTabSwitchDurationMs = 320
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
    sectionBackground = Color(0xFF151E27),
    surfaceBar = Color(0xFF212D3B),
    surfaceCard = Color(0xFF1D2733),
    outgoingBubble = Color(0xFF3E618A),
    incomingBubble = Color(0xFF232E3B),
    accent = Color(0xFF64B5EF),
    onAccent = Color(0xFFFFFFFF),
    unreadBadge = Color(0xFF53A4DF),
    mutedBadge = Color(0xFF3D4E5E),
    pinnedOverlay = Color(0x07FFFFFF),
    pinnedTimePill = Color(0xFF2A3644),
    antiDeleteBorder = Color(0xFFFF6B6B),
    destructiveText = Color(0xFFEB5757),
    e2eeAccent = Color(0xFF34D399),
    primaryText = Color(0xFFF3F6FA),
    secondaryText = Color(0xFF7D8B99),
    senderPrefixText = Color(0xFFDCE4EC),
    sectionHeaderText = Color(0xFF6AB2F2),
    outgoingMetaText = Color(0xFFBBD7F4),
    iconTint = Color(0xFF8392A1),
    divider = Color(0x8A0B1117),
    onlineDot = Color(0xFF4ADE80),
    tabPillSelectedBg = Color(0xFF0E436F),
    tabPillSelectedText = Color(0xFF64B5EF),
    tabBadgeBg = Color(0xFF6F7985),
    tabBadgeText = Color(0xFF1D2733),
    datePillBackground = Color(0x8C0D141C),
    datePillText = Color(0xFFEAF0F6),
    searchFieldBackground = Color(0xFF2D3542),
    glassPanelSurface = Color(0xD9253141),
    glassPanelBorderTop = Color(0x06FFFFFF),
    glassPanelBorderBottom = Color(0x11FFFFFF),
    glassPanelShadow = Color(0x18000000),
    navBarSurface = Color(0xD9252E3D),
    navBarBorder = Color(0x11FFFFFF),
    navBarActivePill = Color(0x2E64B5EF),
    fabPrimary = Color(0xFF53A8E8),
    fabSubSurface = Color(0xE0253141),
    selectionOverlay = Color(0x2264B5EF),
    swipeArchiveBg = Color(0xFF5B6B7C),
    swipePinBg = Color(0xFF48A5E6),
    swipeMuteBg = Color(0xFFD98E2B),
    swipeReadBg = Color(0xFF4399E0),
    swipeDeleteBg = Color(0xFFDB5151),
    scrimColor = Color(0x60000000),
    isDark = true,
)

private val NightColors = MaxColors(
    chatBackground = Color(0xFF0E0E10),
    listBackground = Color(0xFF1A1B1E),
    sectionBackground = Color(0xFF111214),
    surfaceBar = Color(0xFF1F2024),
    surfaceCard = Color(0xFF1A1B1E),
    outgoingBubble = Color(0xFF366CAF),
    incomingBubble = Color(0xFF212226),
    accent = Color(0xFF5EB5F7),
    onAccent = Color(0xFFFFFFFF),
    unreadBadge = Color(0xFF399EF3),
    mutedBadge = Color(0xFF43454B),
    pinnedOverlay = Color(0x09FFFFFF),
    pinnedTimePill = Color(0xFF2A2C31),
    antiDeleteBorder = Color(0xFFFF6B6B),
    destructiveText = Color(0xFFEF5A5A),
    e2eeAccent = Color(0xFF34D399),
    primaryText = Color(0xFFF2F3F5),
    secondaryText = Color(0xFF8C8E94),
    senderPrefixText = Color(0xFFDADCE0),
    sectionHeaderText = Color(0xFF64B5F6),
    outgoingMetaText = Color(0xFFC4DCF8),
    iconTint = Color(0xFF8E9097),
    divider = Color(0xA6000000),
    onlineDot = Color(0xFF4ADE80),
    tabPillSelectedBg = Color(0x2E5EB5F7),
    tabPillSelectedText = Color(0xFF5EB5F7),
    tabBadgeBg = Color(0xFF5A5D66),
    tabBadgeText = Color(0xFF1A1B1E),
    datePillBackground = Color(0x88000000),
    datePillText = Color(0xFFF0F1F3),
    searchFieldBackground = Color(0xFF27282D),
    glassPanelSurface = Color(0xD9232429),
    glassPanelBorderTop = Color(0x06FFFFFF),
    glassPanelBorderBottom = Color(0x11FFFFFF),
    glassPanelShadow = Color(0x20000000),
    navBarSurface = Color(0xD9222328),
    navBarBorder = Color(0x11FFFFFF),
    navBarActivePill = Color(0x2C5EB5F7),
    fabPrimary = Color(0xFF5EB5F7),
    fabSubSurface = Color(0xE0232429),
    selectionOverlay = Color(0x225EB5F7),
    swipeArchiveBg = Color(0xFF5E626A),
    swipePinBg = Color(0xFF3F9EE5),
    swipeMuteBg = Color(0xFFD98E2B),
    swipeReadBg = Color(0xFF3A94DC),
    swipeDeleteBg = Color(0xFFE05252),
    scrimColor = Color(0x66000000),
    isDark = true,
)

private val DaylightColors = MaxColors(
    chatBackground = Color(0xFFD6E2EE),
    listBackground = Color(0xFFFFFFFF),
    sectionBackground = Color(0xFFF0F0F2),
    surfaceBar = Color(0xFFFFFFFF),
    surfaceCard = Color(0xFFFFFFFF),
    outgoingBubble = Color(0xFFEFFDDD),
    incomingBubble = Color(0xFFFFFFFF),
    accent = Color(0xFF3390EC),
    onAccent = Color(0xFFFFFFFF),
    unreadBadge = Color(0xFF3390EC),
    mutedBadge = Color(0xFFB6BAC0),
    pinnedOverlay = Color(0x07000000),
    pinnedTimePill = Color(0xFFF1F2F4),
    antiDeleteBorder = Color(0xFFE53935),
    destructiveText = Color(0xFFE53935),
    e2eeAccent = Color(0xFF059669),
    primaryText = Color(0xFF222222),
    secondaryText = Color(0xFF8A8E93),
    senderPrefixText = Color(0xFF2F3236),
    sectionHeaderText = Color(0xFF2B84DB),
    outgoingMetaText = Color(0xFF4C964A),
    iconTint = Color(0xFF7A8087),
    divider = Color(0xFFE5E5E7),
    onlineDot = Color(0xFF22C55E),
    tabPillSelectedBg = Color(0x243390EC),
    tabPillSelectedText = Color(0xFF2682DE),
    tabBadgeBg = Color(0xFFC4C9CF),
    tabBadgeText = Color(0xFFFFFFFF),
    datePillBackground = Color(0x662C3C4E),
    datePillText = Color(0xFFFFFFFF),
    searchFieldBackground = Color(0xFFF1F2F4),
    glassPanelSurface = Color(0xDBF9FAFC),
    glassPanelBorderTop = Color(0x11000000),
    glassPanelBorderBottom = Color(0x20000000),
    glassPanelShadow = Color(0x20000000),
    navBarSurface = Color(0xDBFBFBFD),
    navBarBorder = Color(0x20000000),
    navBarActivePill = Color(0x223390EC),
    fabPrimary = Color(0xFF3390EC),
    fabSubSurface = Color(0xE8FFFFFF),
    selectionOverlay = Color(0x1C3390EC),
    swipeArchiveBg = Color(0xFF9EA5AE),
    swipePinBg = Color(0xFF3898E8),
    swipeMuteBg = Color(0xFFF2992E),
    swipeReadBg = Color(0xFF3390EC),
    swipeDeleteBg = Color(0xFFE53935),
    scrimColor = Color(0x4D000000),
    isDark = false,
)

val LocalMaxColors = staticCompositionLocalOf { NightColors }

private val MaxShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
)

private val NoFontPad = PlatformTextStyle(includeFontPadding = false)
private val BaseTypography = Typography()
private val MaxTypography = BaseTypography.copy(
    titleLarge = BaseTypography.titleLarge.copy(
        fontSize = 20.sp,
        fontWeight = FontWeight.Medium,
        platformStyle = NoFontPad,
    ),
    titleMedium = BaseTypography.titleMedium.copy(
        fontSize = 16.sp,
        fontWeight = FontWeight.Medium,
        platformStyle = NoFontPad,
    ),
    bodyLarge = BaseTypography.bodyLarge.copy(
        fontSize = 16.sp,
        platformStyle = NoFontPad,
    ),
    bodyMedium = BaseTypography.bodyMedium.copy(
        fontSize = 14.5.sp,
        platformStyle = NoFontPad,
    ),
    bodySmall = BaseTypography.bodySmall.copy(
        fontSize = 12.5.sp,
        platformStyle = NoFontPad,
    ),
    labelLarge = TextStyle(
        fontSize = 14.5.sp,
        fontWeight = FontWeight.Medium,
        platformStyle = NoFontPad,
    ),
    labelMedium = TextStyle(
        fontSize = 12.5.sp,
        fontWeight = FontWeight.Medium,
        platformStyle = NoFontPad,
    ),
)

private fun MaxColors.toM3Dark() = darkColorScheme(
    primary = accent,
    onPrimary = onAccent,
    background = listBackground,
    onBackground = primaryText,
    surface = surfaceBar,
    onSurface = primaryText,
    surfaceVariant = surfaceCard,
    onSurfaceVariant = secondaryText,
    primaryContainer = outgoingBubble,
    onPrimaryContainer = primaryText,
    secondaryContainer = incomingBubble,
    onSecondaryContainer = primaryText,
    outline = secondaryText,
    outlineVariant = divider,
)

private fun MaxColors.toM3Light() = lightColorScheme(
    primary = accent,
    onPrimary = onAccent,
    background = listBackground,
    onBackground = primaryText,
    surface = surfaceBar,
    onSurface = primaryText,
    surfaceVariant = surfaceCard,
    onSurfaceVariant = secondaryText,
    primaryContainer = outgoingBubble,
    onPrimaryContainer = primaryText,
    secondaryContainer = incomingBubble,
    onSecondaryContainer = primaryText,
    outline = secondaryText,
    outlineVariant = divider,
)

@Composable
fun MaxGramTheme(
    preset: ThemePreset,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()

    val effectivePreset = if (preset == ThemePreset.SYSTEM) {
        if (systemDark) ThemePreset.NIGHT else ThemePreset.DAYLIGHT
    } else {
        preset
    }

    val (m3Scheme, maxColors) = when (effectivePreset) {
        ThemePreset.MIDNIGHT -> DarkBlueColors.toM3Dark() to DarkBlueColors
        ThemePreset.NIGHT -> NightColors.toM3Dark() to NightColors
        ThemePreset.DAYLIGHT -> DaylightColors.toM3Light() to DaylightColors

        ThemePreset.AMOLED -> {
            val colors = NightColors.copy(
                chatBackground = Color(0xFF000000),
                listBackground = Color(0xFF000000),
                sectionBackground = Color(0xFF0A0A0C),
                surfaceBar = Color(0xFF0F1014),
                surfaceCard = Color(0xFF14151A),
                outgoingBubble = Color(0xFF284F82),
                incomingBubble = Color(0xFF17181C),
                pinnedTimePill = Color(0xFF1E2026),
                searchFieldBackground = Color(0xFF1C1D22),
                glassPanelSurface = Color(0xD915161B),
                navBarSurface = Color(0xD9141519),
                fabSubSurface = Color(0xE018191E),
                divider = Color(0xFF1C1D22),
            )
            colors.toM3Dark() to colors
        }

        ThemePreset.MONET, ThemePreset.SYSTEM -> {
            val dynamic = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (systemDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            } else {
                if (systemDark) NightColors.toM3Dark() else DaylightColors.toM3Light()
            }
            val colors = MaxColors(
                chatBackground = dynamic.surfaceContainerLowest,
                listBackground = dynamic.background,
                sectionBackground = dynamic.surfaceContainerLow,
                surfaceBar = dynamic.surfaceContainer,
                surfaceCard = dynamic.surfaceContainerHigh,
                outgoingBubble = dynamic.primaryContainer,
                incomingBubble = dynamic.surfaceContainerHigh,
                accent = dynamic.primary,
                onAccent = dynamic.onPrimary,
                unreadBadge = dynamic.primary,
                mutedBadge = if (systemDark) Color(0xFF45494F) else Color(0xFFB6BAC0),
                pinnedOverlay = if (systemDark) Color(0x09FFFFFF) else Color(0x06000000),
                pinnedTimePill = dynamic.surfaceContainerHighest,
                antiDeleteBorder = dynamic.error,
                destructiveText = dynamic.error,
                e2eeAccent = if (systemDark) Color(0xFF34D399) else Color(0xFF059669),
                primaryText = dynamic.onSurface,
                secondaryText = dynamic.onSurfaceVariant,
                senderPrefixText = dynamic.onSurface,
                sectionHeaderText = dynamic.primary,
                outgoingMetaText = dynamic.onPrimaryContainer.copy(alpha = 0.72f),
                iconTint = dynamic.onSurfaceVariant,
                divider = dynamic.outlineVariant.copy(alpha = 0.45f),
                onlineDot = Color(0xFF22C55E),
                tabPillSelectedBg = dynamic.primary.copy(alpha = 0.16f),
                tabPillSelectedText = dynamic.primary,
                tabBadgeBg = dynamic.surfaceContainerHighest,
                tabBadgeText = dynamic.onSurfaceVariant,
                datePillBackground = if (systemDark) Color(0x88000000) else Color(0x662C3C4E),
                datePillText = Color(0xFFFFFFFF),
                searchFieldBackground = dynamic.surfaceContainerHigh,
                glassPanelSurface = dynamic.surfaceContainer.copy(alpha = 0.85f),
                glassPanelBorderTop = if (systemDark) Color(0x06FFFFFF) else Color(0x11000000),
                glassPanelBorderBottom = if (systemDark) Color(0x11FFFFFF) else Color(0x20000000),
                glassPanelShadow = Color(0x20000000),
                navBarSurface = dynamic.surfaceContainer.copy(alpha = 0.85f),
                navBarBorder = dynamic.outlineVariant.copy(alpha = 0.28f),
                navBarActivePill = dynamic.primary.copy(alpha = 0.18f),
                fabPrimary = dynamic.primary,
                fabSubSurface = dynamic.surfaceContainerHigh.copy(alpha = 0.90f),
                selectionOverlay = dynamic.primary.copy(alpha = 0.15f),
                swipeArchiveBg = Color(0xFF7B828D),
                swipePinBg = dynamic.primary,
                swipeMuteBg = Color(0xFFD98E2B),
                swipeReadBg = dynamic.primary,
                swipeDeleteBg = dynamic.error,
                scrimColor = Color(0x55000000),
                isDark = systemDark,
            )
            dynamic to colors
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
