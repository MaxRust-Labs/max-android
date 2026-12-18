package dev.maxgram.app

import dev.maxgram.app.feature.chat.ReadMarkerGate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ReadMarkerGateTest {
    @Test
    fun gateDebounces350MsHoldsTransitionsAndCancelsOnDispose() = runTest {
        var flushes = 0
        val gate = ReadMarkerGate(
            scope = this,
            onFlush = { flushes++ },
        )

        // Hold prevents flush even after 350ms
        gate.hold()
        gate.schedule()
        advanceTimeBy(500)
        runCurrent()
        assertEquals(0, flushes)

        // Releasing schedules 350ms trailing flush
        gate.release()
        advanceTimeBy(349)
        runCurrent()
        assertEquals(0, flushes)

        advanceTimeBy(1)
        runCurrent()
        assertEquals(1, flushes)

        // Dispose cancels pending timer cleanly
        gate.schedule()
        advanceTimeBy(200)
        gate.dispose()
        advanceTimeBy(500)
        runCurrent()
        assertEquals(1, flushes)
    }
}
