package dev.maxgram.app

import dev.maxgram.app.feature.chat.hasServerMessageId
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MessageActionAvailabilityTest {
    @Test
    fun placeholderIdCannotAddressReactionForwardOrReply() {
        assertFalse(hasServerMessageId(0L))
    }

    @Test
    fun normalAndPreviouslyAcceptedNonzeroIdsRemainActionable() {
        assertTrue(hasServerMessageId(42L))
        assertTrue(hasServerMessageId(-42L))
    }
}
