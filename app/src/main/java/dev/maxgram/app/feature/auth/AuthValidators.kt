package dev.maxgram.app.feature.auth

import org.json.JSONObject
import java.security.SecureRandom

object AuthValidators {

    private val hexRegex = Regex("^[0-9a-fA-F]{16}$")
    private val secureRandom = SecureRandom()

    fun generateRandomDeviceIdHex(): String {
        val bytes = ByteArray(8)
        secureRandom.nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun validateCustomDeviceId(raw: String): String? {
        val clean = raw.trim()
        if (clean.isEmpty()) return "Введите 16 hex-символов или выберите другой режим"
        if (!hexRegex.matches(clean)) return "Device ID должен содержать ровно 16 символов 0-9 / a-f"
        return null
    }

    /**
     * Validates a `max.session.json` payload before handing it to Rust FFI.
     * Uses `org.json.JSONObject` (available in Android runtime and Robolectric; falls back cleanly
     * with a lightweight token check in plain JVM unit tests when stubbed).
     */
    fun validateSessionJson(raw: String): Result<String> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("JSON сессии пуст"))
        }
        if (!trimmed.startsWith("{") || !trimmed.endsWith("}")) {
            return Result.failure(IllegalArgumentException("Ожидается JSON-объект { ... } с полем login_token"))
        }
        val token = extractLoginToken(trimmed)
        if (token.isNullOrBlank()) {
            return Result.failure(IllegalArgumentException("В JSON отсутствует непустое поле login_token"))
        }
        return Result.success(trimmed)
    }

    internal fun extractLoginToken(json: String): String? {
        val parsed = runCatching {
            JSONObject(json).optString("login_token").takeIf { it.isNotBlank() }
        }
        if (parsed.isSuccess) return parsed.getOrNull()
        // Plain JVM unit test fallback where org.json throws "Stub!"
        val match = Regex("\"login_token\"\\s*:\\s*\"([^\"]+)\"").find(json)
        return match?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }
    }
}
