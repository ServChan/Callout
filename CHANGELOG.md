# Changelog

Записи с 1.0.0 по 1.1.0 дополнены по истории `git log` и заметкам к релизам. / Entries 1.0.0 to 1.1.0 were added from the `git log` history and the release notes.

## Русский

### 1.1.3-rc.1 · кандидат для Fabric 26.3

- Настройки разделены на оповещения, историю и триггеры. На узком экране редактируется один триггер без горизонтальной прокрутки.
- В журнале совпадение выделено среди соседних реплик; длинный контекст можно прокрутить внутри записи.
- «Отмена» возвращает в предыдущее меню без сохранения. Неверное регулярное выражение блокирует сохранение.
- Идентификаторы и файлы настроек не менялись. Старые теги и JAR остаются на месте.

### 1.1.2 (2026-10-19)

- **Кнопки поверх списков**: клик по кнопке нажимает её, а не выделяет строку списка под ней.

### 1.1.1 (2026-10-19)

- **История чата переехала в QualityEssentials**: длинная история чата и её возврат после перезахода теперь в моде QualityEssentials. Если пользуетесь ими, поставьте QualityEssentials 1.1.0 или новее.

### 1.1.0 (2026-09-28)

- **Minecraft 26.3**: мод собирается только под 26.3, версии 26.1.2 и 26.2 больше не поддерживаются. Fabric Loader 0.19.5, ввод переведён с GLFW на SDL3.
- **Один сервер, одна история**: на сервере с несколькими мирами история по умолчанию общая. Настройка `separateHistoryByWorld` только в файле конфигурации (по умолчанию выключена) разделяет её по мирам.
- Клавиша истории по умолчанию заменена на апостроф: конфликтовала с переключением шейдеров Iris (`K`).
- Значки состояния `[ON]`/`[OFF]` (`[ВКЛ]`/`[ВЫКЛ]`), экран настроек переведён на общие токены оформления, запись конфигурации убрана из потока отрисовки.

### 1.0.3 (2026-08-03)

- **Привязка к серверу**: история и контекст упоминаний привязаны к адресу сервера, а не к сиду мира, поэтому не теряются при переходе между мирами одного сервера.
- `Esc` надёжно закрывает экраны настроек и истории.

### 1.0.2 (2026-07-22)

- Один JAR для Minecraft 26.1.2 и 26.2.
- История чата хранится отдельно для сервера, измерения и мира; контекст упоминаний восстанавливается при возврате в посещённый мир.
- Настройки и история пишутся через временный файл с атомарной заменой; ошибка сохранения показывается пользователю.
- Проверка диапазонов громкости, высоты звука, размера истории и контекста; очистка истории требует подтверждения.
- Исправлено сохранение форматированных сообщений и обработка повреждённых настроек.

### 1.0.1 (2026-06-28)

- Упоминание больше не привязывается к следующей строке чата вместо исходного сообщения; имя отправителя не влияет на привязку.
- Безопаснее загрузка старых и частично повреждённых файлов `callout_history.json`.

### 1.0.0 (2026-06-27)

- Первая версия.

## English

### 1.1.3-rc.1 · candidate for Fabric 26.3

- Settings are grouped into Alerts, History, and Triggers. On a narrow screen, edit one rule at a time without horizontal scrolling.
- The history highlights the match among surrounding messages. Scroll inside a long entry to read the rest of the conversation.
- Cancel returns to the previous screen without saving. An invalid regular expression cannot be saved.
- Identifiers and configuration files are unchanged. Existing tags and JARs are untouched.

### 1.1.2 (2026-10-19)

- **Buttons over lists**: a click on a button presses it instead of selecting the list row underneath.

### 1.1.1 (2026-10-19)

- **Chat history moved to QualityEssentials**: the long chat history and its restore after rejoining now live in QualityEssentials. If you use them, install QualityEssentials 1.1.0 or newer.

### 1.1.0 (2026-09-28)

- **Minecraft 26.3**: targets 26.3 only; 26.1.2 and 26.2 are no longer supported. Fabric Loader 0.19.5, input moved from GLFW to SDL3.
- **One server, one history**: a server with several worlds shares one history by default. The config-file-only `separateHistoryByWorld` flag (off by default) splits it by world.
- The default history key is now the apostrophe: it conflicted with the Iris shader toggle (`K`).
- `[ON]`/`[OFF]` status badges, the settings screen moved to shared design tokens, config writes removed from the render thread.

### 1.0.3 (2026-08-03)

- **Server scoping**: history and mention context are scoped by server address, not the world seed, so they survive moving between worlds of one server.
- `Esc` reliably closes the settings and history screens.

### 1.0.2 (2026-07-22)

- One JAR for Minecraft 26.1.2 and 26.2.
- Chat history is scoped by server, dimension and world; mention context is restored when returning to a visited world.
- Settings and history are written through temporary files with atomic replacement; a save failure is shown to the user.
- Validation for volume, pitch, history size and context ranges; clearing the history requires confirmation.
- Fixed persistence of formatted messages and handling of damaged configurations.

### 1.0.1 (2026-06-28)

- A mention no longer attaches to the next chat line instead of the original message; the sender name does not affect the match.
- Safer loading of old and partly damaged `callout_history.json` files.

### 1.0.0 (2026-06-27)

- First version.
