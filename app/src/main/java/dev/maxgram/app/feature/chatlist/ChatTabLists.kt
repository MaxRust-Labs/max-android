package dev.maxgram.app.feature.chatlist

/**
 * For an unfiltered list, the five built-in tabs share the same ordering and
 * predicates as the bridge. Load one fresh snapshot; custom folders and search
 * keep using the bridge's own matching rules.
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
