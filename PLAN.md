# oxDesktop для Android — план

Android-версия oxDesktop. Основа — официальный открытый клиент Telegram для Android
([DrKLO/Telegram](https://github.com/DrKLO/Telegram), GPLv2). Лицензия и авторство
исходного проекта сохранены (`LICENSE`, заголовки файлов, история git форка).

Правила проекта: сборки только в GitHub Actions (локально не собираем и не запускаем),
api_id/api_hash только из секретов репозитория, никаких публикаций/релизов без явного согласия.

## Этап 0 — каркас (сделано)

- Форк `Daniiltoptl/oxAndroid` от DrKLO/Telegram 13.4.6 (7421).
- Ребрендинг: имя «oxDesktop» (`AppName`, `AppNameBeta`), applicationId `org.oxdesktop.android`
  (debug: `org.oxdesktop.android.beta`), тип Android-аккаунта `org.oxdesktop.android`
  (чтобы не конфликтовать с официальным Telegram на одном устройстве).
- Иконка: оранжевый градиент и глиф oxDesktop из `oxDesktop/Telegram/Resources/art`
  (`icon512@2x.png` → legacy-иконки, `app_icon_glyph.png` → adaptive foreground/monochrome).
- `BuildVars.APP_ID/APP_HASH` ← `BuildConfig.OX_APP_ID/OX_APP_HASH` ← env/Gradle-свойства
  `OX_APP_ID`/`OX_APP_HASH` (секреты Actions). Без секретов — заглушки `0`/`""`: сборка идёт,
  вход в аккаунт не работает. Формат проверяется в Gradle (цифры / 32 hex).
- Отключено то, что работает только у официальных app id: passkeys, FPNV, Google Play Billing,
  SafetyNet, проверка обновлений Telegram.
- `google-services.json` — заглушка Firebase (без ключей Telegram).
- CI: `.github/workflows/build-debug.yml` — `:TMessagesProj_App:assembleAfatDebug`,
  по умолчанию только `arm64-v8a` (`OX_ABIS`), APK выкладывается артефактом.

### Что нужно от владельца репозитория
1. Получить api_id/api_hash на https://my.telegram.org и добавить секреты
   `OX_APP_ID`, `OX_APP_HASH` (Settings → Secrets and variables → Actions). В чат ключи не присылать.
2. Позже: свой проект Firebase (push через FCM) и свой ключ для подписи release.

## Этап 1 — техдолг ребрендинга
- Свой пакет кода `org.oxdesktop.*` для новых классов (код Telegram остаётся в `org.telegram.*`).
- Свой ключ подписи release (секрет с keystore, base64) и release-workflow (только по согласию).
- Пуш-уведомления: свой Firebase-проект (google-services.json из секрета) или UnifiedPush.
- Google Maps API key в `config/*/AndroidManifest*.xml` — заменить на свой или отключить карты.
- Альтернативные иконки (`LauncherIconController`, `icon_N_*`) — заменить на варианты oxDesktop
  (на десктопе есть `app_icon_glyph_cyber_ox.png`, `app_icon_glyph_ox_monogram.png`).
- Ссылки «Telegram FAQ / Privacy / Play Store» в меню — на страницы oxDesktop.
- Кэш ccache/Gradle в CI, чтобы сборка шла быстрее; ночная сборка всех ABI.

## Этап 2 — раздел настроек oxDesktop


Пункт «oxDesktop» в настройках (`SettingsActivity` → новый `OxSettingsActivity`), разделы как на
десктопе (`Telegram/SourceFiles/extera`, `extera_menu.*`, `extera_config.*`):
- Внешний вид (MD3-тема, иконки, шрифт), Чаты (ghost-режим, last seen, regdate, фильтр поиска),
  Плагины, Бейджи, Прокси (ws-proxy), О приложении / changelog.
- Хранение: `SharedPreferences("oxconfig")` с теми же ключами, что в `extera_config`, чтобы
  экспорт/импорт настроек был совместим с десктопом.

**Начато (PR #1):** пункт «oxDesktop» вверху настроек → `org.oxdesktop.ui.OxSettingsActivity`
(`UniversalFragment`), настройки в `org.oxdesktop.OxConfig`. Пока есть разделы «Бейджи» и «О приложении»;
остальные добавляются по мере появления функций. Строки EN/RU в `values/` и `values-ru/strings.xml`.

## Этап 3 — бейджи oxDesktop
**Начато (PR #1):** `org.oxdesktop.OxBadges` — порт `extera_badges.cpp` (реестр, профили exteraGram,
кэш `files/ox_profiles.json`, обновление раз в час, событие `NotificationCenter.oxBadgesUpdated`).
Бейдж показывается в профиле слева от имени (слот значка верификации бота). Дальше: бейдж в списке
чатов, в заголовке чата и у имени отправителя; подпись бейджа (`text`) и номер по нажатию.

Логика десктопа: `extera_badges.cpp/.h`.
- Источники: `https://raw.githubusercontent.com/nanodevmc/oxDesktop/main/badges.json`,
  `trusted_hashes.json` оттуда же и профили `https://api.exteragram.app/api/v1/profiles`.
- Формат: `users`/`channels` (id), `types` (тип → id custom emoji), объекты `id/type/status/number/
  badge{text, emoji}`, список `trusted` (id, username).
- Виды: Owner, Developer, Official, Extera, Bughelper, Donor, Custom, Trusted.
- Android: `OxBadges` (загрузка + кэш в `filesDir/ox_badges.json`, обновление раз в N часов),
  отрисовка рядом с именем через `Emoji status`/`AnimatedEmojiDrawable` в `ProfileActivity`,
  `ChatActivity` (заголовок), `DialogCell`, `ChatMessageCell` (имя отправителя).

## Этап 4 — Python-плагины, совместимые с exteraGram
exteraGram на Android запускает `.plugin`-файлы (Python) через Chaquopy. Десктоп эмулирует это API в
`Telegram/SourceFiles/extera/python` (`base_plugin.py`, `hook_utils.py`, `client_utils.py`,
`android_utils.py`, `ui/`, `markdown_utils.py`, `metadata_parser.py`, …).
- Подключить Chaquopy (Gradle-плагин `com.chaquo.python`) — на Android API будет «родным»,
  как в exteraGram: `java`-мост, `hook_utils` через Xposed-подобные хуки (LSPlant/Pine) или
  явные точки расширения.
- Переиспользовать с десктопа платформонезависимые модули (`metadata_parser`, `markdown_utils`,
  `plugin_settings`, `capability_scan`, `plugin_guard`) — вынести в общий репозиторий/подмодуль.
- Менеджер плагинов: установка из файла/чата, включение/выключение, настройки плагина,
  проверка доверия по `trusted_hashes.json` (как `extera_plugin_trust.cpp`), экран review перед
  установкой (`extera_plugin_install_review.cpp`), безопасный режим.
- Честная модель безопасности: плагины исполняются в процессе приложения, это не песочница
  (см. `PLUGIN_ISOLATION_STATUS.md` на десктопе).

## Этап 5 — MD3-оформление
- Material 3 палитры (dynamic color на Android 12+, оранжевая oxDesktop-палитра по умолчанию),
  скругления, типографика; через систему тем Telegram (`Theme.java`, `.attheme`), а не форк UI.
- Готовые oxDesktop-темы, совместимые по ключам с десктопными `*.tdesktop-theme` где возможно.

## Этап 6 — остальные функции десктопа
По списку `extera/*`: ghost-режим, last seen/regdate, OCR, переводчик, lyrics, полноэкранный плеер,
cross-send, ws-proxy и т.д. — по одному PR на функцию, с проверкой в CI.

## Процесс
- Ветка на задачу → PR в `Daniiltoptl/oxAndroid` → зелёный CI → APK из артефакта на проверку.
- Обновление базы: периодический merge тегов DrKLO/Telegram (`git fetch upstream`), конфликты
  держать маленькими — изменения oxDesktop по возможности в отдельных классах.
