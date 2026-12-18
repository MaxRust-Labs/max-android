package dev.maxgram.app

import dev.maxgram.app.core.rust.formatDeviceName
import dev.maxgram.app.core.rust.formatScreenSpec
import dev.maxgram.app.core.rust.resolveResourceProfile
import dev.maxgram.app.core.rust.uniffi.ResourceProfileDto
import org.junit.Assert.assertEquals
import org.junit.Test

class AndroidDeviceProfileTest {
    @Test
    fun formatsDeviceNameWithoutDuplicatingManufacturer() {
        assertEquals("Google Pixel 8", formatDeviceName("Google", "Pixel 8"))
        assertEquals("Xiaomi 14", formatDeviceName("Xiaomi", "Xiaomi 14"))
        assertEquals("HONOR BRP-NX1", formatDeviceName("HONOR", "BRP-NX1"))
        assertEquals("Android Device", formatDeviceName("", ""))
    }

    @Test
    fun formatsScreenAndSelectsResourceProfileFromMemoryClass() {
        assertEquals("420dpi 420dpi 1080x2400", formatScreenSpec(420, 1080, 2400))
        assertEquals(ResourceProfileDto.COMPACT, resolveResourceProfile(isLowRamDevice = true))
        assertEquals(ResourceProfileDto.STANDARD, resolveResourceProfile(isLowRamDevice = false))
    }
}
