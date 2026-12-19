# Changelog

## 0.4.0 (unreleased)

- Updated authentication, country selection, phone masks, proxy validation, app theme and root navigation.
- Added chat previews, multi-select, archive undo, swipes and local search across chats and indexed messages.
- Pinned MaxRust 0.11.0 at 2a4a90b. Added MAX folder membership, favorites and notification writes. The archive stays local to each account.
- Pending verification includes live MAX synchronization, visual comparison and upgrade checks.

## 0.3.0

- Pinned `max-android-ffi` to `max-rust` `v0.3.0` (`ae7f7d1`, removed local `[patch]`, verified `--locked` build directly from GitHub).
- Completed `0.2.2–0.2.6` reliability milestones:
  - `SDK-05` outbox (`OutboxStatus::Uncertain`, pre-send `Sending`, `(chat_id, cid)` history reconciliation, permanent error classification, account/session isolation, `StableMessageKey`).
  - `SDK-01` composite keyset pagination `(time, seq, message_id)` in both directions, `MessageRanges`, `ChatScrollMemory` + configurable `ScrollAnchorPolicy`, deferred bottom messages, and interactive `TelegramNavigationHost` with `PredictiveBackHandler`.
  - `SDK-02` `reconcile_after_lag` with 2-minute settle window.
  - `PERF-01` / `PERF-02` targeted per-`chatId` `ChatRepository`, incremental `MessageGrouping`, `ReadMarkerGate` (350 ms debounce), `GhostReadStore` (`15 -> 0 -> 3`), and Telegram-faithful dialog/header/bubble/date-pill UI.
  - `SDK-03` observable `StorageError` propagation end-to-end (including `save_folders`) and `SDK-08` resilient `MessageAttach` decoding preserving text on malformed payloads.
  - `SDK-04` transactional `upsert_message` + `message_edit_history`, `update_time` monotonicity, anti-delete protection against `REMOVED` stubs, `deleted_messages` tombstones, `MessagesApi::delete` persistence, and deterministic 10,000-event stress test.
- Live device fixes & UX improvements:
  - **Avatars:** decoded `Chat.baseIconUrl` / `baseRawIconUrl` / `icon`, persisted and resolved own profile avatar in drawer, configured Coil 3 `SingletonImageLoader.Factory` (`OkHttp` timeouts, 256 MB `DiskCache`, 25% `MemoryCache`, `MaxImage` error logging).
  - **Names & profile:** persisted `LoginResponse.profile.contact` to SQLite, queued unknown contacts after `hydrate_cache`, called `contacts().sync(0)` on login, emitted `ProfileUpdated` and targeted `ChatUpdated` after contact resolution.
  - **Top category tabs:** default purely to MAX server folders (including `all.chat.folder` / `Все`, `Новые`, `Каналы`) with a `+` `CategoriesManagementSheet` to add/remove custom local tabs and quick presets.
  - **Photos & previews:** added `previewUrl` / `mp4Url` / `photoToken` / `gif`, clean `preview_label()` (no `[Фото 1024x1024]` or `[Кнопки]` in chat list previews), `aspectRatio` photo bubbles with error retry state (interactive bot keyboards remain deferred).
  - **UI performance:** pure in-memory folder/custom-tab filtering on `Dispatchers.Default` (zero FFI round-trips on unfiltered updates), debounced search, lazy `get_message_raw_json` for DevTools, hoisted `rememberTextMeasurer()`, `contentType` on `LazyColumn`, cached `MaxAvatar` regex/brush/initials, and off-main-thread persistence in `GhostReadStore` / `onPause`.
- Fixed additional audit bugs: `save_folders` emitting `StorageError`, single Ghost-adjusted update in `onChatMessageChanged`, Ghost-adjusted `filteredChats`, safe `HorizontalPager` index clamping, `folders` empty-delta protection, unified `ChatViewModel` key.
- Bumped `max-android-ffi` to `0.3.0` and Android `versionCode` to `9`, `versionName` to `0.3.0`.
- Verified `max-rust v0.3.0` (79/79 tests incl. 10,000-event stress), `max-android-ffi` (9 unit + 2 integration), Android JVM unit tests, Lint, and live `BRP-NX1` (`arm64-v8a`) device checks (avatars, resolved names, MAX tabs, photo bubbles, 50th pct `6 ms` / GPU 99th pct `7 ms`).

## 0.2.1

- Upgraded `max-android-ffi` and generated UniFFI Kotlin bindings to `max-rust` `v0.2.1` (`Cargo.toml` + `Cargo.lock`).
- Replaced hardcoded `DevicePresetOption` spoofing and user-facing `ResourceProfileOption` message limit pickers in `SettingsScreen` / `AppPreferences` with automatic `AndroidDeviceProfile` detection (`UserAgentDto` from `Build` / display metrics / locale / timezone, and RAM-based `ResourceProfileDto`), plus an optional advanced `deviceId` selector on `AuthScreen` (defaulting to random 16-hex ID).
- Introduced `SyncManager` and `MessageRepository` with Telegram-style automatic viewport-driven bidirectional pagination (`openChat`, `loadOlder`, `loadNewer`, `jumpToLatest`), fresher-wins merge (`SYNC-03`), and targeted in-place reaction/edit/delete updates (`SYNC-02`) preserving 500+ loaded rows and scroll position.
- Exposed `UpdateEventDto::Lagged`, `UpdateEventDto::UnknownEvent`, reaction counters on `ReactionsChanged` / `react_message` / `cancel_reaction`, `deleted_at_ms` on `MessagesDeleted`, and recoverable `syncError` banners (`ERR-01`).
- Bumped Android `versionCode` to `4` and `versionName` to `0.2.1`.

## 0.2.0

- Upgraded `max-android-ffi` and generated UniFFI Kotlin bindings to `max-rust` `v0.2.0` (`Cargo.toml` + `Cargo.lock`).
- Added `ResourceProfileDto` (`Compact` default for mobile: 128 confirmed messages/chat and 128 queue capacities, `Standard`, `Desktop`) plus configurable `connect_timeout_secs`, `request_timeout_secs`, and `max_reconnect_attempts` in `ClientOptionsDto`, `AppPreferences`, and `SettingsScreen`.
- Added explicit `FfiError::Overloaded` mapping and `ErrorExt.readableMessage()` support, plus `reconnect_now()` detection of stopped actors and automatic client recreation in `MaxRepository` when builder options change.
- Bumped Android `versionCode` to `3` and `versionName` to `0.2.0`.
- Updated `MaxGram Android CI` to execute all `max-android-ffi` unit and offline session tests and verify all five `max-rust` crates are locked to the same tag.
- Verified on a physical `arm64-v8a` device (`BRP-NX1`, Android 10+): `scripts/smoke_apk.py`, login and direct connection via `max-rust v0.2.0` without `MaxServer`, chat list/history, mobile network resilience/resume, session persistence across restart, and sign-out requiring fresh login.

## 0.1.7-preview.1

- Verified Gradle wrapper checksum and pinned `max-rust` `v0.1.2` revision in CI.
- Isolated session files from `FileProvider` and device backup/transfer, handled sign-out failures cleanly, and queued events per connection.
- Added `scripts/smoke_apk.py`, APK signing verification, SHA-256 checksums, and SDK provenance output in CI.
