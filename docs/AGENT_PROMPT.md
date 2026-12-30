# Задача: офлайн-лист персонажа D&D 5e (KMP, Android + iOS)

Ты — senior mobile-разработчик. Реализуй с нуля мобильное приложение — электронный лист персонажа для D&D 5e. Работай итерациями (этапы ниже), после каждого этапа проект должен собираться и тесты проходить. Не переходи к следующему этапу, пока текущий не соответствует критериям готовности.

## 1. Контекст и входные материалы

- В репозитории лежит папка `docs/data-model/` — **это спецификация, следуй ей**:
  - `README.md` — схема данных (сущности, Feature/Grant, формулы, Character, алгоритм вычисления листа, патчи).
  - `examples/content/srd-2024/` — эталонные JSON-файлы контента (Paladin, Oath of Devotion, Dwarf, Acolyte, Shield of Faith, spell list).
  - `examples/content/my-books/` — пример приватного пакета (структура, без текста книг).
  - `examples/characters/example-paladin.json` — эталонный персонаж.
  - `tools/check.py` — прототип движка на Python. **Его вывод для `example-paladin.json` — эталон для unit-тестов Kotlin-движка** (HP max 44, prof +3, спасброски WIS +4 / CHA +6, Lay on Hands 25, Channel Divinity 2, ячейки [4, 2], spell DC 14, darkvision 120).
- Если в спецификации что-то противоречит этому промпту — приоритет у промпта. Если в спецификации пробел — прими разумное решение, задокументируй его в `docs/decisions.md` (формат ADR: контекст → решение → последствия).

## 2. Требования продукта

| Требование | Детали |
|---|---|
| Платформы | Android и iOS |
| UI | Android — **Jetpack Compose**; iOS — **SwiftUI** (нативный UI на каждой платформе, общий только не-UI код) |
| Общий код | **Kotlin Multiplatform**: domain, data, движок правил, ViewModel/presentation-логика |
| Хранение | **Room (KMP) + SQLite**. И контент, и персонажи хранятся в БД |
| Офлайн | 100% офлайн. Никаких сетевых запросов в рантайме. Весь контент встроен в приложение |
| Редакция правил | По умолчанию **5e-2024**. Схема поддерживает `5e-2014`, но в MVP контент только 2024 |
| Язык | UI: **английский и русский** (по языку системы, с выбором в настройках; ADR-029). Игровой контент из паков переводится файлами `<pack>/i18n/<язык>.json` (ADR-030). Поле `i18n` из спецификации не реализовывать; поля `i18n` в эталонных JSON игнорировать при парсинге (`ignoreUnknownKeys`) |
| Экран | Пока приложение на переднем плане, **экран не гаснет и не блокируется**, сколько бы оно ни было открыто |
| Архитектура | **Clean Architecture** |

## 3. Архитектура

### Модули (Gradle)

```
/shared
  /core           — общие утилиты, Result/ошибки, DispatcherProvider
  /domain         — модели, интерфейсы репозиториев, use cases, ДВИЖОК ПРАВИЛ (чистый Kotlin, без зависимостей от Room/платформ)
  /data           — Room (entities, DAO, database), мапперы, реализация репозиториев, импорт контента в БД
  /presentation   — общие ViewModel / state holders (StateFlow), UI-state модели
/androidApp       — Jetpack Compose UI, DI-инициализация, keep-screen-on; внутри domain / data / presentation (ADR-036)
/iosApp           — Xcode-проект, SwiftUI UI, подключение shared как framework; внутри Domain / Data / Presentation (ADR-036)
/content-pipeline — JVM-утилита (НЕ в приложении): 5e-database → JSON-пакеты по нашей схеме
/docs             — data-model, decisions.md
```

### Правила зависимостей

- `domain` не зависит ни от чего, кроме `core` и kotlinx (coroutines, serialization).
- `data` → `domain`. `presentation` → `domain`. UI → `presentation`.
- Use cases — по одному на действие: `CreateCharacter`, `LevelUp`, `ApplyChoice`, `ComputeCharacterSheet`, `TakeLongRest`, `TakeShortRest`, `SpendResource`, `ChangeHp`, `PrepareSpells`, `GetAvailableOptions(choice)` и т. д.
- DI — **Metro** (compile-time граф, поддерживает KMP; ADR-035 заменил Koin). `domain` не знает о DI.
- Сериализация — `kotlinx.serialization`.
- Для iOS: обёртки над `StateFlow`, удобные для SwiftUI (например, SKIE или KMP-NativeCoroutines — выбери одно, запиши в ADR).

