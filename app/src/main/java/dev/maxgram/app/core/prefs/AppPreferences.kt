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
    MIDNIGHT("midnight", "Telegram Midnight"),
    AMOLED("amoled", "AMOLED Obsidian"),
    MONET("monet", "Android 16 Monet"),
    DAYLIGHT("daylight", "Daylight Clean");

    companion object {
        fun fromId(id: String?): ThemePreset =
            entries.firstOrNull { it.id == id } ?: MIDNIGHT
    }
}

enum class DevicePresetOption(val id: String, val label: String) {
    PIXEL_8("pixel8", "Google Pixel 8"),
    SAMSUNG_S24("samsung_s24", "Samsung Galaxy S24"),
    XIAOMI_14("xiaomi14", "Xiaomi 14"),
    ONEPLUS_12("oneplus12", "OnePlus 12");

    companion object {
        fun fromId(id: String?): DevicePresetOption =
            entries.firstOrNull { it.id == id } ?: PIXEL_8
    }
}

enum class ResourceProfileOption(val id: String, val label: String) {
    COMPACT("compact", "Compact (128 сообщений/чат)"),
    STANDARD("standard", "Standard (512 сообщений/чат)"),
    DESKTOP("desktop", "Desktop (2048 сообщений/чат)");

    companion object {
        fun fromId(id: String?): ResourceProfileOption =
            entries.firstOrNull { it.id == id } ?: COMPACT
    }
}

data class AppSettings(
    val theme: ThemePreset = ThemePreset.MIDNIGHT,
    val ghost: GhostModeConfig = GhostModeConfig(),
    val preserveDeletedMessages: Boolean = true,
    val stripExif: Boolean = true,
    val proxyUrl: String = "",
    val devicePreset: DevicePresetOption = DevicePresetOption.PIXEL_8,
    val resourceProfile: ResourceProfileOption = ResourceProfileOption.COMPACT,
    val quickReactionEmoji: String = "❤️",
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
        val DEVICE_PRESET = stringPreferencesKey("device_preset")
        val RESOURCE_PROFILE = stringPreferencesKey("resource_profile")
        val QUICK_REACTION = stringPreferencesKey("quick_reaction")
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
            devicePreset = DevicePresetOption.fromId(prefs[Keys.DEVICE_PRESET]),
            resourceProfile = ResourceProfileOption.fromId(prefs[Keys.RESOURCE_PROFILE]),
            quickReactionEmoji = prefs[Keys.QUICK_REACTION] ?: "❤️",
        )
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

    suspend fun setDevicePreset(preset: DevicePresetOption) {
        context.dataStore.edit { it[Keys.DEVICE_PRESET] = preset.id }
    }

    suspend fun setResourceProfile(profile: ResourceProfileOption) {
        context.dataStore.edit { it[Keys.RESOURCE_PROFILE] = profile.id }
    }

    suspend fun setQuickReaction(emoji: String) {
        context.dataStore.edit { it[Keys.QUICK_REACTION] = emoji }
    }
}
