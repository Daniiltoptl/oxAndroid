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

## Этап 6 — все функции десктопа (паритет)
Цель: в Android-версии должны быть все функции oxDesktop. Источник: `settings/sections/settings_extera.cpp`
(разделы и переключатели), `extera/extera_config.cpp` (ключи и умолчания), `extera/*`, `changelog.txt`.
Ключи настроек на Android те же, что на десктопе (`OxConfig`, файл `oxconfig`), умолчания тоже.

Статусы: ✅ есть · 🟡 частично · ⬜ сделать · ➖ неприменимо (причина).
«Есть в базе» = уже умеет Telegram для Android, нужен только переключатель/проверка.

### Основное (General)
| Десктоп (ключ) | Android | Примечание |
|---|---|---|
| oxWsProxy (`ws_proxy`, `ws_proxy_auto`, `ws_proxy_auto_timeout_ms`) | ⬜ | WebSocket-прокси к DC. На Android: локальный MTProto-прокси в процессе (порт десктопного Rust `ox_ws_proxy` через JNI или Java-реализация) + авто-включение при недоступности DC |
| Перевод: кнопка, перевод чатов, сервис, язык (`translate_*`) | 🟡 | Перевод сообщений и чатов есть в базе (Premium/серверный); добавить выбор сервиса (Google/Yandex/…) и «следовать языку приложения» |
| OCR (`ocr_enabled`, `ocr_show_button`) | ✅ | PR #1: «Распознать текст» в меню просмотра фото (Play Services Vision на устройстве, без загрузки), окно с текстом и копированием; учитывает запрет пересылки; перевод распознанного — через перевод Telegram |
| Без округления чисел (`disable_number_rounding`) | ✅ | `LocaleController.formatShortNumber` |
| Время с секундами (`time_with_seconds`) | ✅ | форматтеры `LocaleController` |
| Фильтр Zalgo (`filter_zalgo`) | ✅ | PR #1: та же регулярка, что на десктопе; имена (`putUser`/`putChat`) и текст сообщений со сдвигом entities |
| Ускорение загрузки/выгрузки (`download_boost`, `upload_boost`) | ✅ | PR #1: загрузка — части по 512 КБ и 8/16 параллельных запросов; выгрузка — части по 512 КБ, вдвое больше запросов, 8 соединений |
| Относительный «был в сети», скрыть телефон, ID и DC (`relative_last_seen`, `hide_phone`, `show_id_dc`) | ✅ | PR #1: «был(а) N минут/часов/дней назад» до 30 дней; ID и DC в профиле; свой номер маскируется (на десктопе — спойлер) |
| Архив (`hide_archive`) | ✅ | PR #1: строка архива скрыта, архив открывается из меню ⋮ списка чатов (на десктопе — из главного меню) |
| Режим стримера (`streamer_*`, 25 ключей) | 🟡 | PR #1: включение, запрет записи экрана (FLAG_SECURE), скрытие аватаров/имён/сообщений в списке чатов по типам, а также имени и аватара в шапке открытого чата; свой номер: «Неизвестный номер» (по умолчанию) / маска / показ, свой username — маска или показ, своё имя и аватар в шапке настроек (скрыты по умолчанию), свой ID в профиле — середина / полностью / показ (личные, боты, группы, каналы; умолчания как на десктопе); исключения «всегда показывать/скрывать» из меню чата (при включённом режиме); дальше — маскирование номера/username/ID |

