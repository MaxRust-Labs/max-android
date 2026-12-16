package dev.maxgram.app.feature.chat

/** The local placeholder ID cannot address a message on the server. */
internal fun hasServerMessageId(messageId: Long): Boolean = messageId != 0L
