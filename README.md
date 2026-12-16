[MaxRust Labs](https://github.com/MaxRust-Labs) · **English** · [Русский](README.ru.md)

# MaxGram

[0.2.0 roadmap](https://github.com/MaxRust-Labs/max-android/blob/main/ROADMAP.md) · [Milestone](https://github.com/MaxRust-Labs/max-android/milestone/1) · [All roadmaps](https://github.com/MaxRust-Labs/.github/blob/main/ROADMAP.md)

**In development · prototype 0.1.0**

An Android client built with Kotlin, Jetpack Compose and Rust via UniFFI. It connects directly to MAX without requiring MaxServer.

## Build MaxGram

Use JDK 17+, Android SDK 36, NDK 30.0.16248370 and stable Rust. Set ANDROID_HOME to the SDK directory. On Windows use gradlew.bat.

~~~sh
rustup target add aarch64-linux-android
cargo install cargo-ndk --locked
./gradlew :app:testDebugUnitTest :app:assembleDebug
~~~

Gradle builds the arm64-v8a bridge from [rust/max-android-ffi](rust/max-android-ffi), generates Kotlin bindings under app/build and packages the native library. The debug APK is written to app/build/outputs/apk/debug/.

If the NDK linker cannot open Rust files under a non-ASCII Windows path, pass `-PrustSysroot=<path>` to Gradle with an ASCII alias for the directory reported by `rustc --print sysroot`.

[MaxRust](https://github.com/MaxRust-Labs/max-rust)
