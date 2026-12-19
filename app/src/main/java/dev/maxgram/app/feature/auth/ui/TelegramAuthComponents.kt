package dev.maxgram.app.feature.auth.ui

import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.maxgram.app.ui.theme.LocalMaxColors
import dev.maxgram.app.ui.theme.MaxDimens
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) == 0f
        }.getOrDefault(false)
    }
}

/**
 * Exact Telegram Android `OutlineTextContainerView` style container (`8 dp` corner radius,
 * `0.5 dp -> 1.67 dp` stroke spring, notched top border gap matching the floating label).
 */
@Composable
fun TelegramOutlineField(
    label: String,
    focused: Boolean,
    isError: Boolean = false,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val colors = LocalMaxColors.current
    val density = LocalDensity.current
    val targetStroke = when {
        isError -> 1.67.dp
        focused -> 1.67.dp
        else -> 0.85.dp
    }
    val strokeDp by animateDpAsState(
        targetValue = targetStroke,
        animationSpec = spring(stiffness = 500f, dampingRatio = Spring.DampingRatioNoBouncy),
        label = "outline_stroke",
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            isError -> colors.destructiveText
            focused -> colors.accent
            else -> colors.secondaryText.copy(alpha = 0.42f)
        },
        animationSpec = tween(durationMillis = 160),
        label = "outline_color",
    )
    val labelColor by animateColorAsState(
        targetValue = when {
            isError -> colors.destructiveText
            focused -> colors.accent
            else -> colors.secondaryText
        },
        animationSpec = tween(durationMillis = 160),
        label = "outline_label_color",
    )

    val cornerPx = with(density) { MaxDimens.authFieldRadius.toPx() }
    val topInset = 7.dp

    Box(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = topInset)
                .height(52.dp)
                .clip(RoundedCornerShape(MaxDimens.authFieldRadius))
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .drawBehind {
                    val strokePx = strokeDp.toPx()
                    val half = strokePx / 2f
                    // Draw rounded outline with subtle notch gap behind label text
                    drawRoundRect(
                        color = borderColor,
                        topLeft = Offset(half, half),
                        size = Size(size.width - strokePx, size.height - strokePx),
                        cornerRadius = CornerRadius(cornerPx, cornerPx),
                        style = Stroke(width = strokePx),
                    )
                }
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            content()
        }

        Text(
            text = label,
            color = labelColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier
                .padding(start = 12.dp)
                .background(colors.listBackground)
                .padding(horizontal = 5.dp),
        )
    }
}

/**
 * Exact Telegram Android `CustomPhoneKeyboardView` (`230 dp` height, `3x4` grid,
 * `10 dp` side padding, `6 dp` cell gap, outer corners `24 dp` / inner `12 dp`,
 * tap + long-press repeat backspace `200 ms / 50 ms`).
 */
@Composable
fun TelegramPhoneKeypad(
    onDigit: (String) -> Unit,
    onBackspace: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMaxColors.current
    val haptic = LocalHapticFeedback.current
    val keyBg = if (colors.isDark) Color(0xFF283442) else Color(0xFFF0F2F5)
    val keyPressedBg = if (colors.isDark) Color(0xFF354556) else Color(0xFFE0E5EB)
    val lettersColor = colors.secondaryText.copy(alpha = 0.85f)

    val rows = remember {
        listOf(
            listOf("1" to "", "2" to "ABC", "3" to "DEF"),
            listOf("4" to "GHI", "5" to "JKL", "6" to "MNO"),
            listOf("7" to "PQRS", "8" to "TUV", "9" to "WXYZ"),
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .height(MaxDimens.authKeypadHeight)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        rows.forEachIndexed { rowIdx, row ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                row.forEachIndexed { colIdx, (digit, letters) ->
                    val shape =
                        keypadButtonShape(
                            isTop = rowIdx == 0,
                            isLeft = colIdx == 0,
                            isRight = colIdx == 2,
                            isBottom = false
                        )
                    KeypadDigitKey(
                        digit = digit,
                        letters = letters,
                        shape = shape,
                        bg = keyBg,
                        pressedBg = keyPressedBg,
                        textColor = colors.primaryText,
                        lettersColor = lettersColor,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onDigit(digit)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize(),
                    )
                }
            }
        }

        // Bottom row: empty spacer | 0 (+) | Backspace (long-press repeat)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Spacer(modifier = Modifier.weight(1f))
            KeypadDigitKey(
                digit = "0",
                letters = "+",
                shape = RoundedCornerShape(12.dp),
                bg = keyBg,
                pressedBg = keyPressedBg,
                textColor = colors.primaryText,
                lettersColor = lettersColor,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onDigit("0")
                },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize(),
            )
            KeypadBackspaceKey(
                shape = keypadButtonShape(isTop = false, isLeft = false, isRight = true, isBottom = true),
                bg = keyBg,
                pressedBg = keyPressedBg,
                tint = colors.primaryText,
                onBackspace = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onBackspace()
                },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize(),
            )
        }
    }
}

