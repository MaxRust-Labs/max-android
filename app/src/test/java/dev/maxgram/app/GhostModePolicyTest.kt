package dev.maxgram.app

import dev.maxgram.app.core.stealth.GhostModeConfig
import dev.maxgram.app.core.stealth.GhostModePolicy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GhostModePolicyTest {
    @Test
    fun globalGhostBlocksReadAndTypingUnlessOverridden() {
        val cfg = GhostModeConfig(
            globalEnabled = true,
            hideReadReceipts = true,
            hideTyping = true,
            readOnReply = false,
            perChatOverrides = mapOf(200L to false),
        )

        assertTrue(GhostModePolicy.isGhostActiveForChat(cfg, 100L))
        assertFalse(GhostModePolicy.shouldSendReadMark(cfg, 100L))
        assertFalse(GhostModePolicy.shouldSendTyping(cfg, 100L))

        assertFalse(GhostModePolicy.isGhostActiveForChat(cfg, 200L))
        assertTrue(GhostModePolicy.shouldSendReadMark(cfg, 200L))
        assertTrue(GhostModePolicy.shouldSendTyping(cfg, 200L))
    }

    @Test
    fun readOnReplyAllowsReadMarkOnlyWhenTriggeredByReply() {
        val cfg = GhostModeConfig(
            globalEnabled = true,
            hideReadReceipts = true,
            hideTyping = true,
            readOnReply = true,
        )

        assertFalse(GhostModePolicy.shouldSendReadMark(cfg, 100L, triggeredByReply = false))
        assertTrue(GhostModePolicy.shouldSendReadMark(cfg, 100L, triggeredByReply = true))
        assertFalse(GhostModePolicy.shouldSendTyping(cfg, 100L))
    }

    @Test
    fun perChatEnableOverridesGlobalDisabled() {
        val cfg = GhostModeConfig(
            globalEnabled = false,
            perChatOverrides = mapOf(555L to true),
        )

        assertTrue(GhostModePolicy.shouldSendReadMark(cfg, 111L))
        assertFalse(GhostModePolicy.shouldSendReadMark(cfg, 555L))
        assertFalse(GhostModePolicy.shouldSendTyping(cfg, 555L))
    }
}
