package dev.maxgram.app.core.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dev.maxgram.app.core.stealth.GhostModeConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "maxgram_prefs")

enum class ThemePreset(val id: String, val label: String) {
    SYSTEM("system", "Системная (Day / Night)"),
    DAYLIGHT("daylight", "Telegram Day"),
    NIGHT("night", "Telegram Night"),
    MIDNIGHT("midnight", "Telegram Dark Blue"),
    AMOLED("amoled", "AMOLED Obsidian"),
    MONET("monet", "Android 16 Monet");

    companion object {
        fun fromId(id: String?): ThemePreset =
            entries.firstOrNull { it.id == id } ?: SYSTEM
    }
}

enum class DeviceIdMode(val id: String, val label: String) {
    RANDOM_HEX("random_hex", "Случайный hex ID (по умолчанию)"),
    ANDROID_ID("android_id", "ANDROID_ID устройства"),
    CUSTOM("custom", "Свой deviceId (16 hex)");

    companion object {
        fun fromId(id: String?): DeviceIdMode =
            entries.firstOrNull { it.id == id } ?: RANDOM_HEX
    }
}

data class CustomChatTab(
    val id: String,
    val title: String,
    val unreadOnly: Boolean = false,
    val mutedOnly: Boolean = false,
    val chatTypes: Set<String> = emptySet(),
    val includeChatIds: Set<Long> = emptySet(),
    val excludeChatIds: Set<Long> = emptySet(),
)

data class AppSettings(
    val theme: ThemePreset = ThemePreset.SYSTEM,
    val ghost: GhostModeConfig = GhostModeConfig(),
    val preserveDeletedMessages: Boolean = true,
    val stripExif: Boolean = true,
    val proxyUrl: String = "",
    val deviceIdMode: DeviceIdMode = DeviceIdMode.RANDOM_HEX,
    val customDeviceId: String = "",
    val quickReactionEmoji: String = "❤️",
    val customTabs: List<CustomChatTab> = emptyList(),
    val pinnedChatIds: List<Long> = emptyList(),
    val archivedChatIds: Set<Long> = emptySet(),
    val localMutedChatIds: Set<Long> = emptySet(),
    val dialogThreeLines: Boolean = false,
    val archiveHiddenInList: Boolean = false,
    val hasSeenIntro: Boolean = false,
)

class AppPreferences(private val context: Context) {
    private object Keys {
        val THEME = stringPreferencesKey("theme_preset")
        val GHOST_GLOBAL = booleanPreferencesKey("ghost_global")
        val GHOST_HIDE_READ = booleanPreferencesKey("ghost_hide_read")
        val GHOST_HIDE_TYPING = booleanPreferencesKey("ghost_hide_typing")
        val GHOST_READ_ON_REPLY = booleanPreferencesKey("ghost_read_on_reply")
        val GHOST_PER_CHAT = stringPreferencesKey("ghost_per_chat")
        val PRESERVE_DELETED = booleanPreferencesKey("preserve_deleted")
        val STRIP_EXIF = booleanPreferencesKey("strip_exif")
        val PROXY_URL = stringPreferencesKey("proxy_url")
        val DEVICE_ID_MODE = stringPreferencesKey("device_id_mode")
        val CUSTOM_DEVICE_ID = stringPreferencesKey("custom_device_id")
        val QUICK_REACTION = stringPreferencesKey("quick_reaction")
        val CUSTOM_TABS = stringPreferencesKey("custom_chat_tabs")
        val PINNED_CHATS = stringPreferencesKey("pinned_chat_ids")
        val ARCHIVED_CHATS = stringPreferencesKey("archived_chat_ids")
        val LOCAL_MUTED_CHATS = stringPreferencesKey("local_muted_chat_ids")
        val DIALOG_THREE_LINES = booleanPreferencesKey("dialog_three_lines")
        val ARCHIVE_HIDDEN_IN_LIST = booleanPreferencesKey("archive_hidden_in_list")
        val HAS_SEEN_INTRO = booleanPreferencesKey("has_seen_intro")
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        val perChatRaw = prefs[Keys.GHOST_PER_CHAT].orEmpty()
        val perChat = perChatRaw
            .split(",")
            .mapNotNull { entry ->
                val parts = entry.split(":")
                if (parts.size == 2) {
                    val cid = parts[0].toLongOrNull()
                    val v = parts[1].toBooleanStrictOrNull()
                    if (cid != null && v != null) cid to v else null
                } else {
                    null
                }
            }
            .toMap()

