package dev.maxgram.app

import dev.maxgram.app.feature.chatlist.loadChatTabLists
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class ChatTabListsTest {
    private data class FakeChat(val id: Int, val chatType: String, val unreadCount: Int)

    private val tabs = listOf("all", "unread", "dialogs", "groups", "channels", "custom")

    @Test
    fun emptyQueryLoadsTwoSnapshotsForSixTabsAndPreservesOrder() = runTest {
        val categories = listOf("DIALOG", "CHAT", "CHANNEL", "OTHER")
        val sorted = (1_000 downTo 1).map { id ->
            FakeChat(id, categories[id % categories.size], if (id % 3 == 0) 2 else 0)
        }
        val custom = listOf(sorted.last(), sorted.first())
        val calls = mutableListOf<Pair<String, String>>()

        val result = loadChatTabLists(
            tabIds = tabs,
            query = "",
            load = { query, id ->
                calls += query to id
                if (id == "custom") custom else sorted
            },
            unreadCount = FakeChat::unreadCount,
            chatType = FakeChat::chatType,
        )

        assertEquals(listOf("" to "all", "" to "custom"), calls)
        assertEquals(tabs, result.keys.toList())
        assertEquals(sorted, result["all"])
        assertEquals(sorted.filter { it.unreadCount > 0 }, result["unread"])
        assertEquals(sorted.filter { it.chatType == "DIALOG" }, result["dialogs"])
        assertEquals(sorted.filter { it.chatType == "CHAT" }, result["groups"])
        assertEquals(sorted.filter { it.chatType == "CHANNEL" }, result["channels"])
        assertEquals(custom, result["custom"])
    }

    @Test
    fun searchesStillDelegateEveryTabToTheBridge() = runTest {
        val calls = mutableListOf<Pair<String, String>>()
        val hits = tabs.associateWith { listOf(FakeChat(it.length, "OTHER", 0)) }

        val result = loadChatTabLists(
            tabIds = tabs,
            query = "signal",
            load = { query, id ->
                calls += query to id
                hits.getValue(id)
            },
            unreadCount = FakeChat::unreadCount,
            chatType = FakeChat::chatType,
        )

        assertEquals(tabs.map { "signal" to it }, calls)
        assertEquals(hits, result)
    }

    @Test
    fun emptyQueryReadsFreshResultsOnRebuild() = runTest {
        var next = 0
        suspend fun load(): List<FakeChat> = loadChatTabLists(
            tabIds = listOf("all", "channels"),
            query = "",
            load = { _, id ->
                assertEquals("all", id)
                listOf(FakeChat(++next, "CHANNEL", 0))
            },
            unreadCount = FakeChat::unreadCount,
            chatType = FakeChat::chatType,
        ).getValue("channels")

        assertEquals(listOf(FakeChat(1, "CHANNEL", 0)), load())
        assertEquals(listOf(FakeChat(2, "CHANNEL", 0)), load())
    }
}
