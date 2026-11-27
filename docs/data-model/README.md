# Схема данных: электронный лист персонажа 5e

Версия 0.1 — черновик для обсуждения.

## 1. Принципы

1. **Контент и персонаж — разные вещи.**
   - *Контент* (классы, расы, заклинания…) — неизменяемые справочные данные, приходят пакетами.
   - *Персонаж* хранит только **решения игрока** (что выбрал) и **текущее состояние** (HP, ячейки, инвентарь).
   - Всё производное (КД, бонусы навыков, DC заклинаний, макс. HP) **вычисляется**, а не хранится.
2. **Всё приходит пакетами (content pack).** `srd-2024`, `srd-2014`, `open5e-toh`, `my-books` (приватный), `homebrew`. Пакет можно включить/выключить. Формат у всех одинаковый.
3. **Механика — данными, а не кодом.** Что даёт способность (владение, заклинание, ресурс, выбор) описывается универсальными **grant**-ами. Движок умеет применять ~10 типов grant-ов, и ему не нужно знать, что такое «Oath of Devotion».
4. **Текст всегда есть, механика — по возможности.** Если способность сложно формализовать (например, Sacred Weapon), у неё есть `description` и, возможно, `resource` — остальное игрок читает сам. Не нужно формализовать 100% правил.
5. **Две редакции правил.** У каждой сущности есть `ruleset` (`5e-2014` | `5e-2024`). Персонаж принадлежит одной редакции; смешивание — по явной настройке.
6. **Стабильные ID.** `"<pack>:<slug>"`, например `srd-2024:paladin`, `srd-2024:paladin/lay-on-hands`. Ссылки между сущностями — только по ID.
7. **Локализация опциональна.** Базовый язык — английский (как в источниках), переводы в `i18n`.

## 2. Обзор сущностей

```
ContentPack (pack.json)
 ├─ Class ──────┬─ Feature[] (по уровням)
 │              └─ Spellcasting
 ├─ Subclass ───── Feature[]
 ├─ Species ────── Feature[] (+ варианты/подрасы)
 ├─ Background ─── grants (навыки, черта, ASI)
 ├─ Feat ───────── grants
 ├─ Spell
 ├─ SpellList     (список заклинаний класса)
 ├─ Item          (оружие, доспехи, снаряжение, магические)
 └─ Reference     (навыки, характеристики, состояния, типы урона, языки…)

Character ──ссылается на──► Content (по ID)
 ├─ build: species, background, classes[], abilityScores
 ├─ choices: { choiceId → выбранное }
 └─ state: hp, slots, resources, inventory, conditions, notes
```

## 3. Общие типы

```ts
type Id = string;                 // "srd-2024:paladin"
type Ruleset = "5e-2014" | "5e-2024";
type Ability = "str" | "dex" | "con" | "int" | "wis" | "cha";
type Markdown = string;
type Formula = string;            // см. §6: "cha_mod", "5 * level", "max(1, cha_mod)"
type Recharge = "short_rest" | "long_rest" | "dawn" | "turn" | "none";

interface Entity {
  id: Id;
  type: "class" | "subclass" | "species" | "background" | "feat"
      | "spell" | "spell_list" | "item" | "reference";
  name: string;
  ruleset: Ruleset;
  source: { pack: string; page?: number; book?: string };
  description?: Markdown;
  tags?: string[];
  i18n?: { [lang: string]: { name?: string; description?: Markdown } };
}
```

## 4. Пакет контента

```ts
interface ContentPack {
  id: string;                 // "srd-2024"
  name: string;
  version: string;            // semver
  ruleset: Ruleset | "mixed";
  license: "CC-BY-4.0" | "OGL-1.0a" | "ORC" | "private" | "homebrew";
  attribution?: Markdown;     // обязательный текст атрибуции (CC-BY)
  private: boolean;           // true → никогда не коммитить/не распространять
  dependsOn?: string[];       // ["srd-2024"]
  files: string[];            // относительные пути к JSON с сущностями
}
```

Структура на диске:

```
content/
  srd-2024/
    pack.json
    classes/paladin.json
    subclasses/oath-of-devotion.json
    species/dwarf.json
    spells/shield-of-faith.json
    ...
  my-books/            ← в .gitignore
    pack.json
    subclasses/oath-of-vengeance.json
```

## 5. Feature и Grant — ядро механики

### Feature

Любая «способность»: классовая, расовая, от черты.

```ts
interface Feature {
  id: Id;                     // "srd-2024:paladin/lay-on-hands"
  name: string;
  level?: number;             // для классов/подклассов — уровень получения
  description: Markdown;
  grants?: Grant[];
  replaces?: Id;              // улучшение другой способности (Aura 10 ft → 30 ft)
  hidden?: boolean;           // служебная, не показывать в списке
}
```

### Grant