        AppSettings(
            theme = ThemePreset.fromId(prefs[Keys.THEME]),
            ghost = GhostModeConfig(
                globalEnabled = prefs[Keys.GHOST_GLOBAL] ?: false,
                hideReadReceipts = prefs[Keys.GHOST_HIDE_READ] ?: true,
                hideTyping = prefs[Keys.GHOST_HIDE_TYPING] ?: true,
                readOnReply = prefs[Keys.GHOST_READ_ON_REPLY] ?: false,
                perChatOverrides = perChat,
            ),
            preserveDeletedMessages = prefs[Keys.PRESERVE_DELETED] ?: true,
            stripExif = prefs[Keys.STRIP_EXIF] ?: true,
            proxyUrl = prefs[Keys.PROXY_URL] ?: "",
            deviceIdMode = DeviceIdMode.fromId(prefs[Keys.DEVICE_ID_MODE]),
            customDeviceId = prefs[Keys.CUSTOM_DEVICE_ID] ?: "",
            quickReactionEmoji = prefs[Keys.QUICK_REACTION] ?: "❤️",
            customTabs = decodeCustomTabs(prefs[Keys.CUSTOM_TABS].orEmpty()),
            pinnedChatIds = decodeLongList(prefs[Keys.PINNED_CHATS].orEmpty()),
            archivedChatIds = decodeLongList(prefs[Keys.ARCHIVED_CHATS].orEmpty()).toSet(),
            localMutedChatIds = decodeLongList(prefs[Keys.LOCAL_MUTED_CHATS].orEmpty()).toSet(),
            dialogThreeLines = prefs[Keys.DIALOG_THREE_LINES] ?: false,
            archiveHiddenInList = prefs[Keys.ARCHIVE_HIDDEN_IN_LIST] ?: false,
            hasSeenIntro = prefs[Keys.HAS_SEEN_INTRO] ?: false,
        )
    }

    private fun decodeLongList(raw: String): List<Long> =
        raw.split(',').mapNotNull { it.trim().toLongOrNull() }.distinct()

    private fun encodeLongList(ids: Iterable<Long>): String =
        ids.distinct().joinToString(",")

    suspend fun togglePinnedChat(chatId: Long) {
        context.dataStore.edit { prefs ->
            val current = decodeLongList(prefs[Keys.PINNED_CHATS].orEmpty()).toMutableList()
            if (!current.remove(chatId)) {
                current.add(0, chatId)
            }
            prefs[Keys.PINNED_CHATS] = encodeLongList(current)
        }
    }

    suspend fun setChatsPinned(chatIds: Collection<Long>, pinned: Boolean) {
        context.dataStore.edit { prefs ->
            val current = decodeLongList(prefs[Keys.PINNED_CHATS].orEmpty()).toMutableList()
            if (pinned) {
                chatIds.forEach { id -> if (!current.contains(id)) current.add(0, id) }
            } else {
                current.removeAll(chatIds.toSet())
            }
            prefs[Keys.PINNED_CHATS] = encodeLongList(current)
        }
    }

    suspend fun setChatArchived(chatId: Long, archived: Boolean) {
        setChatsArchived(listOf(chatId), archived)
    }

