<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="./docs/assets/maxgram-banner-dark.svg" />
    <source media="(prefers-color-scheme: light)" srcset="./docs/assets/maxgram-banner-light.svg" />
    <img alt="MaxGram · клиент для Android" src="./docs/assets/maxgram-banner-dark.svg" width="100%" />
  </picture>
</p>

[План до 1.0.0](./ROADMAP.ru.md) · [Milestone](https://github.com/MaxRust-Labs/max-android/milestone/1) · [Все планы](https://github.com/MaxRust-Labs/.github/blob/main/ROADMAP.ru.md)

<p align="center">
  <a href="./README.md">English</a> · <strong>Русский</strong> &nbsp;·&nbsp; <a href="https://github.com/MaxRust-Labs">MaxRust Labs</a> &nbsp;·&nbsp; <a href="https://github.com/MaxRust-Labs/max-rust">MaxRust SDK</a>
</p>

# MaxGram

Независимый клиент MAX для Android на **Kotlin, Jetpack Compose и Rust**. MaxGram подключается напрямую через MaxRust SDK и не требует MaxServer.

> [!IMPORTANT]
> **0.4.0 (отладочная сборка, `versionCode = 16`).** MaxGram не связан с MAX или VK и не одобрен ими. Команды ниже собирают отладочный APK, а не подписанный релиз.

---

## Возможности

- **Нативный интерфейс Android.** Приложение использует Jetpack Compose.
- **Прямое подключение.** Rust SDK общается с MAX без отдельного шлюза.
- **Одна сборка для Kotlin и Rust.** Gradle собирает Rust-библиотеку, генерирует Kotlin-биндинги через UniFFI и упаковывает их в APK.

## Сборка MaxGram

**Что нужно:** JDK 17+, Android SDK 36, NDK `30.0.16248370` и стабильный Rust. Укажи каталог SDK в `ANDROID_HOME`. Текущая сборка рассчитана на **Android 10+ (API 29), arm64-v8a**.

```sh
git clone https://github.com/MaxRust-Labs/max-android.git
cd max-android
rustup target add aarch64-linux-android
cargo install cargo-ndk --locked
./gradlew :app:assembleDebug
```

Отладочный APK появится в `app/build/outputs/apk/debug/app-debug.apk`. На Windows вместо `./gradlew` используй `.\gradlew.bat :app:assembleDebug`.

---

## Архитектура

| Компонент | За что отвечает |
| :--- | :--- |
| [app](./app) | Android-приложение, интерфейс на Compose и JVM-тесты |
| [rust/max-android-ffi](./rust/max-android-ffi) | Мост между Rust SDK и Kotlin через UniFFI |
| [app/build.gradle.kts](./app/build.gradle.kts) | Сборка моста через `cargo-ndk`, генерация биндингов и упаковка нативной библиотеки |
| [MaxRust SDK](https://github.com/MaxRust-Labs/max-rust) | Мобильный протокол и клиентский рантайм; сейчас закреплён на `0.11.0 @ 2a4a90b` |

## Проверка без аккаунта MAX

```sh
./gradlew :app:testDebugUnitTest
```

JVM-тесты не проверяют подключение к MAX и запуск сборки на реальном телефоне.

**Пути в Windows:** если линкер NDK или воркер тестов Gradle не открывает файлы из пути с кириллицей, передай `-PrustSysroot=<путь>` с псевдонимом без кириллицы для `rustc --print sysroot` и `-g <путь_без_кириллицы>` (например, junction на `.gradle`).

## Документация

| Документ | Что внутри |
| :--- | :--- |
| [ROADMAP.ru.md](./ROADMAP.ru.md) | Этапы разработки Android и критерии релиза |
| [Архитектура MaxRust](https://github.com/MaxRust-Labs/max-rust/blob/main/docs/architecture.md) | Границы крейтов SDK и устройство клиента |

## Проверка тестового APK

Для отдельного тестового устройства без аккаунта нужны Python 3.11+ и adb. Распакуйте артефакт MaxGram Android CI. Скрипт проверяет arm64-библиотеку и контрольную сумму при наличии файла .sha256, устанавливает APK поверх совместимой debug-сборки и дважды проверяет экран входа без отправки кода. При несовпадении подписи установка завершится ошибкой. Данные не очищаются.

```sh
python scripts/smoke_apk.py --serial SERIAL path/to/app-debug.apk
```

Перед выпуском вручную проверьте на тестовом аккаунте вход, список чатов, историю, потерю сети, фон и повторное подключение. После выхода перезапустите приложение и убедитесь, что требуется вход. Не передавайте данные аккаунта в CI.
