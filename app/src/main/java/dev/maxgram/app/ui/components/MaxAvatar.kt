package dev.maxgram.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import dev.maxgram.app.ui.theme.LocalMaxColors
import kotlin.math.abs

private val WHITESPACE_REGEX = Regex("\\s+")

private val AVATAR_PALETTES = listOf(
    Color(0xFF56B3F5) to Color(0xFF3982C6),
    Color(0xFF8E72F7) to Color(0xFF6049CD),
    Color(0xFF5BC972) to Color(0xFF339A50),
    Color(0xFFF39C4F) to Color(0xFFD67131),
    Color(0xFFEB6B8D) to Color(0xFFC2436B),
    Color(0xFF47C4BA) to Color(0xFF289690),
    Color(0xFF6BA6D6) to Color(0xFF4379B0),
)

@Composable
fun MaxAvatar(
    title: String,
    avatarUrl: String?,
    id: Long,
    size: Dp = 54.dp,
    isOnline: Boolean = false,
    isSavedMessages: Boolean = false,
    borderColor: Color? = null,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMaxColors.current
    val context = LocalContext.current
    val density = LocalDensity.current
    val sizePx = remember(size, density) { with(density) { size.roundToPx() }.coerceAtLeast(32) }
    val palette = remember(id) {
        val mixed = (id xor (id ushr 32)) * -0x61c8864680b583ebL
        val idx = (((mixed xor (mixed ushr 32)).toInt() % AVATAR_PALETTES.size) + AVATAR_PALETTES.size) % AVATAR_PALETTES.size
        AVATAR_PALETTES[idx]
    }
    val backgroundModifier = remember(isSavedMessages, palette, colors.fabPrimary) {
        if (isSavedMessages) {
            Modifier.background(colors.fabPrimary)
        } else {
            Modifier.background(Brush.linearGradient(listOf(palette.first, palette.second)))
        }
    }
    val initials = remember(title) {
        title
            .trim()
            .split(WHITESPACE_REGEX)
            .mapNotNull { token -> token.firstOrNull { it.isLetterOrDigit() }?.uppercaseChar() }
            .take(2)
            .joinToString("")
            .ifEmpty { "M" }
    }
    val imageRequest = remember(avatarUrl, sizePx, context) {
        avatarUrl?.takeIf { it.isNotBlank() }?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .size(sizePx)
                .memoryCacheKey(url)
                .diskCacheKey(url)
                .placeholderMemoryCacheKey(url)
                .build()
        }
    }

    Box(modifier = modifier.size(size)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .then(backgroundModifier),
            contentAlignment = Alignment.Center,
        ) {
            if (isSavedMessages) {
                Icon(
                    imageVector = MaxIcons.BookmarkOutline,
                    contentDescription = "Избранное",
                    tint = colors.onAccent,
                    modifier = Modifier.size(size * 0.50f),
                )
            } else {
                Text(
                    text = initials,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = (size.value * 0.36f).sp,
                )
                if (imageRequest != null) {
                    AsyncImage(
                        model = imageRequest,
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        if (isOnline && !isSavedMessages) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = (-1).dp, y = (-1).dp)
                    .size(size * 0.26f)
                    .clip(CircleShape)
                    .background(colors.onlineDot)
                    .border(2.dp, borderColor ?: colors.listBackground, CircleShape),
            )
        }
    }
}
