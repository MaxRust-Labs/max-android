package dev.maxgram.app.feature.auth

import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

enum class ProxyProtocol(val label: String, val scheme: String?, val defaultPort: String) {
    NONE("Р’С‹РєР»СЋС‡РµРЅ", null, ""),
    SOCKS5("SOCKS5", "socks5", "1080"),
    HTTP("HTTP", "http", "8080"),
}

data class ProxyConfig(
    val protocol: ProxyProtocol = ProxyProtocol.NONE,
    val host: String = "",
    val port: String = "1080",
    val username: String = "",
    val password: String = "",
) {
    val isEnabled: Boolean get() = protocol != ProxyProtocol.NONE && host.isNotBlank()
}

object ProxyUrlCodec {

    fun parse(raw: String): ProxyConfig {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ProxyConfig()

        val schemeSep = trimmed.indexOf("://")
        val (protocol, remainder) = if (schemeSep > 0) {
            val scheme = trimmed.substring(0, schemeSep).lowercase()
            val proto = when (scheme) {
                "socks5", "socks5h", "socks" -> ProxyProtocol.SOCKS5
                "http", "https" -> ProxyProtocol.HTTP
                else -> ProxyProtocol.SOCKS5
            }
            proto to trimmed.substring(schemeSep + 3)
        } else {
            ProxyProtocol.SOCKS5 to trimmed
        }

        val withoutPath = remainder.substringBefore('/').substringBefore('?').substringBefore('#')
        val atIndex = withoutPath.lastIndexOf('@')
        val (credsPart, hostPortPart) = if (atIndex >= 0) {
            withoutPath.substring(0, atIndex) to withoutPath.substring(atIndex + 1)
        } else {
            "" to withoutPath
        }

        val (username, password) = if (credsPart.isNotEmpty()) {
            val colonIdx = credsPart.indexOf(':')
            if (colonIdx >= 0) {
                decode(credsPart.substring(0, colonIdx)) to decode(credsPart.substring(colonIdx + 1))
            } else {
                decode(credsPart) to ""
            }
        } else {
            "" to ""
        }

        val (host, port) = if (hostPortPart.startsWith("[")) {
            val closeBracket = hostPortPart.indexOf(']')
            if (closeBracket > 0) {
                val ipv6 = hostPortPart.substring(1, closeBracket)
                val portTail = hostPortPart.substring(closeBracket + 1).removePrefix(":")
                ipv6 to portTail.ifBlank { protocol.defaultPort }
            } else {
                hostPortPart to protocol.defaultPort
            }
        } else {
            val colonIdx = hostPortPart.lastIndexOf(':')
            if (colonIdx > 0) {
                hostPortPart.substring(0, colonIdx) to hostPortPart.substring(colonIdx + 1).ifBlank { protocol.defaultPort }
            } else {
                hostPortPart to protocol.defaultPort
            }
        }

        return ProxyConfig(
            protocol = protocol,
            host = host.trim(),
            port = port.trim(),
            username = username,
            password = password,
        )
    }

    fun validate(config: ProxyConfig): String? {
        if (config.protocol == ProxyProtocol.NONE) return null
        val host = config.host.trim()
        if (host.isEmpty()) return "РЈРєР°Р¶РёС‚Рµ Р°РґСЂРµСЃ СЃРµСЂРІРµСЂР° (host)"
        if (host.any(Char::isWhitespace)) {
            return "РђРґСЂРµСЃ СЃРµСЂРІРµСЂР° РЅРµ РґРѕР»Р¶РµРЅ СЃРѕРґРµСЂР¶Р°С‚СЊ РїСЂРѕР±РµР»С‹"
        }
        if (host.any { it in "/?#@" || it.isISOControl() }) return "Укажите только адрес сервера"
        if (config.password.isNotEmpty() && config.username.isBlank()) return "Введите имя пользователя"
        val portNum = config.port.trim().toIntOrNull()
        if (portNum == null || portNum !in 1..65535) return "РџРѕСЂС‚ РґРѕР»Р¶РµРЅ Р±С‹С‚СЊ С‡РёСЃР»РѕРј РѕС‚ 1 РґРѕ 65535"
        return null
    }

    fun format(config: ProxyConfig): String {
        val scheme = config.protocol.scheme ?: return ""
        val host = config.host.trim()
        if (host.isEmpty()) return ""
        val port = config.port.trim().ifEmpty { config.protocol.defaultPort }
        val user = config.username.trim()
        val pass = config.password
        val authPrefix = when {
            user.isNotEmpty() && pass.isNotEmpty() -> "${encode(user)}:${encode(pass)}@"
            user.isNotEmpty() -> "${encode(user)}@"
            else -> ""
        }
        val formattedHost = if (host.contains(':') && !host.startsWith('[')) "[$host]" else host
        return "$scheme://$authPrefix$formattedHost:$port"
    }

    private fun encode(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.name()).replace("+", "%20")

    private fun decode(value: String): String =
        runCatching {
            URLDecoder.decode(value.replace("+", "%2B"), StandardCharsets.UTF_8.name())
        }.getOrDefault(value)
}
