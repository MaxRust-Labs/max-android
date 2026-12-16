package dev.maxgram.app

import dev.maxgram.app.feature.chat.selectStickerImageUrl
import dev.maxgram.app.feature.chat.showStickerFallback
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StickerAttachmentTest {
    @Test
    fun prefersStaticPreviewAndKeepsSignedQueryIntact() {
        val preview = "https://media.example.test/preview.WEBP?signature=a%2Bb%2F"
        assertEquals(
            preview,
            selectStickerImageUrl(
                listOf("https://media.example.test/animation.tgs", preview),
            ),
        )
    }

    @Test
    fun acceptsExtensionlessHttpsAssetForTheImageDecoder() {
        val url = "https://media.example.test/assets/123"
        assertEquals(url, selectStickerImageUrl(listOf(url)))
    }

    @Test
    fun baseUrlMustIdentifyAnActualStaticImage() {
        assertNull(selectStickerImageUrl(emptyList(), "https://media.example.test/stickers/"))
        assertNull(selectStickerImageUrl(emptyList(), "https://media.example.test/pack"))
        val image = "https://media.example.test/stickers/static.webp"
        assertEquals(image, selectStickerImageUrl(emptyList(), image))
    }

    @Test
    fun fallbackStaysVisibleForMissingSourcesAndDecoderFailure() {
        val image = "https://media.example.test/sticker.png"
        assertTrue(showStickerFallback(null, imageLoadFailed = false))
        assertTrue(showStickerFallback(image, imageLoadFailed = true))
        assertFalse(showStickerFallback(image, imageLoadFailed = false))
    }

    @Test
    fun rejectsMissingUnsafeAndKnownUnsupportedSources() {
        assertNull(selectStickerImageUrl(emptyList()))
        assertNull(
            selectStickerImageUrl(
                listOf(
                    "file:///data/example.png",
                    "content://example/stickers/1",
                    "http://media.example.test/sticker.png",
                    "https://username@media.example.test/sticker.png",
                    "https://media.example.test/sticker.json",
                    "https://media.example.test/clip.webm",
                    "https://",
                ),
            ),
        )
    }
}
