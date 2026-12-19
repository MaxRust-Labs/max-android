# Architecture

Follow an action from [feature code](../app/src/main/java/dev/maxgram/app/feature/) into its ViewModel, then [the repositories](../app/src/main/java/dev/maxgram/app/core/rust/) and the [Rust bridge](../rust/max-android-ffi/src/). Keep protocol details out of Compose and Android lifecycle objects out of Rust.

- Use MaxRepository for session coordination. Inspect ChatRepository and MessageRepository for existing list and history behavior before introducing a second cache.
- Trace incoming changes through SyncManager and its callbacks. Test a duplicate event, a delayed response after reconnect and the same change made on another device. Prevent stale snapshots from replacing newer state.
- For background work inspect [core/service](../app/src/main/java/dev/maxgram/app/core/service/), including network changes and direct replies. Tie jobs to the active account and cancel obsolete work on logout.

For each synchronized action document its source of truth, loading and error states, refresh trigger and reconciliation after failure. Verify the [SDK contract](protocol.md) before assigning a local fallback.
