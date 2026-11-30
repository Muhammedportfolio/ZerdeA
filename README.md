# ZerdeAI
Авторы: Группа АЖ-401 Бақыт Мұхаммедәлі Қайрат Нұрғиса Нұрымбай Алишер.

Учебное приложение для преподавателей и студентов: задания, попытки, оценки, материалы и общение в группах. Интерфейс работает на русском и казахском языках.

> Это восстановленный и доработанный проект. Исходный Java-код был частично восстановлен из установочного пакета; оригинальный JAR сохранён в `baseline/` для сравнения.

## Скачать и запустить.

Откройте раздел [Releases](../../releases/latest) и скачайте:

- `ZerdeAI_Project.zip` — полный проект с исходниками, ресурсами, зависимостями и инструкциями;
- `ZerdeAI_Setup.exe` — Windows-установщик.

Распакуйте архив целиком. Для запуска на Windows используйте `START_WINDOWS.bat`. Для сборки и проверок нужны команды `BUILD_PROJECT.cmd` и `TEST_PROJECT.cmd`; сборка исходников требует полного JDK 17.

## Последнее обновление — 23 ноября 2026 · версия 2.4.0 Beta 2

Version 2.4.0 Beta 2 adds consent-gated live speech translation in chats: captions, translated audio with a ready Gemini voice, and per-user target-language settings. Both participants must accept and agree before microphone access or the provider token is requested. Audio is not stored in the database; translated chunks pass through memory only. This update adds a repeating incoming-call ringtone, Java Sound microphone and speaker playback for the Windows app, and a redesigned responsive call screen with participant, live transcript, microphone and volume controls. Gemini HTTP 400 errors now include the provider's short diagnostic message. Personal voice profiles are not enabled in this beta. This is a local preview, not a published release; an actual provider call still needs a manual check on a real PC and phone over HTTPS. Full history: [CHANGELOG_RU.md](CHANGELOG_RU.md).

## Возможности

- Аккаунты преподавателей и студентов, группы и назначения.
- Создание заданий, сохранение попыток, оценивание и история изменений.
- Библиотека материалов, резервные копии и экспорт результатов.
- Чаты студента с преподавателем группы, курсы и ИИ-тьютор.
- Аватары собеседников в чате, поиск диалогов и история ИИ-тьютора по вопросам.
- Светлая и тёмная темы, русский и казахский интерфейс.
- Локальная база H2 без обязательного доступа к интернету.
- Экспериментальное подключение общей базы Supabase PostgreSQL на бесплатном плане; настройка выполняется отдельно на доверенном компьютере-сервере.

## Как проект развивался

Этапы восстановления и разработки описаны в [PORTFOLIO_RU.md](PORTFOLIO_RU.md): от анализа установщика и восстановления исходников до серверной проверки прав, интерфейса, тестов и упаковки Windows-сборки.

## Технологии

Java 17, JavaFX/WebView, встроенный HTTP-сервер, H2, HTML, CSS и JavaScript. Схема запуска, сборки и проверки приведена в [README_RU.md](README_RU.md) и [PROJECT_MAP_RU.md](PROJECT_MAP_RU.md).

## Статус и ограничения

- H2 остаётся локальным режимом по умолчанию. Supabase — бета-режим для общей базы, требующий отдельной настройки и дальнейшей проверки.
- Для обмена данными между несколькими пользователями нужен один компьютер-сервер в сети.
- Автоматические проверки: 111 проверок и 3 сценария запуска пройдены; тесты используют временные базы и имитированные внешние сервисы.
- Setup EXE собран, но полные сценарии установки, обновления и удаления через Windows отдельно не проверялись.

Перенос пользовательской базы H2 в Supabase был выполнен отдельно с резервной копией и сверкой количества записей и связей. Публичный релиз не содержит паролей базы, ключей доступа или резервной копии пользовательских данных. Не публикуйте собственные базы и секреты.

[Изменения от 30 ноября и скриншоты интерфейса](CHANGELOG_RU.md)