private fun keypadButtonShape(
    isTop: Boolean,
    isLeft: Boolean,
    isRight: Boolean,
    isBottom: Boolean,
): RoundedCornerShape = RoundedCornerShape(
    topStart = if (isTop && isLeft) 24.dp else 12.dp,
    topEnd = if (isTop && isRight) 24.dp else 12.dp,
    bottomEnd = if (isBottom && isRight) 24.dp else 12.dp,
    bottomStart = if (isBottom && isLeft) 24.dp else 12.dp,
)

@Composable
private fun KeypadDigitKey(
    digit: String,
    letters: String,
    shape: RoundedCornerShape,
    bg: Color,
    pressedBg: Color,
    textColor: Color,
    lettersColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = tween(durationMillis = 70),
        label = "key_scale",
    )

    Row(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(if (pressed) pressedBg else bg)
            .semantics { contentDescription = "Цифра $digit" }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Box(modifier = Modifier.width(24.dp), contentAlignment = Alignment.Center) {
            Text(
                text = digit,
                color = textColor,
                fontSize = 24.sp,
                fontWeight = FontWeight.Medium,
            )
        }
        Spacer(Modifier.width(10.dp))
        Box(modifier = Modifier.width(42.dp), contentAlignment = Alignment.CenterStart) {
            if (letters.isNotEmpty()) {
                Text(
                    text = letters,
                    color = lettersColor,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.6.sp,
                )
            }
        }
    }
}

@Composable
private fun KeypadBackspaceKey(
    shape: RoundedCornerShape,
    bg: Color,
    pressedBg: Color,
    tint: Color,
    onBackspace: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val currentOnBackspace by rememberUpdatedState(onBackspace)
    val pressedState = remember { androidx.compose.runtime.mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressedState.value) 0.96f else 1f,
        animationSpec = tween(durationMillis = 70),
        label = "bs_scale",
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(if (pressedState.value) pressedBg else bg)
            .semantics { contentDescription = "Удалить символ" }
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        pressedState.value = true
                        currentOnBackspace()
                        var repeatJob: Job? = scope.launch {
                            delay(200L)
                            while (pressedState.value) {
                                currentOnBackspace()
                                delay(50L)
                            }
                        }
                        try {
                            tryAwaitRelease()
                        } finally {
                            pressedState.value = false
                            repeatJob?.cancel()
                            repeatJob = null
                        }
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.Backspace,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(22.dp),
        )
    }
}

/**
 * Circular `56 dp` FAB inspired by Telegram's `TransformableLoginButtonView`:
 * smoothly transitions between Arrow -> Loading spinner arc/dot -> Verified Checkmark.
 */
@Composable
fun TelegramTransformLoginFab(
    enabled: Boolean,
    isLoading: Boolean,
    isCheckmark: Boolean,
    reducedMotion: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMaxColors.current
    val bgColor by animateColorAsState(
        targetValue = when {
            isCheckmark -> Color(0xFF34C759)
            enabled || isLoading -> colors.accent
            else -> if (colors.isDark) Color(0xFF334252) else Color(0xFFC8D3DE)
        },
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 180),
        label = "fab_bg",
    )
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !isLoading) 0.92f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium, dampingRatio = Spring.DampingRatioNoBouncy),
        label = "fab_scale",
    )

    val spinAngle: Float
    if (isLoading && !reducedMotion) {
        val infinite = rememberInfiniteTransition(label = "fab_spin")
        val a by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 900, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "angle",
        )
        spinAngle = a
    } else {
        spinAngle = 0f
    }

    Box(
        modifier = modifier
            .size(MaxDimens.authFabSize)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(bgColor)
            .semantics {
                contentDescription = when {
                    isLoading -> "Загрузка"
                    isCheckmark -> "Готово"
                    else -> "Продолжить"
                }
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = !isLoading,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(26.dp)) {
            val stroke = 2.3.dp.toPx()
            val iconColor = Color.White
            when {
                isLoading -> {
                    drawArc(
                        color = iconColor,
                        startAngle = spinAngle,
                        sweepAngle = 240f,
                        useCenter = false,
                        topLeft = Offset(2.dp.toPx(), 2.dp.toPx()),
                        size = Size(size.width - 4.dp.toPx(), size.height - 4.dp.toPx()),
                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                    )
                }

                isCheckmark -> {
                    val path = androidx.compose.ui.graphics.Path().apply {
                        moveTo(size.width * 0.2f, size.height * 0.52f)
                        lineTo(size.width * 0.42f, size.height * 0.74f)
                        lineTo(size.width * 0.82f, size.height * 0.30f)
                    }
                    drawPath(
                        path = path,
                        color = iconColor,
                        style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                }

                else -> {
                    val cy = size.height / 2f
                    val startX = size.width * 0.16f
                    val endX = size.width * 0.84f
                    drawLine(
                        color = iconColor,
                        start = Offset(startX, cy),
                        end = Offset(endX, cy),
                        strokeWidth = stroke,
                        cap = StrokeCap.Round,
                    )
                    drawLine(
                        color = iconColor,
                        start = Offset(endX, cy),
                        end = Offset(endX - size.width * 0.28f, cy - size.height * 0.28f),
                        strokeWidth = stroke,
                        cap = StrokeCap.Round,
                    )
                    drawLine(
                        color = iconColor,
                        start = Offset(endX, cy),
                        end = Offset(endX - size.width * 0.28f, cy + size.height * 0.28f),
                        strokeWidth = stroke,
                        cap = StrokeCap.Round,
                    )
                }
            }
        }
    }
}

