package dev.maxgram.app.core.service

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DefaultNetworkTrackerTest {
    @Test fun initialAndRepeatedCallbacksDoNotReconnect() {
        val tracker = DefaultNetworkTracker()
        assertFalse(tracker.available(1))
        assertFalse(tracker.available(1))
    }

    @Test fun handoffIgnoresLateLossOfPreviousNetwork() {
        val tracker = DefaultNetworkTracker()
        tracker.available(1)
        assertTrue(tracker.available(2))
        tracker.lost(1)
        assertFalse(tracker.available(2))
    }

    @Test fun sameNetworkReturningAfterLossReconnectsOnce() {
        val tracker = DefaultNetworkTracker()
        tracker.available(1)
        tracker.lost(1)
        assertTrue(tracker.available(1))
        assertFalse(tracker.available(1))
    }
}
