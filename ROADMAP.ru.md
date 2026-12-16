[English](ROADMAP.md) · [Русский](ROADMAP.ru.md) · [Все планы](https://github.com/MaxRust-Labs/.github/blob/main/ROADMAP.ru.md) · [Milestone 0.2.0](https://github.com/MaxRust-Labs/max-android/milestone/1)

# max-android · 0.2.0

Выпустить тестовую сборку MaxGram и инструкции сборки.

Ссылки в таблице ведут к задачам GitHub. Номера обозначают плановые версии до выпуска тегов.

| Версия | Работа | Критерии готовности |
|---|---|---|
| [0.1.1](https://github.com/MaxRust-Labs/max-android/issues/1) | Подготовить локальный прототип 0.1.0 к публикации | Проверить состав исходников. Исключить ключи, сессии, local.properties и артефакты сборки |
| [0.1.2](https://github.com/MaxRust-Labs/max-android/issues/2) | Перенести max-android-ffi в rust/ и закрепить зависимость max-client | Собрать библиотеку arm64-v8a и Kotlin bindings без соседнего max-rust |
| [0.1.3](https://github.com/MaxRust-Labs/max-android/issues/3) | Закрепить инструменты Gradle, NDK, Cargo и UniFFI | Сборка в чистом CI проходит без диска F и Windows PowerShell |
| [0.1.4](https://github.com/MaxRust-Labs/max-android/issues/4) | Настроить защищённое хранение и выход из аккаунта | После перезапуска сессия восстанавливается, после выхода требуется новый вход |
| [0.1.5](https://github.com/MaxRust-Labs/max-android/issues/5) | Обработать фон, возврат, события и потерю сети | После возврата соединение восстанавливается без повторных подписок |
| [0.1.6](https://github.com/MaxRust-Labs/max-android/issues/6) | Проверить экраны с обновлённым Mobile SDK | На устройстве проверить запуск, список чатов, историю и ошибки сети |
| [0.1.7](https://github.com/MaxRust-Labs/max-android/issues/7) | Автоматизировать сборку тестового APK в CI | Установить полученный arm64-v8a APK и проверить запуск |
| [0.2.0](https://github.com/MaxRust-Labs/max-android/issues/8) | Выпустить тестовую сборку MaxGram и инструкции сборки | Прямое подключение через MaxRust 0.2.x работает без MaxServer. Kotlin и Rust собраны из согласованных версий |

Связанные задачи · [max-rust#1](https://github.com/MaxRust-Labs/max-rust/issues/1)

## Если MAX изменился

Планируем ежедневно проверять публичные версии Mobile и Web и запускать офлайн-тесты через [MAX Watch](https://github.com/MaxRust-Labs/.github/issues/3). Сервер может измениться без обновления клиента. Перед релизом и после сообщений о сбоях проверяем работу с аккаунтом вручную. Данные аккаунта в CI не передаём.

Каждый подтверждённый сбой закрепляем регрессионным тестом. Срочное исправление получает ближайший свободный номер патча затронутого проекта. Сдвигаем плановые номера в обеих версиях документа и в задачах, переносим исправление в main. Теги не переиспользуем.
