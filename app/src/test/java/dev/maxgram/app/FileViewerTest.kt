package dev.maxgram.app

import dev.maxgram.app.feature.chat.launchFileViewer
import org.junit.Assert.assertEquals
import org.junit.Test

class FileViewerTest {
    @Test fun successfulLaunchDoesNotReportFailure() {
        var outcomes = ""
        launchFileViewer(onFailure = { outcomes += "error" }) { outcomes += "launch" }
        assertEquals("launch", outcomes)
    }

    @Test fun deniedLaunchReportsFailureOnce() {
        var errors = 0
        launchFileViewer(onFailure = { errors++ }) { throw SecurityException("denied") }
        assertEquals(1, errors)
    }
}
