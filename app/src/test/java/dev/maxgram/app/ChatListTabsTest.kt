package dev.maxgram.app

import dev.maxgram.app.core.prefs.CustomChatTab
import dev.maxgram.app.core.rust.uniffi.ChatDto
import dev.maxgram.app.core.rust.uniffi.FolderDto
import dev.maxgram.app.feature.chatlist.ChatListViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatListTabsTest {

    private fun chat(
        id: Long,
        type: String,
        unread: Int = 0,
        muted: Boolean = false,
        subtitle: String = "",
    ) = ChatDto(
        id = id,
        chatType = type,
        title = "Chat $id",
        subtitle = subtitle,
        avatarUrl = null,
        lastMessagePreview = "hi",
        lastMessageSender = null,
        lastMessageTimeMs = 1_000L + id,
        lastMessageOutgoing = false,
        lastMessageRead = false,
        unreadCount = unread,
        isMuted = muted,
        isOnline = false,
        isSavedMessages = false,
        isService = false,
        typingLabel = null,
        partnerId = null,
        isBot = false,
        isOfficial = false,
        lastMessageAttachType = null,
        lastMessageMediaThumbUrl = null,
    )

    @Test
    fun defaultTabsUseOnlyMaxServerFoldersWithoutHardcodedDuplicates() {
        val chats = listOf(
            chat(1L, "DIALOG", unread = 2),
            chat(2L, "CHAT", unread = 0),
            chat(3L, "CHANNEL", unread = 1),
        )
        val serverFolders = listOf(
            FolderDto("all.chat.folder", "Все", null, 2, emptyList(), emptyList(), emptyList(), emptyList(), false, emptyList()),
            FolderDto("new", "Новые", null, 2, emptyList(), emptyList(), listOf(0), emptyList(), false, emptyList()),
            FolderDto("chan", "Каналы", null, 1, emptyList(), emptyList(), listOf(2), emptyList(), false, emptyList()),
        )

        val (tabs, lists) = ChatListViewModel.computeTabsAndLists(chats, serverFolders, emptyList())
        assertEquals(listOf("Все", "Новые", "Каналы"), tabs.map { it.title })
        assertEquals(3, lists["all.chat.folder"]?.size)
        assertEquals(listOf(1L, 3L), lists["new"]?.map { it.id })
        assertEquals(listOf(3L), lists["chan"]?.map { it.id })
    }

    @Test
    fun userAddedCustomTabsFilterInMemoryWithoutAffectingMaxFolders() {
        val chats = listOf(
            chat(1L, "DIALOG", unread = 0, subtitle = "бот"),
            chat(2L, "CHAT", unread = 1, muted = true),
            chat(3L, "DIALOG", unread = 0),
        )
        val serverFolders = listOf(
            FolderDto("all", "Все", null, 1, emptyList(), emptyList(), emptyList(), emptyList(), false, emptyList()),
        )
        val custom = listOf(
            CustomChatTab("bots", "Боты", chatTypes = setOf("BOT")),
            CustomChatTab("muted", "Без звука", mutedOnly = true),
        )

        val (tabs, lists) = ChatListViewModel.computeTabsAndLists(chats, serverFolders, custom)
        assertEquals(listOf("Все", "Боты", "Без звука"), tabs.map { it.title })
        assertTrue(tabs[1].isCustom)
        assertEquals(listOf(1L), lists["bots"]?.map { it.id })
        assertEquals(listOf(2L), lists["muted"]?.map { it.id })
    }

    @Test
    fun serverPinsRespectFolderOrderAndExclusions() {
        val chats = listOf(chat(1L, "CHAT"), chat(2L, "CHAT"), chat(3L, "CHAT"))
        val all = FolderDto(
            "all.chat.folder", "All", null, 0, emptyList(), listOf(2L), emptyList(), emptyList(), false, listOf(3L),
        )
        val (tabs, rows) = ChatListViewModel.computeTabsAndLists(chats, listOf(all), emptyList())
        assertEquals(listOf(all.id), tabs.map { it.id })
        assertEquals(listOf(3L, 1L), rows.getValue(all.id).map { it.id })
    }

    @Test
    fun localSearchMatchesAllWordsAcrossNameAndSubtitle() {
        val chats = listOf(chat(1L, "CHAT", subtitle = "Семья"), chat(2L, "CHAT"))
        val result = ChatListViewModel.searchChats(chats, "  семья   CHAT ")
        assertEquals(listOf(1L), result.map { it.id })
        assertEquals(chats, ChatListViewModel.searchChats(chats, "  "))
    }
}