### Оформление (Appearance)
| Десктоп | Android | Примечание |
|---|---|---|
| Скругление аватаров (`avatar_corners`, `single_corner_radius`) | 🟡 | PR #1: 0–28 шагом 4 (28 = круг, как на десктопе) для списка чатов, аватаров в чате и поиска; профиль и остальные списки — дальше |
| Скрыть статус/истории, мини-аватары отправителя (`hide_status`, `hide_stories`, `sender_mini_avatars`) | 🟡 | PR #1: скрыть истории над списком чатов; скрыть свой эмодзи-статус и звезду Premium в списке аккаунтов настроек (`hide_status`); мини-аватары — дальше |
| Папки: стиль заголовков, счётчик, «Все чаты» (`folder_*`, `hide_all_chats`) | 🟡 | PR #1: скрыть вкладку «Все чаты» (открывается первая папка), счётчик папок «только чаты с уведомлениями»; стиль заголовков — дальше, `FilterTabsView` |
| MD3 (`material_design`, `md3_switches`, `md3_sliders`, `ox_md3_chats`, `ox_md3_glow`) | ⬜ | этап 5; на Android размытие под шапкой есть в базе (blur) |
| Свои темы чатов (`custom_chat_themes`) | ✅ | есть в базе |
| Свой шрифт (`custom_font_*`), AMOLED (`amoled_pure_black`) | 🟡 | PR #1: AMOLED — чёрные фон окон, шапка и меню в тёмных темах; шрифт — дальше; шрифт через `AndroidUtilities.getTypeface`; AMOLED — тема |
| Иконка приложения (`app_icon`, `app_icon_square`), пакеты иконок | 🟡 | значок по умолчанию — логотип oxDesktop (с ребрендинга); PR #1: превью «По умолчанию» в выборе иконок тоже oxDesktop; квадратный вариант и пакеты иконок — дальше |
| Monet (`monet_colors`) | 🟡 | PR #1: Android 12+: акцент кнопок, счётчиков, переключателей, синих текстов и заголовков из system_accent1; пузыри и фон — дальше |

### Чаты (Chats)
| Десктоп | Android | Примечание |
|---|---|---|
| Размер и время стикеров (`sticker_size`, `sticker_time`) | 🟡 | PR #1: размер 4–20 (14 — обычный) и скрытое время; режим «время сбоку» — дальше |
| GIF-бот, безлимит недавних стикеров, локальный премиум-эмодзи, скрыть реакции (`gif_bot`, `unlimited_recent_stickers`, `local_premium_emoji`, `hide_reactions_*`) | 🟡 | PR #1: скрыть реакции отдельно в личке, группах и каналах (теги Избранного остаются), до 200 недавних стикеров локально, свой бот поиска GIF (`gif_bot`, пусто = @gif) в панели GIF, галерее и историях; остальное — дальше |
| Двойное нажатие по сообщению (`double_click_incoming/outgoing`) | ✅ | PR #1: отдельно для входящих и исходящих — ответ, реакция, редактировать, копировать, переслать или выкл.; по умолчанию «ответ», как на десктопе |
| Нижняя кнопка канала, широкие посты (`bottom_button`, `wide_posts*`, `feed_wide_posts`) | 🟡 | PR #1: нижняя кнопка канала — «Уведомления» или «Обсуждение» (открывает привязанный чат); режим «скрыта» и широкие посты — дальше |
| Отключить Telegram AI, приветственный стикер (`disable_telegram_ai`, `telegram_ai_*`, `disable_greeting_sticker`) | ✅ | PR #1: 👋 вместо приветственного стикера; отключение ИИ-редактора (кнопка в поле ввода) и ИИ-сводок |
| Запятая после упоминания, очередь ответов, цитата при ответе (`comma_after_mention`, `queue_reply`, `quote_reply`, `quote_deleted_*`) | 🟡 | PR #1: запятая после упоминания в начале сообщения, ответ с цитатой текста (выкл. по умолчанию); очередь ответов и цитаты удалённых — дальше |
| Тост копирования, счётчик символов, сервисные сообщения, участники, цвет имени, формулы, markdown, «отправить как» (`hide_copy_toast`, `chars_counter`, `select_service`, `full_members`, `name_accent`, `inline_math`, `disable_markdown`, `hide_send_as`) | 🟡 | PR #1: скрыть тост копирования, отключить markdown; скрыть кнопку «Отправить от имени» (выбор — в меню ⋮ чата), счётчик оставшихся символов (из 4096) при наборе, акцентный цвет имён; `inline_math`: в базе есть LaTeX (jlatexmath) |
| Хвост сообщения, значок «изм.», индикатор онлайн, счётчик пересылок, кнопка «поделиться» (`remove_message_tail`, `edited_icon`, `online_indicator`, `forward_count`, `hide_share_button`) | ✅ | PR #1: скрыть боковую кнопку «Поделиться», ✎ вместо «изменено», счётчик пересылок у постов, зелёная точка «в сети» на аватаре отправителя, пузыри без хвостика (скруглённый угол); — `ChatMessageCell`/`Theme` |
| Статичные реакции, теневые черновики, быстрый переключатель, режим пересылки, результаты опросов до голоса (`static_reactions_*`, `shadow_drafts_enabled`, `hud_quick_switcher`, `default_forward_mode`, `poll_results_before_voting`) | 🟡 | PR #1: режим пересылки по умолчанию — с автором, без автора или без автора и подписи (окно пересылки и пересылка в несколько чатов); фиксированное меню реакций (`static_reactions_*`, выкл.; свой список); остальное — дальше |
| Меню сообщения (`menu_*`, `show_report_button`, `menu_quick_items`) | 🟡 | PR #1: «Пожаловаться» скрыто по умолчанию (`show_report_button`); «Повторить» (отправить копию в тот же чат, выключено по умолчанию) и «Подробности» (ID, даты, файл, DC); «Копировать фото» (в буфер обмена как изображение); «Сохранить» уже есть в Telegram; «Копировать чистую ссылку» (без utm_*, fbclid, gclid, si, ref и т.п., как на десктопе); дальше: «очистить ссылку», быстрый ряд |
| Всегда HD, дедупликация медиа (`always_send_hd`, `media_deduplication`) | 🟡 | PR #1: фото по умолчанию в HD (переключатель SD у фото остаётся); дедупликация — дальше |
| Плеер: шаг перемотки, оригинальное качество, пауза при сворачивании, gapless, луп, сохранение тона (`video_seek_step`, `prefer_original_quality`, `pause_on_minimize_*`, `gapless_playback`, `audio_looper_enabled`, `pitch_preserved_speed`) | 🟡 | PR #1: шаг перемотки двойным нажатием 5/10/15/30 с (по умолчанию 5, как на десктопе), пауза видео/голосовых/кружков при уходе приложения в фон, «качественное ускорение» (сохранение тона, вкл.; выкл. — тон растёт со скоростью); остальное — дальше, ExoPlayer/media3 в базе |
| Поверх окон для мини-плеера/окна (`mini_player_always_on_top`, `window_always_on_top`, `mini_player_compact`) | ➖ | понятия «окна поверх» на телефоне нет; PiP уже есть в базе |
| Опросы в личке (`polls_in_pm`) | ✅ | PR #1: кнопка «Опрос» во вложениях личных чатов (не секретных), по умолчанию включено, как на десктопе |

