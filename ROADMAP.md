[English](ROADMAP.md) · [Русский](ROADMAP.ru.md) · [All roadmaps](https://github.com/MaxRust-Labs/.github/blob/main/ROADMAP.md) · [0.2.0 · archive](https://github.com/MaxRust-Labs/max-android/milestone/1)

# MaxGram · Road to 1.0.0

Target 1:1 Telegram Android appearance, motion and gestures for comparable states. Use Komet as a MAX behavior reference and keep a single Kotlin and Compose client connected through MaxRust without MaxServer.

## Current cycle · [0.4.0](docs/roadmap/0.4.0.md)

Development build · Android 0.4.0 (`versionCode = 16`) · MaxRust 0.11.0 (`2a4a90b`).

Android 0.3.0 (`versionCode = 9`) · MaxRust `v0.3.0` (`ae7f7d1`) is complete (see [CHANGELOG.md](CHANGELOG.md)). Next cycle: [0.4.0](docs/roadmap/0.4.0.md). [MaxRust](https://github.com/MaxRust-Labs/max-rust/blob/main/ROADMAP.md)

MaxGram releases independently. Keep the SDK tag and Cargo.lock unchanged for UI, navigation and local state changes. If Rust already supports the operation, extend the bridge in max-android and rebuild Kotlin bindings and .so from one revision. A new MaxRust tag is needed only for a confirmed SDK gap or defect with no suitable existing tag.

Android 0.2.0 (`versionCode = 3`) · MaxRust `v0.2.0`. 0.2.0 · archive (#1–#8) is complete: verified in Linux CI, `scripts/smoke_apk.py`, and on a physical `arm64-v8a` device with a test account (login without `MaxServer`, chat list/history, mobile network resume, restart persistence, and sign-out). Android 0.3.0 (`versionCode = 9`) · MaxRust `v0.3.0` completed reliability milestones `0.2.1–0.2.6` (`SDK-01..05`, `SDK-08`, 10,000-event stress test, avatars/names, MAX tabs, photo bubbles, and live `BRP-NX1` checks).

[0.1.1](https://github.com/MaxRust-Labs/max-android/issues/1) · [0.1.2](https://github.com/MaxRust-Labs/max-android/issues/2) · [0.1.3](https://github.com/MaxRust-Labs/max-android/issues/3) · [0.1.4](https://github.com/MaxRust-Labs/max-android/issues/4) · [0.1.5](https://github.com/MaxRust-Labs/max-android/issues/5) · [0.1.6](https://github.com/MaxRust-Labs/max-android/issues/6) · [0.1.7](https://github.com/MaxRust-Labs/max-android/issues/7) · [0.2.0](https://github.com/MaxRust-Labs/max-android/issues/8) · [max-rust#1](https://github.com/MaxRust-Labs/max-rust/issues/1)

## Development cycles

Each release links to its increments, dependencies and acceptance checks. Numbers are provisional until tagged.

| Increments | Target | Outcome |
|---|---|---|
| 0.1.1–0.1.7 | [0.2.0](docs/roadmap/0.2.0.md) | Test client |
| 0.2.1–0.2.6 | [0.3.0](docs/roadmap/0.3.0.md) | Reliable messaging and the core Telegram UI |
| 0.3.1–0.3.6 | [0.4.0](docs/roadmap/0.4.0.md) | Telegram design system, chat list and navigation |
| 0.4.1–0.4.6 | [0.5.0](docs/roadmap/0.5.0.md) | Conversation experience |
| 0.5.1–0.5.5 | [0.6.0](docs/roadmap/0.6.0.md) | Photos, video and files |
| 0.6.1–0.6.5 | [0.7.0](docs/roadmap/0.7.0.md) | Voice, video messages and stickers |
| 0.7.1–0.7.5 | [0.8.0](docs/roadmap/0.8.0.md) | Search, contacts and profiles |
| 0.8.1–0.8.5 | [0.9.0](docs/roadmap/0.9.0.md) | Groups and channels |
| 0.9.1–0.9.5 | [0.10.0](docs/roadmap/0.10.0.md) | Notifications and background operation |
| 0.10.1–0.10.6 | [0.11.0](docs/roadmap/0.11.0.md) | Customization and privacy |
| 0.11.1–0.11.6 | [0.12.0](docs/roadmap/0.12.0.md) | Call history and calls |
| 0.12.1–0.12.5 | [0.13.0](docs/roadmap/0.13.0.md) | Stable beta |
| 0.13.1–0.13.5 | [1.0.0](docs/roadmap/1.0.0.md) | First stable release |

## Integration and release checks

The [Russian roadmap](ROADMAP.ru.md) maps each milestone to source components and end-to-end checks. Keep Telegram Android 13.4.6 (7421) fixed across releases. Compare Komet behavior with pinned MaxRust capabilities and implement each guarantee once. Grow the visual regression suite each cycle.

- **0.3–0.5** Establish list → chat → compose → send → back with reliable recovery. Extend the same components for folders, archive, selection, search, replies, gestures, formatting and forwarding. Check scroll position and ordering under concurrent updates.
- **0.6–0.7** Match media transitions and album geometry. Test interrupted transfers, storage exhaustion, permission changes and audio interruptions. Assess call transport.
- **0.8–0.9** Test search, profiles and deep links from cold start. Exercise role changes mid-action in groups and channels. Assess account switching and stories.
- **0.10–0.12** Route notification replies through one send path. Check Doze and process death. Verify isolation of drafts, queues and counters before enabling account switching. Gate calls on two-device media tests and teardown.
- **0.13–1.0** Freeze scope, audit accessibility, migrations and visual coverage. Verify the signed build on fresh installs and upgrades. Publish actual feature coverage and known differences. Require zero release blockers.

Default presentation follows the pinned Telegram build. Optional customization remains separate. Plugins, digital ID, NFC, custom cryptography, cloud storage, mini apps and screen sharing remain 1.x candidates.

## Compatibility and releases

[MAX Watch](https://github.com/MaxRust-Labs/.github/issues/3) tracks planned daily Mobile and Web checks. Servers may change without an APK update. Urgent fixes take the next free patch. Shift plans and issues, port fixes to main and never reuse tags.

[Release process, migrations, quality and 1.x](docs/roadmap/guide.md) · [Technical audit, architecture and SDK dependencies](docs/roadmap/architecture.md)
