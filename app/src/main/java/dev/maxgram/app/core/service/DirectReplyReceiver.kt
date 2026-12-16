package dev.maxgram.app.core.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.RemoteInput
import dev.maxgram.app.MaxGramApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class DirectReplyReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val chatId = intent.getLongExtra(EXTRA_CHAT_ID, -1L)
        if (chatId == -1L) return
        val messageId = intent.getLongExtra(EXTRA_MESSAGE_ID, 0L).takeIf { it != 0L }
        val messageTimeMs = intent.getLongExtra(EXTRA_MESSAGE_TIME, System.currentTimeMillis())

        val app = context.applicationContext as? MaxGramApplication ?: return
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (intent.action) {
                    ACTION_DIRECT_REPLY -> {
                        val replyText = RemoteInput.getResultsFromIntent(intent)
                            ?.getCharSequence(MaxNotificationHelper.KEY_TEXT_REPLY)
                            ?.toString()
                            ?.trim()
                            .orEmpty()
                        if (replyText.isNotEmpty()) {
                            app.repository.sendTextMessage(
                                chatId = chatId,
                                text = replyText,
                                replyToId = messageId,
                            )
                            MaxNotificationHelper.cancelChatNotification(context, chatId)
                        }
                    }

                    ACTION_MARK_READ -> {
                        app.repository.markReadIfAllowed(
                            chatId = chatId,
                            markMs = messageTimeMs,
                            messageId = messageId,
                            forceManual = true,
                        )
                        MaxNotificationHelper.cancelChatNotification(context, chatId)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_DIRECT_REPLY = "dev.maxgram.app.ACTION_DIRECT_REPLY"
        const val ACTION_MARK_READ = "dev.maxgram.app.ACTION_MARK_READ"
        const val EXTRA_CHAT_ID = "extra_chat_id"
        const val EXTRA_MESSAGE_ID = "extra_message_id"
        const val EXTRA_MESSAGE_TIME = "extra_message_time"
    }
}