/**
 * Segmented verification code field (`CodeFieldContainer` style) with active focus border,
 * pop-in scale for typed digits, and horizontal shake matching Komet `code_confirmation_screen.dart`.
 */
@Composable
fun TelegramCodeInputRow(
    code: String,
    codeLength: Int,
    isError: Boolean,
    errorSeq: Int,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMaxColors.current
    val shakeOffset = remember { Animatable(0f) }

    LaunchedEffect(errorSeq) {
        if (errorSeq > 0 && !reducedMotion) {
            val steps = listOf(-10f, 10f, -8f, 8f, -5f, 5f, 0f)
            steps.forEach { target ->
                shakeOffset.animateTo(
                    targetValue = target,
                    animationSpec = tween(durationMillis = 65, easing = FastOutSlowInEasing),
                )
            }
        }
    }

    Row(
        modifier = modifier
            .offset(x = shakeOffset.value.dp)
            .semantics { contentDescription = "Поле ввода кода: введено ${code.length} из $codeLength цифр" },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val activeIndex = code.length.coerceAtMost(codeLength - 1)
        for (i in 0 until codeLength) {
            val ch = code.getOrNull(i)?.toString().orEmpty()
            val isFocused = i == activeIndex && code.length < codeLength
            val strokeColor by animateColorAsState(
                targetValue = when {
                    isError -> colors.destructiveText
                    isFocused || ch.isNotEmpty() -> colors.accent
                    else -> colors.secondaryText.copy(alpha = 0.35f)
                },
                animationSpec = tween(durationMillis = 150),
                label = "code_border_$i",
            )
            val strokeW: Dp by animateDpAsState(
                targetValue = if (isFocused || isError) 2.dp else 1.dp,
                animationSpec = spring(stiffness = 500f, dampingRatio = Spring.DampingRatioNoBouncy),
                label = "code_stroke_$i",
            )
            val digitScale by animateFloatAsState(
                targetValue = if (ch.isNotEmpty()) 1f else 0.6f,
                animationSpec = spring(
                    stiffness = Spring.StiffnessMediumLow,
                    dampingRatio = Spring.DampingRatioMediumBouncy
                ),
                label = "digit_scale_$i",
            )

            Box(
                modifier = Modifier
                    .size(width = 42.dp, height = 50.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .drawBehind {
                        val px = strokeW.toPx()
                        drawRoundRect(
                            color = strokeColor,
                            topLeft = Offset(px / 2f, px / 2f),
                            size = Size(size.width - px, size.height - px),
                            cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
                            style = Stroke(width = px),
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                if (ch.isNotEmpty()) {
                    Text(
                        text = ch,
                        color = colors.primaryText,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.graphicsLayer {
                            scaleX = if (reducedMotion) 1f else digitScale
                            scaleY = if (reducedMotion) 1f else digitScale
                        },
                    )
                }
            }
        }
    }
}

/**
 * Eye icon with animated diagonal slash line (matching Komet `AnimatedSlashIcon`).
 */
@Composable
fun TelegramAnimatedVisibilityIcon(
    visible: Boolean,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    val slashProgress by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "eye_slash",
    )
    Box(
        modifier = modifier.size(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.Visibility,
            contentDescription = if (visible) "Скрыть пароль" else "Показать пароль",
            tint = tint,
            modifier = Modifier.size(22.dp),
        )
        if (slashProgress > 0.01f) {
            Canvas(modifier = Modifier.size(22.dp)) {
                val start = Offset(3.dp.toPx(), 3.dp.toPx())
                val end = Offset(
                    3.dp.toPx() + (size.width - 6.dp.toPx()) * slashProgress,
                    3.dp.toPx() + (size.height - 6.dp.toPx()) * slashProgress,
                )
                drawLine(color = tint, start = start, end = end, strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
            }
        }
    }
}

/**
 * Rounded info toast pill floating above the numeric keypad (matches reference screenshot 9).
 */
@Composable
fun TelegramInfoToastPill(
    visible: Boolean,
    text: String,
    icon: ImageVector,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
) {
    val colors = LocalMaxColors.current
    val bg = when {
        isError -> colors.destructiveText.copy(alpha = if (colors.isDark) 0.24f else 0.14f)
        colors.isDark -> Color(0xFF2B3746)
        else -> Color(0xFF242F3D)
    }
    val contentColor = if (isError && !colors.isDark) colors.destructiveText else Color.White

    AnimatedVisibility(
        visible = visible,
        enter = if (reducedMotion) fadeIn(tween(0)) else fadeIn(tween(180)) + slideInVertically { it / 2 },
        exit = if (reducedMotion) fadeOut(tween(0)) else fadeOut(tween(160)) + slideOutVertically { it / 2 },
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(bg)
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = text,
                color = contentColor,
                fontSize = 13.5.sp,
                lineHeight = 18.sp,
            )
        }
    }
}