### Версии

Используй актуальные **стабильные** версии Kotlin, Compose, Room (KMP-поддержка, `BundledSQLiteDriver`), Metro. Зафиксируй их в `gradle/libs.versions.toml`. Не используй alpha/beta, если стабильной версии достаточно.

## 4. Данные

### 4.1 Контент: источник и лицензия

- Источник — **SRD 5.2.1** (Wizards of the Coast, лицензия **CC-BY-4.0**), данные из репозитория `5e-bits/5e-database`, каталог `src/2024/en/`.
- `content-pipeline` (JVM, Kotlin) читает JSON 5e-database и конвертирует в наши пакеты по схеме из `docs/data-model/README.md`. Маппинг `proficiency_choices` / `option_set` → наш универсальный `choice`.
- Что не маппится автоматически — оставлять `description`, без выдуманной механики. Вести отчёт `content-pipeline/report.md`: сколько сущностей сконвертировано, у каких механика неполная.
- Результат: `pack.json` + JSON-файлы → кладутся в ресурсы `shared` (общие для обеих платформ).
- **Юридически обязательно:** текст атрибуции CC-BY из `pack.json` показывается в приложении на экране **About / Legal**.
- **Запрещено** класть в репозиторий контент из закрытых книг. Каталог `content/private/` — в `.gitignore`.

### 4.2 Импорт контента в БД

- При первом запуске и при изменении `version` пакета — импорт встроенных JSON в Room в одной транзакции. Хранить таблицу `content_packs(id, version, enabled, private, license, attribution)`.
- Повторный запуск без изменений версии — импорт не выполняется.
- Пакет можно включить/выключить; выключенный не участвует в выборе и вычислениях.
- **Импорт пользовательского пакета** (приватный/homebrew) из файла (Android: Storage Access Framework; iOS: `fileImporter`) — с валидацией и понятными ошибками. Этап 5.

### 4.3 Схема БД (рекомендация)

Гибрид: часто фильтруемые поля — колонки; вложенная механика — JSON-колонка.

- `entities(id PK, pack_id, type, name, ruleset, json TEXT)` + индексы `(type, ruleset)`, `(pack_id)`.
- Специализированные таблицы для фильтров UI: `spells(id, level, school, concentration, ritual)`, `spell_list_entries(list_id, spell_id)`, `subclasses(id, class_id)`, `features(id, owner_id, level)`.
- `characters(id PK, name, ruleset, updated_at, json TEXT)` — персонаж целиком как JSON по схеме `Character` (+ `schemaVersion` для миграций).
- Патчи (`type: "patch"`) применяются при импорте, в БД лежит уже итоговый результат.
- Room-миграции — с первого релиза схемы; тест миграций.

## 5. Движок правил (domain)

- Чистый Kotlin, **без** платформенных зависимостей и без Room.
- Реализует алгоритм из раздела «Как вычисляется лист» спецификации: сбор активных Feature → применение grants → производные значения → modifiers → overrides.
- Парсер и вычислитель формул (`5 * class_level`, `max(1, cha_mod)`, `col:channel_divinity`, `prof`, `*_mod`) — собственный, безопасный (никакого eval). Ошибка в формуле = понятное исключение с ID сущности.
- Таблицы ячеек: full / half / third / pact + правила мультикласса.
- Незаполненные выборы → список `pendingChoices` (UI показывает бейдж «Needs decision»).
- Неразрешённые ссылки на ID → не падать, вернуть список `unresolved` и показать предупреждение.
- **Тесты (обязательно):** эталон `example-paladin.json` (значения из §1), граничные уровни 1 и 20, мультикласс (ячейки), `replaces`, патч `append`, неполный выбор, неизвестный ID. Покрытие движка ≥ 90%.

## 6. Экраны (MVP)