Что способность **даёт** персонажу. Движок применяет grant-ы в порядке: species → background → classes (по уровням) → feats.

```ts
type Grant =
  | { type: "proficiency"; kind: "skill" | "save" | "armor" | "weapon" | "tool" | "language";
      ids: Id[]; expertise?: boolean }
  | { type: "choice"; id: string; prompt: string; choose: number;
      from: ChoiceSource; grant: GrantTemplate }
  | { type: "ability_score"; bonus: Partial<Record<Ability, number>>; max?: number }
  | { type: "spell"; ids: Id[]; alwaysPrepared?: boolean; ability?: Ability;
      uses?: Uses }           // напр. «1 раз в день без ячейки»
  | { type: "resource"; id: string; name: string; max: Formula; recharge: Recharge;
      die?: string }          // Lay on Hands, Channel Divinity, Rage, Ki…
  | { type: "modifier"; target: ModTarget; value: Formula; when?: string }
  | { type: "sense"; sense: "darkvision" | "blindsight" | "tremorsense" | "truesight";
      range: number }
  | { type: "speed"; mode: "walk" | "fly" | "swim" | "climb" | "burrow"; value: Formula }
  | { type: "resistance"; damageTypes: Id[] }
  | { type: "feat"; id: Id }
  | { type: "action"; name: string; actionType: "action" | "bonus" | "reaction" | "free";
      description: Markdown; uses?: Uses }    // для вкладки «Действия» на листе
  | { type: "attack"; name?: string; die: Formula; count?: number; damageType: string;
      ability?: "str" | "dex" | "finesse"; unarmed?: boolean }   // когти, укус, Martial Arts
  | { type: "armor_class"; value: Formula; shield?: boolean };   // «КД без доспехов», берётся лучшая

// В resource и action поле name (и description у action) можно не указывать: берётся из способности.

interface Uses { max: Formula; recharge: Recharge; resourceId?: string }

// Откуда выбирать
type ChoiceSource =
  | { options: Id[] }                                    // явный список
  | { filter: { type: Entity["type"]; tags?: string[];   // «любое заклинание жреца 1 круга»
                spellList?: Id; level?: number; maxLevel?: number;
                category?: string } };

// Что получаешь за каждый выбранный вариант
type GrantTemplate =
  | { type: "proficiency"; kind: string; expertise?: boolean }
  | { type: "ability_score"; amount: number; max?: number }   // max: default 20 (2024 rule); epic boons use 30
  | { type: "spell"; alwaysPrepared?: boolean }
  | { type: "feat" }
  | { type: "feature" }       // выбрать одну из под-способностей (Fighting Style)
  | { type: "subclass" }
  | { type: "item" };

type ModTarget =
  | "ac" | "hp_max" | "initiative" | "speed" | "spell_attack" | "spell_dc"
  | `save:${Ability}` | `skill:${string}` | "attack" | "attack:ranged" | "damage"
  | "skill:unproficient";   // все навыки без владения (Jack of All Trades)

// Условия `when`, которые движок проверяет сам: "aura", "armored", "unarmored" (без доспеха),
// "unarmored_no_shield", "no_heavy_armor". Модификатор с другим условием только показывается.
```

**Почему так:** у 5e-bits и Open5e выбор описан по-разному (`proficiency_choices`, `option_set`…). Один универсальный `choice` покрывает всё: навыки класса, Fighting Style, выбор подкласса, ASI или черту, заклинания Magic Initiate.

**ID выбора** (`choice.id`) должен быть уникален в рамках сущности. В персонаже ключ — `"<featureId>#<choiceId>"`.

## 6. Формулы

Мини-язык для вычисляемых значений. Переменные:

| Переменная | Значение |
|---|---|
| `level` | общий уровень персонажа |
| `class_level` | уровень в классе, которому принадлежит способность |
| `prof` | бонус мастерства |
| `str`, `dex`… | значение характеристики |
| `str_mod`, `dex_mod`… | модификатор |
| `spell_mod` | модификатор заклинательной характеристики класса |
| `speed` | скорость ходьбы со всеми бонусами (только в grant `speed` для других режимов) |

Функции: `max`, `min`, `floor`, `ceil`. Операторы: `+ - * /`.

Примеры: `"5 * class_level"` (Lay on Hands), `"max(1, cha_mod)"`, `"10 + dex_mod"`.

Нужна таблица по уровням? Используйте `columns` у класса (§7) и ссылайтесь как `col:channel_divinity`.

## 7. Class