    suspend fun setDialogThreeLines(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[Keys.DIALOG_THREE_LINES] = enabled }
    }

    suspend fun setArchiveHiddenInList(hidden: Boolean) {
        context.dataStore.edit { prefs -> prefs[Keys.ARCHIVE_HIDDEN_IN_LIST] = hidden }
    }

    suspend fun setChatsArchived(chatIds: Collection<Long>, archived: Boolean) {
        context.dataStore.edit { prefs ->
            val current = decodeLongList(prefs[Keys.ARCHIVED_CHATS].orEmpty()).toMutableSet()
            if (archived) current.addAll(chatIds) else current.removeAll(chatIds.toSet())
            prefs[Keys.ARCHIVED_CHATS] = encodeLongList(current)
        }
    }

    suspend fun toggleLocalMute(chatId: Long) {
        context.dataStore.edit { prefs ->
            val current = decodeLongList(prefs[Keys.LOCAL_MUTED_CHATS].orEmpty()).toMutableSet()
            if (!current.remove(chatId)) current.add(chatId)
            prefs[Keys.LOCAL_MUTED_CHATS] = encodeLongList(current)
        }
    }

    suspend fun setChatsLocalMuted(chatIds: Collection<Long>, muted: Boolean) {
        context.dataStore.edit { prefs ->
            val current = decodeLongList(prefs[Keys.LOCAL_MUTED_CHATS].orEmpty()).toMutableSet()
            if (muted) current.addAll(chatIds) else current.removeAll(chatIds.toSet())
            prefs[Keys.LOCAL_MUTED_CHATS] = encodeLongList(current)
        }
    }

    suspend fun clearAccountChatFlags() {
        context.dataStore.edit { prefs ->
            prefs.remove(Keys.PINNED_CHATS)
            prefs.remove(Keys.ARCHIVED_CHATS)
            prefs.remove(Keys.LOCAL_MUTED_CHATS)
            prefs.remove(Keys.GHOST_PER_CHAT)
        }
    }

    suspend fun setCustomTabs(tabs: List<CustomChatTab>) {
        context.dataStore.edit { it[Keys.CUSTOM_TABS] = encodeCustomTabs(tabs) }
    }

    suspend fun addCustomTab(tab: CustomChatTab) {
        context.dataStore.edit { prefs ->
            val existing = decodeCustomTabs(prefs[Keys.CUSTOM_TABS].orEmpty())
            val next = if (existing.any { it.id == tab.id }) existing else existing + tab
            prefs[Keys.CUSTOM_TABS] = encodeCustomTabs(next)
        }
    }

    suspend fun removeCustomTab(tabId: String) {
        context.dataStore.edit { prefs ->
            val next = decodeCustomTabs(prefs[Keys.CUSTOM_TABS].orEmpty()).filterNot { it.id == tabId }
            prefs[Keys.CUSTOM_TABS] = encodeCustomTabs(next)
        }
    }

    private fun encodeCustomTabs(tabs: List<CustomChatTab>): String =
        tabs.joinToString("\n") { t ->
            val encTitle = java.util.Base64.getEncoder().encodeToString(t.title.toByteArray(Charsets.UTF_8))
            listOf(
                t.id,
                encTitle,
                if (t.unreadOnly) "1" else "0",
                if (t.mutedOnly) "1" else "0",
                t.chatTypes.joinToString(","),
                t.includeChatIds.joinToString(","),
                t.excludeChatIds.joinToString(","),
            ).joinToString("\t")
        }

    private fun decodeCustomTabs(raw: String): List<CustomChatTab> {
        if (raw.isBlank()) return emptyList()
        return raw.lineSequence().mapNotNull { line ->
            val p = line.split('\t')
            if (p.size < 5 || p[0].isBlank()) return@mapNotNull null
            val title = runCatching {
                String(java.util.Base64.getDecoder().decode(p[1]), Charsets.UTF_8)
            }.getOrNull()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            CustomChatTab(
                id = p[0],
                title = title,
                unreadOnly = p[2] == "1",
                mutedOnly = p[3] == "1",
                chatTypes = p[4].split(',').filter { it.isNotBlank() }.toSet(),
                includeChatIds = p.getOrNull(5).orEmpty().split(',').mapNotNull { it.toLongOrNull() }.toSet(),
                excludeChatIds = p.getOrNull(6).orEmpty().split(',').mapNotNull { it.toLongOrNull() }.toSet(),
            )
        }.toList()
    }

    suspend fun setTheme(preset: ThemePreset) {
        context.dataStore.edit { it[Keys.THEME] = preset.id }
    }

    suspend fun setGhostGlobal(enabled: Boolean) {
        context.dataStore.edit { it[Keys.GHOST_GLOBAL] = enabled }
    }

    suspend fun setGhostHideRead(enabled: Boolean) {
        context.dataStore.edit { it[Keys.GHOST_HIDE_READ] = enabled }
    }

    suspend fun setGhostHideTyping(enabled: Boolean) {
        context.dataStore.edit { it[Keys.GHOST_HIDE_TYPING] = enabled }
    }

    suspend fun setGhostReadOnReply(enabled: Boolean) {
        context.dataStore.edit { it[Keys.GHOST_READ_ON_REPLY] = enabled }
    }

    suspend fun setChatGhostOverride(chatId: Long, enabled: Boolean?) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.GHOST_PER_CHAT].orEmpty()
                .split(",")
                .mapNotNull { entry ->
                    val parts = entry.split(":")
                    if (parts.size == 2) parts[0].toLongOrNull()?.let { it to parts[1] } else null
                }
                .toMap()
                .toMutableMap()
            if (enabled == null) {
                current.remove(chatId)
            } else {
                current[chatId] = enabled.toString()
            }
            prefs[Keys.GHOST_PER_CHAT] = current.entries.joinToString(",") { "${it.key}:${it.value}" }
        }
    }

    suspend fun setPreserveDeleted(enabled: Boolean) {
        context.dataStore.edit { it[Keys.PRESERVE_DELETED] = enabled }
    }

    suspend fun setStripExif(enabled: Boolean) {
        context.dataStore.edit { it[Keys.STRIP_EXIF] = enabled }
    }

    suspend fun setProxyUrl(url: String) {
        context.dataStore.edit { it[Keys.PROXY_URL] = url.trim() }
    }

    suspend fun setDeviceIdConfig(mode: DeviceIdMode, customId: String = "") {
        context.dataStore.edit {
            it[Keys.DEVICE_ID_MODE] = mode.id
            it[Keys.CUSTOM_DEVICE_ID] = customId.trim()
        }
    }

    suspend fun setQuickReaction(emoji: String) {
        context.dataStore.edit { it[Keys.QUICK_REACTION] = emoji }
    }

    suspend fun setHasSeenIntro(seen: Boolean) {
        context.dataStore.edit { it[Keys.HAS_SEEN_INTRO] = seen }
    }
}
