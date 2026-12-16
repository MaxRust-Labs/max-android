package dev.maxgram.app.feature.chat

/** Clear only the same draft that was sent successfully, never a later edit or reply selection. */
internal class ComposerSendGuard {
    private var revision = 0L

    fun noteDraftChange() {
        revision++
    }

    fun snapshot(): Long = revision

    data class AttachmentDraft(val revision: Long, val caption: String?)

    fun snapshotAttachment(text: String): AttachmentDraft =
        AttachmentDraft(snapshot(), text.trim().takeIf { it.isNotEmpty() })

    suspend fun submit(
        revision: Long,
        send: suspend () -> Unit,
        onUnchangedSuccess: () -> Unit,
    ) {
        send()
        if (revision == this.revision) {
            onUnchangedSuccess()
        }
    }
}