### Приватность: Ghost-режим и антиудаление
| Десктоп | Android | Примечание |
|---|---|---|
| Ghost (`ghost_mode`, `ghost_hide_online`, `ghost_hide_read_*`, `ghost_hide_typing`) | ✅ | PR #1: не шлёт онлайн, прочтение (личные/группы/каналы) и «печатает» — всё, что делает десктоп |
| Локальный «был в сети» (`lastseen_local`), дата регистрации (`extera_regdate`) | ✅ | PR #1: время последнего замеченного онлайна хранится локально и показывается, если сервер скрывает статус; примерная дата регистрации по ID (таблица десктопа) — в подписи строки ID |
| Антиудаление (`anti_delete`, `deleted_mark_text/color`, `deleted_opacity`) | 🟡 | PR #1: удалённые собеседником сообщения не стираются, у времени метка `deleted_mark_text` (текст меняется в настройках), затемнение удалённых 0–80% (по умолчанию 30%); цвет метки — дальше |

### Плагины
| Десктоп | Android | Примечание |
|---|---|---|
| Движок Python-плагинов (`plugins_*`) | ⬜ | этап 4, Chaquopy как в exteraGram; изоляция плагинов ОС (AppContainer/bwrap) ➖ на Android, вместо неё — отдельный процесс (`android:process`) как вариант |
| Установка/доверие/review/безопасный режим/экспорт | ⬜ | порт `extera_plugin_*` |
| Пакеты `.elyx`, иконки `.icons` | ⬜ | |

