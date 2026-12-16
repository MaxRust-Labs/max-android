[English](ROADMAP.md) · [Русский](ROADMAP.ru.md) · [All roadmaps](https://github.com/MaxRust-Labs/.github/blob/main/ROADMAP.md) · [Milestone 0.2.0](https://github.com/MaxRust-Labs/max-android/milestone/1)

# max-android · 0.2.0

Publish a MaxGram test build and build instructions.

Each row links to its GitHub issue. Versions are targets, not published tags.

| Version | Work | Acceptance criteria |
|---|---|---|
| [0.1.1](https://github.com/MaxRust-Labs/max-android/issues/1) | Prepare the local 0.1.0 prototype for publication | Review tracked files. Exclude keys, sessions, local.properties and build artifacts |
| [0.1.2](https://github.com/MaxRust-Labs/max-android/issues/2) | Move max-android-ffi into rust/ and pin max-client | Build the arm64-v8a library and Kotlin bindings without a sibling max-rust |
| [0.1.3](https://github.com/MaxRust-Labs/max-android/issues/3) | Pin Gradle, NDK, Cargo and UniFFI tooling | Clean CI builds without a local F drive or Windows PowerShell |
| [0.1.4](https://github.com/MaxRust-Labs/max-android/issues/4) | Secure session storage and implement sign-out | Restart restores the session and signing out requires a fresh login |
| [0.1.5](https://github.com/MaxRust-Labs/max-android/issues/5) | Handle backgrounding, resume, events and network loss | Resume restores connectivity without duplicate subscriptions |
| [0.1.6](https://github.com/MaxRust-Labs/max-android/issues/6) | Test screens with the updated Mobile SDK | Verify launch, chat list, history and network errors on a device |
| [0.1.7](https://github.com/MaxRust-Labs/max-android/issues/7) | Automate test APK builds in CI | Install the resulting arm64-v8a APK and verify startup |
| [0.2.0](https://github.com/MaxRust-Labs/max-android/issues/8) | Publish a MaxGram test build and build instructions | Connect directly via MaxRust 0.2.x without MaxServer. Verify matching Kotlin and Rust revisions |

Related work · [max-rust#1](https://github.com/MaxRust-Labs/max-rust/issues/1)

## When MAX changes

Plan daily checks of public Mobile and Web versions and offline tests via [MAX Watch](https://github.com/MaxRust-Labs/.github/issues/3). Server changes can be silent. Verify live behavior manually before releases and after incident reports. Keep account data out of CI.

Add a regression test for each confirmed break. A critical fix takes the next free patch number on the affected project. Shift planned numbers in both roadmaps and issues, and port the fix to main. Never reuse tags.
