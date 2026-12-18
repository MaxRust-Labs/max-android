package dev.maxgram.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import dev.maxgram.app.ui.theme.LocalMaxColors
import kotlin.math.abs

private val WHITESPACE_REGEX = Regex("\\s+")

private val AVATAR_PALETTES = listOf(
    Color(0xFF4BA3E3) to Color(0xFF2875B5),
    Color(0xFF7B61FF) to Color(0xFF5336DB),
    Color(0xFF34C759) to Color(0xFF1F9E43),
    Color(0xFFFF8A3D) to Color(0xFFD95F16),
    Color(0xFFE95C84) to Color(0xFFB8335B),
    Color(0xFF2CC4B5) to Color(0xFF159488),
)

@Composable
fun MaxAvatar(
    title: String,
    avatarUrl: String?,
    id: Long,
    size: Dp = 54.dp,
    isOnline: Boolean = false,
    isSavedMessages: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMaxColors.current
    val context = LocalContext.current
    val palette = remember(id) { AVATAR_PALETTES[abs(id.hashCode()) % AVATAR_PALETTES.size] }
    val backgroundBrush = remember(isSavedMessages, palette, colors.accent) {
        if (isSavedMessages) {
            Brush.linearGradient(listOf(colors.accent, colors.accent.copy(alpha = 0.72f)))
        } else {
            Brush.linearGradient(listOf(palette.first, palette.second))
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
    val imageRequest = remember(avatarUrl, context) {
        avatarUrl?.takeIf { it.isNotBlank() }?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .memoryCacheKey(url)
                .diskCacheKey(url)
                .crossfade(true)
                .build()
        }
    }

    Box(modifier = modifier.size(size)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(backgroundBrush),
            contentAlignment = Alignment.Center,
        ) {
            if (isSavedMessages) {
                Icon(
                    imageVector = Icons.Rounded.Bookmark,
                    contentDescription = "Избранное",
                    tint = Color.White,
                    modifier = Modifier.size(size * 0.48f),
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
                    .border(2.dp, colors.surfaceBar, CircleShape),
            )
        }
    }
}
