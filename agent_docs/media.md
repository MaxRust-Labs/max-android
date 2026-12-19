# Files and media

Trace a file from selection to upload or from the repository to the viewer. Inspect [MaxRepository](../app/src/main/java/dev/maxgram/app/core/rust/MaxRepository.kt), [ExifStripper](../app/src/main/java/dev/maxgram/app/core/stealth/ExifStripper.kt) and [FileViewerTest](../app/src/test/java/dev/maxgram/app/FileViewerTest.kt).

- Request the narrowest URI access needed. Check revoked permission, a missing provider and unknown length. Treat remote filenames and MIME declarations as untrusted input.
- Bound reads and decode dimensions. Stream large content off the UI thread, close resources on cancellation and remove partial files. Preserve the source when transforming metadata.
- Scope private cache entries to the account and attachment. Avoid logging download URLs. Expose only the selected file to an external viewer with temporary read access.

Test malformed content, large images, insufficient space, offline retry, cancellation during transfer and logout during preview. Verify retries do not duplicate sends.