1. **Characters** — список персонажей, создать / удалить / дублировать.
2. **Character Builder** (пошаговый мастер): Class → Species → Background (с ASI +2/+1 или +1/+1/+1) → Ability Scores (Standard Array / Point Buy / Manual) → Choices (навыки, Weapon Mastery, Fighting Style…) → Equipment → Name & details. Валидация на каждом шаге.
3. **Character Sheet** — вкладки: *Main* (характеристики, спасброски, навыки, КД, инициатива, скорость, HP с быстрыми +/−, temp HP, death saves), *Actions* (атаки, действия из grant `action`, ресурсы с счётчиками), *Spells* (ячейки, подготовленные, always prepared, фильтры), *Features*, *Inventory* (экипировка влияет на КД), *Notes*.
4. **Level Up** — выбор подкласса на нужном уровне, новые выборы, HP (среднее или бросок).
5. **Rests** — Short Rest (кости хитов, ресурсы с `short_rest`), Long Rest (обнуление `*Used`).
6. **Compendium** — поиск и фильтр по заклинаниям, классам, подклассам, видам, чертам, предметам.
7. **Settings / About** — включение пакетов, импорт пакета, **атрибуция CC-BY**, версия контента.

Дизайн: чистый, читаемый за игровым столом, поддержка светлой и тёмной темы, крупные цели нажатия для счётчиков HP/ресурсов.

## 7. Экран не гаснет

- **Android:** `window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)` в `MainActivity` (или `Modifier.keepScreenOn()` / `view.keepScreenOn = true` на корневом Compose-view). Без `WAKE_LOCK`-пермишена и без фоновых wake lock’ов.
- **iOS:** `UIApplication.shared.isIdleTimerDisabled = true` при переходе в активное состояние (`scenePhase == .active`), `false` — при уходе в фон.
- Поведение действует только пока приложение на переднем плане.
- В Settings — переключатель **Keep screen on** (по умолчанию включён), значение хранится локально (DataStore / `NSUserDefaults` через общий интерфейс).

## 8. Этапы и критерии готовности

1. **Каркас.** KMP-проект, модули, DI, Room с `BundledSQLiteDriver`, пустые экраны на Compose и SwiftUI, keep-screen-on на обеих платформах, CI-задачи `./gradlew check` и сборка iOS framework. *Готово, когда:* оба приложения запускаются в эмуляторе/симуляторе, экран не гаснет.
2. **Движок + домен.** Модели, формулы, вычисление листа, все тесты из §5 зелёные на эталонных JSON из `docs/data-model/examples`.
3. **Контент-пайплайн + импорт в БД.** Конвертер 5e-database 2024 → наши пакеты; импорт в Room; `report.md`. *Готово, когда:* в БД 12 классов, 12 подклассов, 9 видов, 4 предыстории, 17 черт, ~339 заклинаний; повторный запуск не переимпортирует.
4. **Character Builder + Sheet + Level Up + Rests** на обеих платформах.
5. **Compendium, Settings, импорт пользовательского пакета, About/атрибуция.**
6. **Полировка:** тёмная тема, доступность (размеры шрифта, VoiceOver/TalkBack на ключевых экранах), производительность (холодный старт после импорта < 2 с на среднем устройстве).

## 9. Качество и процесс

- Перед каждым этапом — короткий план; после — краткий отчёт: что сделано, что нет, известные ограничения.
- Unit-тесты: domain и data (Room in-memory). UI-тесты — минимум smoke на Android (Compose test) и iOS (XCUITest) для создания персонажа.
- Линтеры: ktlint/detekt для Kotlin, SwiftLint для iOS.
- Никаких сетевых зависимостей и аналитики. Никаких внешних запросов в рантайме.
- Коммиты небольшие, осмысленные; на `main` напрямую не пушить, работать в ветках.
- Не выдумывай игровые правила. Если для механики нужен текст правил, которого нет в SRD, — оставь `TODO` и отметь в отчёте.

## 10. Известные открытые вопросы из спецификации (реши и задокументируй в ADR)

- Выбор ASI предыстории 2024 (+2/+1 или +1/+1/+1) сейчас моделируется как `choose: 3` с повтором — введи явный тип выбора или правило валидации «не больше +2 к одной характеристике».
- Ауры (`when: "aura"`) — сейчас применяются только к самому персонажу; для MVP достаточно.
- Формальная JSON Schema для валидации пакетов (нужна для импорта пользовательских пакетов на этапе 5).
