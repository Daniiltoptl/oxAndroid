# Changelog — oxDesktop for Android

## Не выпущено (PR #1)

### Плагины
- Python-плагины, совместимые с exteraGram (`.plugin`, `.elyx`), на Chaquopy 17.2 / Python 3.12
  (arm64-v8a). Хуки отправки сообщений (`on_send_message_hook`) и запросов
  (`add_hook`, `pre_request_hook`/`post_request_hook`), `client_utils`, `hook_utils`, настройки
  плагина, `BulletinHelper`.
- Менеджер плагинов: «Настройки → oxDesktop → Плагины». Установка из файла или нажатием на файл
  плагина в чате, экран проверки перед установкой (метаданные, SHA-256, проверка по списку
  доверенных oxDesktop, что умеет код), включение/выключение, настройки, экспорт, удаление,
  журнал.
- Безопасный режим: код плагинов не выполняется. Включается сам, если приложение упало во время
  загрузки плагинов.
- Пример: `Tools/plugins/ox_suffix_example.plugin`.
- Минимальная версия Android — 7.0 (API 24): этого требует Chaquopy.
- Пока нет: перехвата Java-методов (`hook_method`), пунктов меню плагинов, `on_update_hook`.