### Прочее
| Десктоп | Android | Примечание |
|---|---|---|
| Бейджи (`extera_badges`) | 🟡 | PR #1: профиль, а также список чатов, отправитель в сообщениях, шапка чата, участники (в слоте значка верификации; в списках — только уже известные бейджи, без запроса на каждого); окно бейджа — дальше |
| ИИ-чат (`ai_chat_*`) | 🟡 | PR #1: окно ИИ-чата (Gemini, OpenAI, DeepSeek, Groq, OpenRouter, свой адрес; модель, роль, история как на десктопе); ключ вводит пользователь в приложении, хранится на устройстве, в экспорт не попадает; температура 0.0–2.0; потоковый вывод и картинки — дальше |
| Лента каналов (`feed_*`) | 🟡 | PR #1: экран «Лента каналов» (из настроек oxDesktop): последние посты до 40 каналов (по 10, до 300), новые сверху, с архивом или без; нажатие открывает пост, долгое — скрыть канал (feed_hidden, вернуть — в настройках); пункт «Лента каналов» в главных настройках (feed_in_menu, вкл.); категории и счётчик — дальше |
| Тексты песен, полноэкранный плеер, локальный аудиоплеер (`extera_lyrics`, `extera_full_player`, `local_audio_player`) | 🟡 | PR #1: «Текст песни» в меню музыкального плеера (lrclib.net, как на десктопе; копирование); синхронная прокрутка, полноэкранный плеер и карточка-цитата — дальше |
| «Снимок» сообщений (`extera_shot`) | 🟡 | PR #1: кнопка «Снимок» в режиме выделения: видимые выделенные сообщения на фоне обоев → PNG в галерею; без запрета пересылки |
| Кружки, PDF, cross-send, IP-инфо, навигация, меню (`extera_round_video`, `extera_pdf_viewer`, `extera_cross_send`, `extera_ip_info`, `extera_navigation`, `extera_menu`) | ⬜ / 🟡 | PDF и кружки частично есть в базе |
| Аккаунт бота (`extera_bot_account`) | ⏸ | отложено: Android-клиент держится на `messages.getDialogs` и других методах, запрещённых ботам (BOT_METHOD_INVALID), — нужен отдельный упрощённый интерфейс |
| Обновления (`auto_update`, `extera_update`) | 🟡 | PR #1: проверка последнего релиза Daniiltoptl/oxAndroid (раз в сутки при запуске и кнопкой в настройках), окно с описанием и ссылкой на релиз; тег релиза должен быть больше versionName (например `13.4.6-ox2`); скачивание APK внутри приложения — дальше |
| Сбои (`extera_crash_handler`) | ✅ | PR #1: отчёт в `files/ox_last_crash.txt`, при следующем запуске окно с отчётом, «Копировать» и «Открыть @radoqi» |
| Changelog / «Что нового», приветствие, мастер (`extera_changelog`, `extera_welcome`, `welcome_shown`, `wizard_shown`, `changelog_seen`) | 🟡 | PR #1: приветствие один раз после входа (тексты десктопа, ссылки на канал и GitHub); «Что нового» — через проверку обновлений (описание релиза); мастер — дальше |
| Локализация oxDesktop (`oxdesktop_{en,ru,uk,be,es}.strings`) | 🟡 | EN/RU в `strings.xml`; PR #1: es — 75 строк из `oxdesktop_es.strings` (сопоставлены по английскому тексту); uk/be на десктопе пока почти не переведены (99 строк), их подхватит тот же скрипт |
| Звук уведомлений (`notify_sound`), задержка уведомлений (`disable_notification_delay`) | 🟡 | PR #1: без задержки уведомлений; свой звук — дальше (на Android есть выбор звука в настройках уведомлений) |
| Экспорт/импорт/сброс настроек | ✅ | PR #1: JSON с ключами десктопа (экспорт в буфер обмена, импорт из него, неизвестные ключи пропускаются), сброс с подтверждением |
| Поддержка/донаты (`sponsor_subscribed`, ссылки) | 🟡 | PR #1: ссылки на разработчика, канал, changelog и исходники (оба GitHub); без платежей в приложении |
| Smart bug report (`smart_bug_report_helper`) | ✅ | PR #1: при словах «баг/ошибка/краш…» в поле ввода — плашка «Вставить» с версией клиента и Android (вкл.) |
| AppImage/инсталляторы, Schannel, Windows-иконки, «поверх окон» | ➖ | только для ПК |

Порядок работ (по пользе и объёму): Ghost-режим → настройки «Основное» (ID/DC, секунды, округление,
телефон) → антиудаление → меню сообщения и чаты → бейджи везде → обновления и сбои → плагины →
MD3 → oxWsProxy → ИИ-чат, лента, плеер, «Снимок».

## Процесс
- Ветка на задачу → PR в `Daniiltoptl/oxAndroid` → зелёный CI → APK из артефакта на проверку.
- Обновление базы: периодический merge тегов DrKLO/Telegram (`git fetch upstream`), конфликты
  держать маленькими — изменения oxDesktop по возможности в отдельных классах.
