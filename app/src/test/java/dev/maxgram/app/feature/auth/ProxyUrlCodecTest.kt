package dev.maxgram.app.feature.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ProxyUrlCodecTest {

    @Test
    fun parseAndFormat_socks5WithCredentials() {
        val raw = "socks5://user%40mail:p%3Ass@proxy.example.com:1080"
        val parsed = ProxyUrlCodec.parse(raw)
        assertEquals(ProxyProtocol.SOCKS5, parsed.protocol)
        assertEquals("proxy.example.com", parsed.host)
        assertEquals("1080", parsed.port)
        assertEquals("user@mail", parsed.username)
        assertEquals("p:ss", parsed.password)
        assertEquals(raw, ProxyUrlCodec.format(parsed))
    }

    @Test
    fun parseAndFormat_httpWithoutCredentials() {
        val parsed = ProxyUrlCodec.parse("http://127.0.0.1:8080")
        assertEquals(ProxyProtocol.HTTP, parsed.protocol)
        assertEquals("127.0.0.1", parsed.host)
        assertEquals("8080", parsed.port)
        assertEquals("", parsed.username)
        assertEquals("http://127.0.0.1:8080", ProxyUrlCodec.format(parsed))
    }

    @Test
    fun validate_rejectsInvalidHostAndPort() {
        assertNull(ProxyUrlCodec.validate(ProxyConfig(protocol = ProxyProtocol.NONE)))
        assertNotNull(ProxyUrlCodec.validate(ProxyConfig(ProxyProtocol.SOCKS5, host = "", port = "1080")))
        assertNotNull(ProxyUrlCodec.validate(ProxyConfig(ProxyProtocol.SOCKS5, host = "bad host", port = "1080")))
        assertNotNull(ProxyUrlCodec.validate(ProxyConfig(ProxyProtocol.SOCKS5, host = "127.0.0.1", port = "99999")))
        assertNull(ProxyUrlCodec.validate(ProxyConfig(ProxyProtocol.SOCKS5, host = "127.0.0.1", port = "1080")))
    }

    @Test
    fun format_noneReturnsEmpty() {
        assertEquals("", ProxyUrlCodec.format(ProxyConfig(protocol = ProxyProtocol.NONE, host = "127.0.0.1")))
    }

    @Test
    fun preservesLiteralPlusAndRejectsAmbiguousHosts() {
        val parsed = ProxyUrlCodec.parse("socks5://a+b@example.org:1080")
        assertEquals("a+b", parsed.username)
        assertEquals(parsed, ProxyUrlCodec.parse(ProxyUrlCodec.format(parsed)))
        assertNotNull(ProxyUrlCodec.validate(parsed.copy(host = "example.org/path")))
        assertNotNull(ProxyUrlCodec.validate(parsed.copy(username = "", password = "test")))
    }
}
