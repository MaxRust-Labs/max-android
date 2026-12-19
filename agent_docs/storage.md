# Account state and persistence

Map each value to a device, account or conversation before selecting a key. Inspect [AppPreferences and DraftStore](../app/src/main/java/dev/maxgram/app/core/prefs/), [stealth state](../app/src/main/java/dev/maxgram/app/core/stealth/) and [session handling](../app/src/main/java/dev/maxgram/app/core/rust/MaxRepository.kt).

Keep authentication material in the session layer. Never copy session JSON, proxy credentials or login codes into diagnostics or ordinary preferences. Check account identity again before applying late asynchronous results.

For a migration, test existing values, missing fields, interrupted writes and a second run. Preserve the old representation until the replacement is durable. A read failure must not silently erase user data.

Test restart, session expiry, explicit logout and switching between two synthetic accounts with the same chat ID. Check drafts, cached previews, notifications and delayed events for cross-account leakage. Extend DraftStoreTest or GhostReadStoreTest where applicable.
