package dev.maxgram.app.core.service

// ConnectivityManager serializes callbacks for a registration.
internal class DefaultNetworkTracker {
    private var current: Long? = null
    private var interrupted = false

    fun available(handle: Long): Boolean {
        val reconnect = interrupted || (current != null && current != handle)
        current = handle
        interrupted = false
        return reconnect
    }

    fun lost(handle: Long) {
        if (current == handle) interrupted = true
    }
}
