package dev.maxgram.app.feature.auth.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.maxgram.app.ui.theme.LocalMaxColors
import dev.maxgram.app.ui.theme.MaxDimens
import dev.maxgram.app.ui.theme.MaxMotion
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private data class IntroSlide(
    val title: String,
    val bodyPrefix: String,
    val boldPart: String = "",
    val bodySuffix: String = "",
)

private val INTRO_SLIDES = listOf(
    IntroSlide(
        title = "MaxGram",
        bodyPrefix = "MaxGram — ",
        boldPart = "неофициальный",
        bodySuffix = " клиент для MAX с интерфейсом в стиле Telegram.",
    ),
    IntroSlide(
        title = "Быстрый",
        bodyPrefix = "Лёгкий интерфейс на нативном Rust-ядре с мгновенным откликом списка и чатов.",
    ),
    IntroSlide(
        title = "Приватный",
        bodyPrefix = "Режим невидимки, сохранение удалённых сообщений и очистка EXIF прямо на устройстве.",
    ),
    IntroSlide(
        title = "Мощный",
        bodyPrefix = "Гибкие вкладки, локальный поиск FTS, прокси SOCKS5/HTTP и настройка Device ID.",
    ),
    IntroSlide(
        title = "Безопасный",
        bodyPrefix = "Поддержка двухфакторной защиты и сквозного шифрования переписки поверх MAX.",
    ),
    IntroSlide(
        title = "Облачный",
        bodyPrefix = "История, медиа и черновики синхронизируются с вашей учётной записью MAX.",
    ),
)

@Composable
fun TelegramIntroPage(
    onStartClick: () -> Unit,
    onToggleTheme: () -> Unit,
    reducedMotion: Boolean,
) {
    val colors = LocalMaxColors.current
    val pagerState = rememberPagerState(pageCount = { INTRO_SLIDES.size })

    val animatedBg by animateColorAsState(
        targetValue = colors.listBackground,
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 280),
        label = "intro_bg",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(animatedBg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        ThemeMorphButton(
            isDark = colors.isDark,
            tint = colors.accent,
            bgColor = animatedBg,
            reducedMotion = reducedMotion,
            onClick = onToggleTheme,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 6.dp, end = 8.dp),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(modifier = Modifier.weight(1f))

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(286.dp),
            ) { page ->
                val rawOffset = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
                val alpha = (1f - abs(rawOffset) * 1.15f).coerceIn(0f, 1f)
                val slide = INTRO_SLIDES[page]

                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    IntroSlideIllustration(
                        pageIndex = page,
                        pageOffset = rawOffset,
                        reducedMotion = reducedMotion,
                    )
                    Spacer(Modifier.height(24.dp))
                    Text(
                        text = slide.title,
                        color = colors.primaryText,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.graphicsLayer {
                            this.alpha = alpha
                            translationX = rawOffset * -20.dp.toPx()
                        },
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = buildAnnotatedString {
                            append(slide.bodyPrefix)
                            if (slide.boldPart.isNotEmpty()) {
                                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                                    append(slide.boldPart)
                                }
                            }
                            append(slide.bodySuffix)
                        },
                        color = colors.primaryText.copy(alpha = 0.88f),
                        fontSize = 15.sp,
                        lineHeight = 21.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .graphicsLayer {
                                this.alpha = alpha
                                translationX = rawOffset * -12.dp.toPx()
                            },
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            TelegramBottomPagesIndicator(
                pageCount = INTRO_SLIDES.size,
                currentPage = pagerState.currentPage,
                pageOffset = pagerState.currentPageOffsetFraction,
                activeColor = colors.accent,
                inactiveColor = if (colors.isDark) Color(0xB465727F) else Color(0xB4BBBBBB),
            )

            Spacer(modifier = Modifier.weight(1.15f))

            IntroShimmerButton(
                text = "Начать общение",
                onClick = onStartClick,
                reducedMotion = reducedMotion,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = MaxDimens.authIntroButtonMaxWidth),
            )

            Spacer(Modifier.height(44.dp))
        }
    }
}