```ts
interface Class extends Entity {
  type: "class";
  hitDie: 6 | 8 | 10 | 12;
  primaryAbility: Ability[];
  savingThrows: Ability[];
  subclassLevel: number;                   // 3 в 2024; 1–3 в 2014
  startingGrants: Grant[];                 // владения 1-го уровня (только для первого класса)
  multiclass?: {
    requirements: Partial<Record<Ability, number>>;
    grants: Grant[];                       // что даёт при мультиклассе (урезанные владения)
  };
  startingEquipment?: EquipmentChoice[];
  spellcasting?: Spellcasting;
  columns?: { [key: string]: (number | string | null)[] };  // индекс 0 = 1-й уровень
  features: Feature[];                     // все способности, у каждой свой level
}

interface Spellcasting {
  ability: Ability;
  progression: "full" | "half" | "third" | "pact" | "none";
  preparation: "prepared" | "known" | "spellbook";
  spellList: Id;                           // "srd-2024:spell-list/paladin"
  cantripsKnown?: number[];                // по уровням
  spellsPrepared?: number[] | Formula;     // 2024: таблица; 2014: формула
  ritualCasting?: boolean;
  focus?: string;
}

interface EquipmentChoice {
  choose: 1;
  options: { label: string; items: { id: Id; qty: number }[]; gold?: number }[];
}
```

**Ячейки заклинаний** не хранятся в классе: они вычисляются по `progression` из общей таблицы (с учётом правил мультикласса). Исключение — `pact` (колдун): его ячейки описаны в `columns`.

## 8. Subclass

```ts
interface Subclass extends Entity {
  type: "subclass";
  classId: Id;
  features: Feature[];
  // Oath spells / Domain spells — удобнее через Feature с grant "spell" alwaysPrepared,
  // но для UI полезен и плоский список:
  bonusSpells?: { level: number; spells: Id[] }[];
  spellcasting?: Spellcasting;   // when the class itself has none (Eldritch Knight, Arcane Trickster)
  variants?: Feature[];          // options for `choice` + {type:"feature"} (maneuvers, armor models)
}
```

## 9. Species (раса) и Background

```ts
interface Species extends Entity {
  type: "species";
  creatureType: string;                     // "humanoid"
  size: ("tiny" | "small" | "medium" | "large")[];   // несколько → выбор
  speed: number;
  features: Feature[];
  variants?: Feature[];                     // подрасы 2014 / Lineage 2024 — через choice
}

interface Background extends Entity {
  type: "background";
  grants: Grant[];                          // навыки, инструменты, языки, черта (2024), ASI (2024)
  startingEquipment?: EquipmentChoice[];
}
```

**Разница редакций** решается данными, а не кодом:
- 2014: прибавки характеристик даёт раса (`ability_score` в Species).
- 2024: их даёт предыстория (`choice` с `ability_score` в Background), там же — черта происхождения.

## 10. Feat

```ts
interface Feat extends Entity {
  type: "feat";
  category: "origin" | "general" | "fighting_style" | "epic_boon" | "other";
  prerequisites?: Prerequisite[];
  repeatable?: boolean;
  grants: Grant[];
}

type Prerequisite =
  | { type: "level"; min: number }
  | { type: "ability"; ability: Ability; min: number }
  | { type: "feature"; id: Id }
  | { type: "spellcasting" }
  | { type: "proficiency"; kind: string; id: Id }
  | { type: "text"; text: string };       // не формализуемо — проверяет игрок
```

## 11. Spell и SpellList

```ts
interface Spell extends Entity {
  type: "spell";
  level: number;                           // 0 = заговор
  school: "abjuration" | "conjuration" | "divination" | "enchantment"
        | "evocation" | "illusion" | "necromancy" | "transmutation";
  castingTime: { amount: number; unit: "action" | "bonus" | "reaction" | "minute" | "hour";
                 condition?: string };     // для реакций
  range: { type: "self" | "touch" | "ranged" | "sight" | "unlimited" | "special";
           distance?: number; area?: { shape: string; size: number } };
  components: { v: boolean; s: boolean; m?: { text: string; cost?: number; consumed?: boolean } };
  duration: { type: "instant" | "timed" | "until_dispelled" | "special";
              amount?: number; unit?: "round" | "minute" | "hour" | "day" };
  concentration: boolean;
  ritual: boolean;
  higherLevels?: Markdown;
  // опционально, для автоматизации бросков:
  attack?: "melee" | "ranged";
  save?: Ability;
  damage?: { dice: string; type: Id; scaling?: "slot" | "character_level" }[];
}

interface SpellList extends Entity {
  type: "spell_list";
  spells: Id[];                            // дополнять можно из других пакетов (§13)
}
```

Список классов хранится в **SpellList**, а не в Spell. Так пакет `my-books` может добавить своё заклинание в список паладина, не меняя SRD-файлы.

## 12. Item

