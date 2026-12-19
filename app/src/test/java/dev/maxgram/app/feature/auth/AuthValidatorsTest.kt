package dev.maxgram.app.feature.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthValidatorsTest {

    @Test
    fun validateCustomDeviceId_requires16HexChars() {
        assertNull(AuthValidators.validateCustomDeviceId("a1b2c3d4e5f60718"))
        assertNull(AuthValidators.validateCustomDeviceId("A1B2C3D4E5F60718"))
        assertNotNull(AuthValidators.validateCustomDeviceId(""))
        assertNotNull(AuthValidators.validateCustomDeviceId("short"))
        assertNotNull(AuthValidators.validateCustomDeviceId("g1b2c3d4e5f60718"))
    }

    @Test
    fun generateRandomDeviceIdHex_matchesValidator() {
        val id = AuthValidators.generateRandomDeviceIdHex()
        assertEquals(16, id.length)
        assertNull(AuthValidators.validateCustomDeviceId(id))
    }

    @Test
    fun validateSessionJson_checksLoginToken() {
        assertTrue(AuthValidators.validateSessionJson("").isFailure)
        assertTrue(AuthValidators.validateSessionJson("not-json").isFailure)
        assertTrue(AuthValidators.validateSessionJson("""{"device_id":"123"}""").isFailure)
        assertTrue(AuthValidators.validateSessionJson("""{"login_token":""}""").isFailure)
        assertTrue(AuthValidators.validateSessionJson("""{"login_token":"abc123"}""").isSuccess)
    }
}