@Composable
private fun ThemeMorphButton(
    isDark: Boolean,
    tint: Color,
    bgColor: Color,
    reducedMotion: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val progress by animateFloatAsState(
        targetValue = if (isDark) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (reducedMotion) 0 else 360,
            easing = FastOutSlowInEasing,
        ),
        label = "theme_morph",
    )
    val label = if (isDark) "Переключить на светлую тему" else "Переключить на тёмную тему"

    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .semantics { contentDescription = label }
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(26.dp)) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val bodyR = (6.5f + 2.5f * progress).dp.toPx()

            val rayAlpha = (1f - progress * 1.4f).coerceIn(0f, 1f)
            if (rayAlpha > 0.01f) {
                rotate(degrees = progress * 45f, pivot = Offset(cx, cy)) {
                    for (i in 0 until 8) {
                        val a = Math.toRadians(i * 45.0)
                        val r1 = 9.2.dp.toPx()
                        val r2 = (12.0f - 2.5f * progress).dp.toPx()
                        drawLine(
                            color = tint.copy(alpha = rayAlpha),
                            start = Offset(cx + cos(a).toFloat() * r1, cy + sin(a).toFloat() * r1),
                            end = Offset(cx + cos(a).toFloat() * r2, cy + sin(a).toFloat() * r2),
                            strokeWidth = 2.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                    }
                }
            }

            drawCircle(color = tint, radius = bodyR, center = Offset(cx, cy))
            if (progress > 0.08f) {
                val bx = cx + (10f - 6.0f * progress).dp.toPx()
                val by = cy - (10f - 6.2f * progress).dp.toPx()
                val br = 7.5.dp.toPx() * progress
                drawCircle(color = bgColor, radius = br, center = Offset(bx, by))
                val starAlpha = ((progress - 0.4f) / 0.6f).coerceIn(0f, 1f)
                if (starAlpha > 0f) {
                    drawCircle(
                        color = tint.copy(alpha = starAlpha),
                        radius = 1.6.dp.toPx(),
                        center = Offset(cx + 5.dp.toPx(), cy - 5.dp.toPx())
                    )
                    drawCircle(
                        color = tint.copy(alpha = starAlpha),
                        radius = 1.1.dp.toPx(),
                        center = Offset(cx + 9.5.dp.toPx(), cy - 1.5.dp.toPx())
                    )
                }
            }
        }
    }
}

@Composable
fun TelegramBottomPagesIndicator(
    pageCount: Int,
    currentPage: Int,
    pageOffset: Float,
    activeColor: Color,
    inactiveColor: Color,
    modifier: Modifier = Modifier,
) {
    val dotSize = MaxDimens.authIntroDotSize
    val dotStep = MaxDimens.authIntroDotStep
    val totalWidth = dotStep * (pageCount - 1) + dotSize

    Canvas(modifier = modifier.size(width = totalWidth, height = dotSize)) {
        val d = dotSize.toPx()
        val step = dotStep.toPx()
        val rad = CornerRadius(d / 2f, d / 2f)

        for (i in 0 until pageCount) {
            drawRoundRect(
                color = inactiveColor,
                topLeft = Offset(i * step, 0f),
                size = Size(d, d),
                cornerRadius = rad,
            )
        }

        val pos = (currentPage + pageOffset).coerceIn(0f, (pageCount - 1).toFloat())
        val baseIndex = pos.toInt()
        val frac = pos - baseIndex
        val stretch = if (frac <= 0.5f) frac * 2f else (1f - frac) * 2f
        val left = baseIndex * step + if (frac > 0.5f) step * (frac - 0.5f) * 2f else 0f
        val width = d + step * stretch * 0.9f
        drawRoundRect(
            color = activeColor,
            topLeft = Offset(left.coerceIn(0f, size.width - d), 0f),
            size = Size(width.coerceAtMost(size.width - left.coerceAtLeast(0f)), d),
            cornerRadius = rad,
        )
    }
}

@Composable
private fun IntroShimmerButton(
    text: String,
    onClick: () -> Unit,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMaxColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.98f else 1f,
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 110, easing = MaxMotion.EaseOutEasing),
        label = "intro_btn_scale",
    )

    val shimmerProgress: Float
    if (reducedMotion) {
        shimmerProgress = -1f
    } else {
        val infinite = rememberInfiniteTransition(label = "intro_btn_shimmer")
        val p by infinite.animateFloat(
            initialValue = -0.35f,
            targetValue = 1.65f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2800, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "shimmer_x",
        )
        shimmerProgress = p
    }

    val shape = RoundedCornerShape(MaxDimens.authIntroButtonHeight / 2)
    Box(
        modifier = modifier
            .height(MaxDimens.authIntroButtonHeight)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        Color(0xFF289DF0),
                        colors.accent,
                        Color(0xFF42B8F8),
                    ),
                ),
            )
            .drawWithContent {
                drawContent()
                if (shimmerProgress in -0.25f..1.25f) {
                    val bandWidth = size.width * 0.28f
                    val x = size.width * shimmerProgress
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = 0.22f),
                                Color.Transparent,
                            ),
                            start = Offset(x - bandWidth, 0f),
                            end = Offset(x + bandWidth, size.height),
                        ),
                    )
                }
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = Color.White,
            fontSize = 15.5.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}
