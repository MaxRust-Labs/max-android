package dev.maxgram.app.feature.chatlist

import dev.maxgram.app.core.prefs.CustomChatTab
import dev.maxgram.app.core.rust.ALL_FOLDER_IDS
import dev.maxgram.app.core.rust.uniffi.ChatDto
import dev.maxgram.app.core.rust.uniffi.FolderDto

// FolderFilter codes from MAX (`tp8.java` / `max_proto::payload::FolderFilter`).
private const val FILTER_UNREAD = 0
private const val FILTER_READ = 1
private const val FILTER_CHANNEL = 2
private const val FILTER_CHAT = 3
private const val FILTER_DIALOG = 4
private const val FILTER_MUTED = 7
private const val FILTER_BOT = 10
private const val FILTER_NOT_MUTED = 11

internal fun chatMatchesServerFolder(chat: ChatDto, folder: FolderDto): Boolean {
    if (folder.id in ALL_FOLDER_IDS) {
        return !folder.excludeIds.contains(chat.id)
    }
    if (folder.excludeIds.contains(chat.id)) return false
    if (folder.includeIds.contains(chat.id)) return true
    if (folder.filters.isEmpty()) return false

    val typeFilters = folder.filters.filter {
        it == FILTER_DIALOG || it == FILTER_CHAT || it == FILTER_CHANNEL || it == FILTER_BOT
    }
    if (typeFilters.isNotEmpty()) {
        val typeOk = typeFilters.any { f ->
            when (f) {
                FILTER_BOT -> chat.isBot
                FILTER_DIALOG -> chat.chatType == "DIALOG"
                FILTER_CHAT -> chat.chatType == "CHAT"
                FILTER_CHANNEL -> chat.chatType == "CHANNEL"
                else -> false
            }
        }
        if (!typeOk) return false
    }

    for (f in folder.filters) {
        when (f) {
            FILTER_UNREAD -> if (chat.unreadCount <= 0) return false
            FILTER_READ -> if (chat.unreadCount > 0) return false
            FILTER_MUTED -> if (!chat.isMuted) return false
            FILTER_NOT_MUTED -> if (chat.isMuted) return false
        }
    }
    return true
}

internal fun chatMatchesCustomTab(chat: ChatDto, tab: CustomChatTab): Boolean {
    if (tab.excludeChatIds.contains(chat.id)) return false
    if (tab.includeChatIds.contains(chat.id)) return true
    if (tab.chatTypes.isNotEmpty()) {
        val matchesType = tab.chatTypes.any { t ->
            when (t) {
                "BOT" -> chat.isBot || (chat.chatType == "DIALOG" && chat.subtitle == "бот")
                else -> chat.chatType == t
            }
        }
        if (!matchesType) return false
    }
    if (tab.unreadOnly && chat.unreadCount <= 0) return false
    if (tab.mutedOnly && !chat.isMuted) return false
    return true
}

/**
 * Legacy helper retained for unit tests exercising snapshot vs search fallback.
 */
internal suspend fun <Chat> loadChatTabLists(
    tabIds: List<String>,
    query: String,
    load: suspend (query: String, tabId: String) -> List<Chat>,
    unreadCount: (Chat) -> Int,
    chatType: (Chat) -> String,
): Map<String, List<Chat>> {
    val all = if (query.isEmpty()) load(query, "all") else null
    val result = LinkedHashMap<String, List<Chat>>(tabIds.size)
    for (id in tabIds) {
        result[id] = if (all == null) {
            load(query, id)
        } else {
            when (id) {
                "all" -> all
                "unread" -> all.filter { unreadCount(it) > 0 }
                "dialogs" -> all.filter { chatType(it) == "DIALOG" }
                "groups" -> all.filter { chatType(it) == "CHAT" }
                "channels" -> all.filter { chatType(it) == "CHANNEL" }
                else -> load(query, id)
            }
        }
    }
    return result
}
