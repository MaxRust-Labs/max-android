package dev.maxgram.app.feature.chat

import android.content.ActivityNotFoundException

internal fun launchFileViewer(onFailure: () -> Unit, launch: () -> Unit) {
    try {
        launch()
    } catch (_: ActivityNotFoundException) {
        onFailure()
    } catch (_: SecurityException) {
        onFailure()
    }
}
