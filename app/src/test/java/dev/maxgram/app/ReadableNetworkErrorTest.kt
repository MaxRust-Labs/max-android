package dev.maxgram.app

import dev.maxgram.app.core.rust.readableMessage
import dev.maxgram.app.core.rust.uniffi.FfiException
import org.junit.Assert.assertEquals
import org.junit.Test

class ReadableNetworkErrorTest {
    @Test
    fun networkFailureShowsBridgeDetailWithoutExceptionWrapper() {
        val detail = "Network connection timed out"
        val error = FfiException.Network(detail = detail)

        assertEquals(detail, error.readableMessage())
    }

    @Test
    fun disconnectedFailureKeepsItsOwnDetailForTheBanner() {
        val detail = "Connection lost; retry when online"
        val error = FfiException.NotConnected(detail = detail)

        assertEquals(detail, error.readableMessage())
    }

    @Test
    fun overloadedFailureKeepsItsOwnDetail() {
        val detail = "client request capacity reached"
        val error = FfiException.Overloaded(detail = detail)

        assertEquals(detail, error.readableMessage())
    }
}
