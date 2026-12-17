[English](ROADMAP.md) · [Русский](ROADMAP.ru.md) · [Все планы](https://github.com/MaxRust-Labs/.github/blob/main/ROADMAP.ru.md) · [Milestone 0.2.0](https://github.com/MaxRust-Labs/max-android/milestone/1)

# MaxGram · Путь к 1.0.0

Цель — быстрый клиент MAX на Kotlin и Compose с навигацией Telegram и настройками [Nekogram](https://github.com/Nekogram/Nekogram/). Сначала обеспечить доставку и сохранность переписки, затем развивать интерфейс. Связь с MAX идёт через MaxRust без MaxServer.

## Ближайший выпуск · [0.2.0](docs/roadmap/0.2.0.ru.md)

Android 0.2.0 (`versionCode = 3`) · MaxRust `v0.2.0`. Этап 0.2.0 (#1–#8) завершён: проверены сборка в Linux CI, `scripts/smoke_apk.py` и работа на физическом устройстве `arm64-v8a` с тестовым аккаунтом (вход без `MaxServer`, список чатов и история, устойчивость на мобильной сети, сохранение сессии при перезапуске и выход). Следующий цикл: [0.3.0](docs/roadmap/0.3.0.ru.md).

[0.1.1](https://github.com/MaxRust-Labs/max-android/issues/1) · [0.1.2](https://github.com/MaxRust-Labs/max-android/issues/2) · [0.1.3](https://github.com/MaxRust-Labs/max-android/issues/3) · [0.1.4](https://github.com/MaxRust-Labs/max-android/issues/4) · [0.1.5](https://github.com/MaxRust-Labs/max-android/issues/5) · [0.1.6](https://github.com/MaxRust-Labs/max-android/issues/6) · [0.1.7](https://github.com/MaxRust-Labs/max-android/issues/7) · [0.2.0](https://github.com/MaxRust-Labs/max-android/issues/8) · [max-rust#1](https://github.com/MaxRust-Labs/max-rust/issues/1)

## Циклы разработки

Каждая ссылка на релиз открывает таблицу подверсий с зависимостями и критериями приёмки. Номера плановые до выпуска тегов.

| Подверсии | Цель | Результат |
|---|---|---|
| 0.1.1–0.1.7 | [0.2.0](docs/roadmap/0.2.0.ru.md) | Тестовый клиент |
| 0.2.1–0.2.6 | [0.3.0](docs/roadmap/0.3.0.ru.md) | Надёжная переписка |
| 0.3.1–0.3.5 | [0.4.0](docs/roadmap/0.4.0.ru.md) | Главный экран и навигация |
| 0.4.1–0.4.6 | [0.5.0](docs/roadmap/0.5.0.ru.md) | Экран переписки |
| 0.5.1–0.5.5 | [0.6.0](docs/roadmap/0.6.0.ru.md) | Фото, видео и файлы |
| 0.6.1–0.6.5 | [0.7.0](docs/roadmap/0.7.0.ru.md) | Голосовые, кружки и стикеры |
| 0.7.1–0.7.5 | [0.8.0](docs/roadmap/0.8.0.ru.md) | Поиск, контакты и профили |
| 0.8.1–0.8.5 | [0.9.0](docs/roadmap/0.9.0.ru.md) | Группы и каналы |
| 0.9.1–0.9.5 | [0.10.0](docs/roadmap/0.10.0.ru.md) | Уведомления и фон |
| 0.10.1–0.10.6 | [0.11.0](docs/roadmap/0.11.0.ru.md) | Персонализация и приватность |
| 0.11.1–0.11.6 | [0.12.0](docs/roadmap/0.12.0.ru.md) | История и звонки |
| 0.12.1–0.12.5 | [0.13.0](docs/roadmap/0.13.0.ru.md) | Стабильная бета |
| 0.13.1–0.13.5 | [1.0.0](docs/roadmap/1.0.0.ru.md) | Первый стабильный выпуск |

## Совместимость и выпуск

[MAX Watch](https://github.com/MaxRust-Labs/.github/issues/3) — запланированные ежедневные проверки Mobile и Web. Сервер может измениться без обновления APK. Срочный фикс получает ближайший свободный патч. Сдвигаем планы и задачи, переносим исправления в main. Теги не переиспользуем.

[Процесс выпуска, миграции, качество и планы 1.x](docs/roadmap/guide.ru.md) · [Технический аудит, архитектура и зависимости SDK](docs/roadmap/architecture.ru.md)
