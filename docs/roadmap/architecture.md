[English](architecture.md) · [Русский](architecture.ru.md) · [MaxGram](../../ROADMAP.md)

# MaxGram architecture and audit

Snapshot 60078e4. These source-level risks still need device measurements. Trace each event from the SDK through the [bridge](../../rust/max-android-ffi/src/bridge.rs), [DTOs](../../rust/max-android-ffi/src/dto.rs) and MaxRepository to the UI. Count received, skipped, recovered and unknown events, track last sync and network, decoding, SQLite and UI errors. Exclude message content, phone numbers, tokens and sessions from logs.

**0.3.0 release update (`versionCode = 9` · MaxRust `v0.3.0` `ae7f7d1`).** The original audit below records why these tasks existed. `SDK-01..05` and `SDK-08` are implemented and verified in `0.3.0` (see [CHANGELOG.md](../../CHANGELOG.md)): composite keyset pagination `(time, seq, message_id)`, `reconcile_after_lag`, outbox `(chat_id, cid)` reconciliation with `OutboxStatus::Uncertain`, observable `StorageError` propagation, resilient `MessageAttach` decoding, targeted `ChatRepository`, incremental `MessageGrouping`, transactional `upsert_message` with anti-delete tombstones, and a deterministic 10,000-event stress test.

## Risks and checks

| ID | Priority | Finding and action | Cycle |
|---|---|---|---|
| SYNC-01 | P0 | RecvError::Lagged only warns. Reconcile history, edits, deletes and reactions | 0.2.1–0.2.3 |
| SYNC-02 | P0 | Reactions and some deletes replace history with the latest 80 rows. Patch affected rows | 0.2.1 |
| SYNC-03 | P0 | distinctBy may keep stale data. Test edits during history loads | 0.2.1 |
| SYNC-04 | P0 | Time and text collide and DTO lacks cid. Reconcile local and server rows | 0.2.2 |
| SYNC-05 | P0 | Strict time cutoff risks skipping ties at page boundaries | 0.2.3 |
| SYNC-06 | P0 | Wildcard arm drops events. Classify them and forward supported types | 0.2.1–0.2.4 |
| ERR-01 | P0 | Repository ignores UpdateEventDto.Error. Surface failures and recovery actions | 0.1.5–0.2.1 |
| PERF-01 | P0 | Frequent events reload chats and folders. Coalesce requests | 0.2.4 |
| PERF-02 | P1 | Shared state triggers full regrouping. Recompute changed rows and neighbors | 0.2.4–0.3.2 |
| MSG-01 | P1 | Dedicated rendering covers PHOTO, STICKER, FILE, CONTROL. Expand coverage | 0.2.5–0.7.0 |
| MEDIA-01 | P1 | URI read into a full ByteArray. Bound transfer memory | 0.5.1–0.6.0 |
| CALL-01 | P2 | Partial SDK with no complete Android call bridge or UI | 0.11.1–0.12.0 |

## Component boundaries

Keep one Gradle app module and split packages incrementally. The SDK and SQLite own account state, protocol and outbox. Android owns Compose, permissions, notifications and media capture and playback. Keep protocol logic out of Kotlin and rawJson off the rendering path.

- 0.1.x — SessionManager and ConnectionManager own session, logout and network changes.
- 0.2.x — SyncManager keeps one subscription per session and preserves chat order. MessageRepository and ChatRepository merge local pages, network and events by (chatId, messageId) or pending (chatId, cid). Show SQLite first, page both ways and bound the memory window.
- 0.3.x–0.4.x — SettingsRepository and DataStore, separate immutable StateFlow snapshots for chat, input, typing, connection and selection. Use stable LazyColumn keys and contentType. Format dates and previews outside composition.
- 0.5.x–0.11.x — MediaRepository with Coil and Media3, ContactRepository, NotificationController and CallRepository. Scope data, drafts, cache and notifications by accountId. Separate call participants from media sessions.

## MaxRust requirements

Reproduce and test in the owning project first. Expose existing methods through UniFFI. Generate Kotlin and .so from the same revision. Verify the following SDK contracts.

| ID | Requirement and check | Android target |
|---|---|---|
| SDK-01 P0 | Time, seq and ID cursor or equivalent preserving ties | 0.2.3 |
| SDK-02 P0 | Recover reference state after queue overflow | 0.3.0 |
| SDK-03 P0 | Surface SQLite write errors currently ignored in runtime | 0.3.0 |
| SDK-04 P0 | v0.2.1 runtime emits MessageEdited. Verify a response plus an event produce one edit and one row update via FFI | 0.3.0 |
| SDK-05 P1 | Surface outbox retry acknowledgement or terminal failure | 0.3.0 |
| SDK-06 P1 | Stream large files without full copies | 0.6.0 |
| SDK-07 P1 | Progress and resource cleanup on cancellation | 0.6.0 |
| SDK-08 P1 | One invalid attachment preserves text and remaining items | 0.3.0+ |

## Interface

Use Nekogram [dialogs](https://github.com/Nekogram/Nekogram/blob/main/TMessagesProj/src/main/java/org/telegram/ui/DialogsActivity.java) and [chat](https://github.com/Nekogram/Nekogram/blob/main/TMessagesProj/src/main/java/org/telegram/ui/ChatActivity.java) as references. Build Compose components and review licenses before importing assets.

- Floating Chats, Contacts, Calls and Profile tabs as available. Rows 72–76 dp, avatars 54–56 dp and 40–42 dp in headers, touch targets at least 48 dp. Titles and body 16 sp, previews 14–15 sp, time 11–12 sp. Respect font scale.
- Swipe to reply, double tap to react, hold for menu and tap quotes to navigate. Auto-scroll only at the bottom, otherwise retain position and show a count. Hold mic to record and send to schedule or silence.
- Show progress for preparation, clock for pending network, one check for sent, two only for SDK-confirmed reads, retry on failure and a separate scheduled marker.