```ts
interface Item extends Entity {
  type: "item";
  category: "weapon" | "armor" | "shield" | "gear" | "tool" | "pack" | "magic" | "consumable";
  cost?: { amount: number; unit: "cp" | "sp" | "gp" | "pp" };
  weight?: number;
  weapon?: { kind: "simple" | "martial"; range: "melee" | "ranged";
             damage: { dice: string; type: Id }; versatile?: string;
             properties: string[]; mastery?: string;  // 2024
             normalRange?: number; longRange?: number };
  armor?: { kind: "light" | "medium" | "heavy"; baseAc: number;
            dexCap?: number | null; strengthReq?: number; stealthDisadvantage?: boolean };
  magic?: { rarity: string; attunement?: boolean | string; grants?: Grant[] };
}
```

## 13. Расширение чужого контента

Приватный пакет может дополнять SRD без правки исходных файлов:

```ts
interface Patch {
  type: "patch";
  target: Id;                              // "srd-2024:spell-list/paladin"
                                           // или id способности/варианта: "srd-2024:orc/adrenaline-rush"
  op: "append" | "replace" | "remove";
  path: string;                            // "spells"
  value: unknown;
}
```

## 14. Character

```ts
interface Character {
  id: string;                              // uuid
  schemaVersion: 1;
  name: string;
  ruleset: Ruleset;
  packs: string[];                         // включённые пакеты на момент создания

  build: {
    abilityScores: {
      method: "standard_array" | "point_buy" | "rolled" | "manual";
      base: Record<Ability, number>;       // ДО бонусов расы/предыстории
    };
    speciesId: Id;
    backgroundId: Id;
    classes: {                             // порядок важен: первый = стартовый класс
      classId: Id;
      subclassId?: Id;
      level: number;
      hpRolls?: number[];                  // по уровню; пусто = среднее значение
    }[];
    choices: { [choiceKey: string]: Id[] | string[] };   // "<featureId>#<choiceId>"
    feats: { id: Id; sourceKey: string }[];              // откуда черта (ASI 4 ур., предыстория)
  };

  state: {
    hp: { current: number; temp: number };
    hitDiceUsed: { [die: string]: number };
    deathSaves: { success: number; failure: number };
    spellSlotsUsed: number[];              // индекс 0 = 1 круг
    resourcesUsed: { [resourceId: string]: number };
    preparedSpells: Id[];
    conditions: Id[];
    exhaustion: number;
    inspiration: boolean;
    inventory: { id: Id | null; name?: string; qty: number;
                 equipped?: boolean; attuned?: boolean; notes?: string;
                 sortIndex?: number }[];  // место, заданное игроком внутри надетых или остальных
    currency: { cp: number; sp: number; ep: number; gp: number; pp: number };
  };

  profile: {                               // чисто текстовое
    alignment?: string; age?: string; appearance?: Markdown;
    personality?: Markdown; backstory?: Markdown; notes?: Markdown;
    portrait?: string;                     // локальный путь
  };

  overrides?: { target: ModTarget; value: number; note?: string }[];  // ручные правки
}
```

**Почему хранятся использованные ресурсы, а не оставшиеся:** при смене уровня максимум пересчитывается, а потраченное остаётся корректным. Длинный отдых = обнулить `*Used`.

## 15. Как вычисляется лист

```
1. Загрузить сущности по ID из включённых пакетов (+ применить Patch)
2. Собрать активные Feature:
     species.features
   + background
   + для каждого класса: class.features (level ≤ classLevel)
                       + subclass.features (level ≤ classLevel)
   + feats
3. Применить grants по порядку; для "choice" взять выбор из build.choices
     нет выбора → пометить «требует решения» (UI покажет бейдж)
4. Вычислить: характеристики → модификаторы → prof → спасброски/навыки →
     HP max → КД → скорость → ячейки (мультикласс) → DC/атака заклинаний →
     максимумы ресурсов (формулы)
5. Применить modifiers и overrides
```

## 16. Импорт из внешних источников

| Источник | Что маппим | Сложность |
|---|---|---|
| 5e-bits `/api/2024`, `/api/2014` | classes, subclasses, levels, features, spells, species, backgrounds, feats, equipment | средняя: `proficiency_choices`/`option_set` → `choice` |
| Open5e v2 | то же + сторонние документы | выше: уровни у части способностей не указаны |
| Ручной ввод / конвертация | всё | ручная проверка |

Импортёр — отдельный скрипт (не в приложении): `5e-bits JSON → наши JSON-файлы`. Автоматически маппится то, что маппится; остальное — `description` + ручная доработка.

## 17. Открытые вопросы

- [ ] Платформа и хранилище (Kotlin + Room/SQLite? Flutter? KMP?) — влияет на то, как JSON превращается в таблицы.
- [ ] Хранить контент в БД или читать JSON прямо в память? (Объём SRD ~ 5–10 МБ — в память влезает.)
- [ ] Какая редакция по умолчанию: 2024 или 2014?
- [ ] Нужен ли перевод контента на русский/украинский с первого дня?
- [ ] Формально описать схему в JSON Schema (для валидации пакетов) — следующий шаг.
