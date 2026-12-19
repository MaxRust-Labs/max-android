<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="./docs/assets/maxgram-banner-dark.svg" />
    <source media="(prefers-color-scheme: light)" srcset="./docs/assets/maxgram-banner-light.svg" />
    <img alt="MaxGram · Android client" src="./docs/assets/maxgram-banner-dark.svg" width="100%" />
  </picture>
</p>

[Roadmap to 1.0.0](./ROADMAP.md) · [Milestone](https://github.com/MaxRust-Labs/max-android/milestone/1) · [All roadmaps](https://github.com/MaxRust-Labs/.github/blob/main/ROADMAP.md)

<p align="center">
  <strong>English</strong> · <a href="./README.ru.md">Русская версия</a> &nbsp;·&nbsp; <a href="https://github.com/MaxRust-Labs">MaxRust Labs</a> &nbsp;·&nbsp; <a href="https://github.com/MaxRust-Labs/max-rust">MaxRust SDK</a>
</p>

# MaxGram

An independent Android client for MAX built with **Kotlin, Jetpack Compose and Rust**. MaxGram connects directly through the MaxRust SDK and does not require MaxServer.

> [!IMPORTANT]
> **0.4.0 (debug build, `versionCode = 16`).** MaxGram is unofficial and is not affiliated with or endorsed by MAX or VK. The build below creates a debug APK, not a signed release.

---

## Highlights

- **Native Android UI.** The app uses Jetpack Compose.
- **Direct connection.** The Rust SDK handles communication with MAX without a gateway.
- **One build for Kotlin and Rust.** Gradle builds the Rust library, generates Kotlin bindings with UniFFI and packages both in the APK.

## Build MaxGram

**Requirements:** JDK 17+, Android SDK 36, NDK `30.0.16248370`, and stable Rust. Set `ANDROID_HOME` to your SDK directory. The current build targets **Android 10+ (API 29), arm64-v8a**.

```sh
git clone https://github.com/MaxRust-Labs/max-android.git
cd max-android
rustup target add aarch64-linux-android
cargo install cargo-ndk --locked
./gradlew :app:assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`. On Windows, use `.\gradlew.bat :app:assembleDebug` instead of `./gradlew`.

---

## Architecture

| Component | Purpose |
| :--- | :--- |
| [app](./app) | Android app, Compose UI and JVM tests |
| [rust/max-android-ffi](./rust/max-android-ffi) | Rust bridge that exposes the SDK to Kotlin through UniFFI |
| [app/build.gradle.kts](./app/build.gradle.kts) | Builds the bridge with `cargo-ndk`, generates bindings and packages the native library |
| [MaxRust SDK](https://github.com/MaxRust-Labs/max-rust) | Mobile protocol and client runtime; currently pinned to `0.11.0 @ 2a4a90b` |

## Build & Verification

Run the existing JVM tests without signing into MAX:

```sh
./gradlew :app:testDebugUnitTest
```

Passing these tests does not verify connectivity or startup on a physical Android device.

**Windows paths:** if the NDK linker or Gradle test worker cannot open files under a non-ASCII user path, pass `-PrustSysroot=<path>` with an ASCII alias for `rustc --print sysroot` and `-g <ascii_gradle_home>` (for example, an NTFS junction to `.gradle`).

## Documentation

| Document | Contents |
| :--- | :--- |
| [ROADMAP.md](./ROADMAP.md) | Android milestones and release criteria |
| [MaxRust architecture](https://github.com/MaxRust-Labs/max-rust/blob/main/docs/architecture.md) | SDK crate boundaries and how the client works |

## Debug APK smoke test

Use Python 3.11+ and adb with a dedicated test device without an account. Extract the MaxGram Android CI artifact. The script checks the arm64 library and the checksum when the .sha256 file is present, installs over a compatible debug build and checks the login screen twice without requesting a code. A mismatched signature fails installation. No app data is cleared.

```sh
python scripts/smoke_apk.py --serial SERIAL path/to/app-debug.apk
```

Before release manually check login, chats, history, network loss, background and reconnect with a test account. Sign out and restart to verify login is required. Keep account data out of CI.
