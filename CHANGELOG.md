# Changelog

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
