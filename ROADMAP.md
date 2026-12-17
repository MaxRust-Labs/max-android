[English](ROADMAP.md) · [Русский](ROADMAP.ru.md) · [All roadmaps](https://github.com/MaxRust-Labs/.github/blob/main/ROADMAP.md) · [Milestone 0.2.0](https://github.com/MaxRust-Labs/max-android/milestone/1)

# MaxGram · Road to 1.0.0

Build a responsive Kotlin and Compose client for MAX with Telegram-style navigation and [Nekogram](https://github.com/Nekogram/Nekogram/) customization. Prioritize message delivery and history integrity before expanding the UI. Connect through MaxRust without MaxServer.

## Next release · [0.2.0](docs/roadmap/0.2.0.md)

Android 0.2.0 (`versionCode = 3`) · MaxRust `v0.2.0`. Milestone 0.2.0 (#1–#8) is complete: verified in Linux CI, `scripts/smoke_apk.py`, and on a physical `arm64-v8a` device with a test account (login without `MaxServer`, chat list/history, mobile network resume, restart persistence, and sign-out). Next cycle: [0.3.0](docs/roadmap/0.3.0.md).

[0.1.1](https://github.com/MaxRust-Labs/max-android/issues/1) · [0.1.2](https://github.com/MaxRust-Labs/max-android/issues/2) · [0.1.3](https://github.com/MaxRust-Labs/max-android/issues/3) · [0.1.4](https://github.com/MaxRust-Labs/max-android/issues/4) · [0.1.5](https://github.com/MaxRust-Labs/max-android/issues/5) · [0.1.6](https://github.com/MaxRust-Labs/max-android/issues/6) · [0.1.7](https://github.com/MaxRust-Labs/max-android/issues/7) · [0.2.0](https://github.com/MaxRust-Labs/max-android/issues/8) · [max-rust#1](https://github.com/MaxRust-Labs/max-rust/issues/1)

## Development cycles

Each release links to its increments, dependencies and acceptance checks. Numbers are provisional until tagged.

| Increments | Target | Outcome |
|---|---|---|
| 0.1.1–0.1.7 | [0.2.0](docs/roadmap/0.2.0.md) | Test client |
| 0.2.1–0.2.6 | [0.3.0](docs/roadmap/0.3.0.md) | Reliable messaging |
| 0.3.1–0.3.5 | [0.4.0](docs/roadmap/0.4.0.md) | Chat list and navigation |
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

## Compatibility and releases

[MAX Watch](https://github.com/MaxRust-Labs/.github/issues/3) tracks planned daily Mobile and Web checks. Servers may change without an APK update. Urgent fixes take the next free patch. Shift plans and issues, port fixes to main and never reuse tags.

[Release process, migrations, quality and 1.x](docs/roadmap/guide.md) · [Technical audit, architecture and SDK dependencies](docs/roadmap/architecture.md)
