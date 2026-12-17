package dev.maxgram.app.core.rust

import dev.maxgram.app.core.rust.uniffi.FfiException

fun Throwable.readableMessage(): String = when (this) {
    is FfiException.Api -> detail
    is FfiException.Network -> detail
    is FfiException.Auth -> detail
    is FfiException.NotConnected -> detail
    is FfiException.Storage -> detail
    is FfiException.InvalidArgument -> detail
    is FfiException.Overloaded -> detail
    is FfiException.Internal -> detail
    else -> message ?: toString()
}
