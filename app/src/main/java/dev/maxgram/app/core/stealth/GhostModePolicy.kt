package dev.maxgram.app.core.stealth

data class GhostModeConfig(
    val globalEnabled: Boolean = false,
    val hideReadReceipts: Boolean = true,
    val hideTyping: Boolean = true,
    val readOnReply: Boolean = false,
    val perChatOverrides: Map<Long, Boolean> = emptyMap(),
)

object GhostModePolicy {
    fun isGhostActiveForChat(config: GhostModeConfig, chatId: Long): Boolean {
        return config.perChatOverrides[chatId] ?: config.globalEnabled
    }

    fun shouldSendReadMark(
        config: GhostModeConfig,
        chatId: Long,
        triggeredByReply: Boolean = false,
    ): Boolean {
        val active = isGhostActiveForChat(config, chatId)
        if (!active || !config.hideReadReceipts) return true
        return triggeredByReply && config.readOnReply
    }

    fun shouldSendTyping(config: GhostModeConfig, chatId: Long): Boolean {
        val active = isGhostActiveForChat(config, chatId)
        return !(active && config.hideTyping)
    }
}
