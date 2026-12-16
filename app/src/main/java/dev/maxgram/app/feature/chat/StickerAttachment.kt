package dev.maxgram.app.feature.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import dev.maxgram.app.ui.theme.LocalMaxColors
import java.net.URI
import java.util.Locale

private val supportedImageSuffixes = setOf("png", "webp", "jpg", "jpeg", "avif")
private val unsupportedStickerSuffixes = setOf("tgs", "lottie", "json", "webm", "mp4", "svg", "gif")

// Use advertised image URLs verbatim, not URLs generated from an ID.
// Unlike a direct asset URL, baseUrl may be a directory: require a known image suffix there.
internal fun selectStickerImageUrl(candidates: List<String>, baseUrl: String? = null): String? {
    val direct = candidates.mapNotNull { candidate ->
        stickerUrlSuffix(candidate)?.takeUnless(unsupportedStickerSuffixes::contains)
            ?.let { candidate to it }
    }
    return direct.firstOrNull { (_, suffix) -> suffix in supportedImageSuffixes }?.first
        ?: baseUrl?.takeIf { stickerUrlSuffix(it)?.let(supportedImageSuffixes::contains) == true }
        ?: direct.firstOrNull()?.first
}

private fun stickerUrlSuffix(candidate: String): String? {
    val uri = runCatching { URI(candidate) }.getOrNull() ?: return null
    if (!uri.scheme.equals("https", ignoreCase = true) ||
        uri.host.isNullOrBlank() || uri.rawUserInfo != null || uri.path.isNullOrBlank() ||
        uri.path.endsWith('/')
    ) return null
    return uri.path.substringAfterLast('/').substringAfterLast('.', "")
        .lowercase(Locale.ROOT)
}

internal fun showStickerFallback(url: String?, imageLoadFailed: Boolean): Boolean =
    url == null || imageLoadFailed

@Composable
internal fun StickerAttachment(candidates: List<String>, baseUrl: String?) {
    val url = remember(candidates, baseUrl) { selectStickerImageUrl(candidates, baseUrl) }
    var failed by remember(url) { mutableStateOf(false) }
    if (showStickerFallback(url, failed)) {
        UnavailableSticker()
    } else {
        Box(modifier = Modifier.size(144.dp), contentAlignment = Alignment.Center) {
            AsyncImage(
                model = url,
                contentDescription = "Стикер",
                modifier = Modifier.matchParentSize(),
                contentScale = ContentScale.Fit,
                onError = { failed = true },
            )
        }
    }
}

@Composable
private fun UnavailableSticker() {
    Text(
        text = "Стикер недоступен",
        style = MaterialTheme.typography.bodySmall,
        color = LocalMaxColors.current.secondaryText,
    )
}
