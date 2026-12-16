[MaxRust Labs](https://github.com/MaxRust-Labs) · [English](README.md) · **Русский**

# MaxGram

[План 0.2.0](https://github.com/MaxRust-Labs/max-android/blob/main/ROADMAP.ru.md) · [Milestone](https://github.com/MaxRust-Labs/max-android/milestone/1) · [Все планы](https://github.com/MaxRust-Labs/.github/blob/main/ROADMAP.ru.md)

**В разработке · прототип 0.1.0**

Клиент для Android на Kotlin, Jetpack Compose и Rust с мостом UniFFI. Подключается к MAX напрямую, без MaxServer.

## Сборка MaxGram

Потребуются JDK 17+, Android SDK 36, NDK 30.0.16248370 и стабильная версия Rust. Задайте ANDROID_HOME для каталога SDK. На Windows используйте gradlew.bat.

~~~sh
rustup target add aarch64-linux-android
cargo install cargo-ndk --locked
./gradlew :app:testDebugUnitTest :app:assembleDebug
~~~

Gradle собирает мост arm64-v8a из [rust/max-android-ffi](rust/max-android-ffi), генерирует Kotlin-код в app/build и упаковывает нативную библиотеку. Тестовый APK находится в app/build/outputs/apk/debug/.

Если линкер NDK в Windows не открывает файлы Rust из пути с кириллицей, укажите путь без кириллицы к тому же каталогу из `rustc --print sysroot` через параметр Gradle `-PrustSysroot=<путь>`.

[MaxRust](https://github.com/MaxRust-Labs/max-rust)
