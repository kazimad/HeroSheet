# Architecture decisions

## ADR-001: Toolchain versions (stage 1)
- **Context:** Brief requires latest stable versions pinned in `gradle/libs.versions.toml`.
- **Decision:** Kotlin 2.4.21, AGP 9.5.1 (needs Gradle 9.6.0), Room 2.8.5 + `BundledSQLiteDriver`, Koin 4.2.2 (replaced by Metro, ADR-035), DataStore 1.3.0.
  Compose BOM pinned to 2026.06.01 and lifecycle 2.10.0: newer androidx releases require compileSdk 37.1, which is not installed. Bump together with the SDK.
- **Consequences:** AGP 9 forces the `com.android.kotlin.multiplatform.library` plugin for shared modules.

## ADR-002: iOS targets are `iosArm64` + `iosSimulatorArm64` only
- **Context:** DataStore 1.3.0 publishes no `iosX64` artifacts.
- **Decision:** Drop Intel-simulator target. Apple targets are enabled only when Xcode is detected (`-Pherosheet.ios=true|false` overrides) so `./gradlew check` works on machines without Xcode.

## ADR-003: Swift interop (SKIE vs KMP-NativeCoroutines)
- **Decision:** SKIE (planned). **Not applied yet** — it could not be verified without Xcode. Until then Swift calls plain `StateFlow`-exposing view models; wire SKIE when the iOS build is first run on a Mac.

## ADR-004: iOS project generated with XcodeGen
- **Decision:** `iosApp/project.yml` instead of a hand-written `.pbxproj`; run `xcodegen` on a Mac.

## ADR-005: Settings storage
- **Decision:** Jetpack DataStore Preferences (KMP) behind the domain `AppSettings` interface; paths come from platform `PlatformPaths`.

## ADR-006: Background ASI (+2/+1 or +1/+1/+1) validation (§10 open question)
- **Context:** The 2024 background ASI is modelled as `choose: 3` with repeats. Spec has no explicit type for it.
- **Decision:** Keep the schema; the engine validates any `ability_score` choice: a single score may not be raised by more than +2 per choice. Violations are reported as `PendingChoice(reason = INVALID)`; picks are still applied so the sheet stays usable.
- **Consequences:** No schema change. "+2/+1" and "+1/+1/+1" are both accepted; "+3" is flagged. Option membership (e.g. only Int/Wis/Cha) is validated the same way for explicit `options` lists.

## ADR-007: Spell slot tables and multiclass rounding
- **Context:** Slots are computed, not stored (spec §7). The spec does not give the tables.
- **Decision:** One full-caster table indexed by effective caster level. Single class: full = level, half = ceil(level/2) (2014: none at level 1), third = ceil(level/3) from level 3. Multiclass (2+ slot-casting classes): full = level, half = ceil (2024) / floor (2014), third = floor. This reproduces the Python prototype's half-caster table for all 20 levels (tested). Pact casters read `pact_slots` and `pact_slot_level` from class `columns`.
- **Consequences:** **TODO: verify every table row and rounding rule against SRD 5.2.1 text before release** — they come from the standard 5e tables, not from a source in this repo.

## ADR-008: Auras and conditional modifiers
- **Decision:** Modifiers with `when: "aura"` (or no `when`) apply to the character itself. Any other `when` value is not applied automatically; it is exposed in `CharacterSheet.conditionalModifiers` for the UI.

## ADR-009: Formula semantics
- **Decision:** Hand-written tokenizer + recursive-descent parser (no `eval`). Values are doubles, so `/` is real division; results are floored when an integer is needed (`evaluateInt`). `col:name` reads the class table at the owner's class level (empty cell = 0; unknown column or no class context = error). Errors raise `FormulaException` carrying the entity ID; formulas over 200 chars are rejected.

## ADR-010: Engine result semantics
- **Decision:** IDs that cannot be found, or that resolve to an entity of the wrong type, go to `unresolved` and never throw. Unresolved entities contribute no grants (matches the prototype). Equipped inventory items that are not in content are reported separately (`unresolvedInventory`) so they do not pollute the content `unresolved` list. Choices apply whatever was picked and are also listed in `pendingChoices` when missing/incomplete/invalid.
- **Also:** skills use the standard 18-skill list with fixed abilities (core rules, `CharacterEngine.SKILL_ABILITIES`); AC = armor base + capped DEX (or 10 + DEX) + shield (`category: shield`, bonus = `armor.baseAc` or 2) + `ac` modifiers.

## ADR-011: Domain/core also have a JVM target
- **Context:** iOS targets cannot be built without Xcode, and Kover needs a JVM/Android target.
- **Decision:** `core` and `domain` declare `jvm()` in addition to Android/iOS. Tests run on JVM; the reference-parity test reads `docs/data-model/examples` from disk (JVM only). Coverage gate: Kover line coverage >= 90% for `engine`, `formula` and `usecase` packages, enforced by `check`.

## ADR-012: Stage 2 use case scope
- **Decision:** Implemented the pure ones: `ComputeCharacterSheet`, `GetAvailableOptions`, `ApplyChoice`, `ChangeHp`, `SetTempHp`, `SpendResource`, `TakeShortRest`, `TakeLongRest`. `CreateCharacter`, `LevelUp` and `PrepareSpells` need repositories/UI flows and are deferred to stage 4.
- **Rest rules used:** long rest restores HP, clears resources and slots, regains half of the total Hit Dice (min 1, largest first), lowers exhaustion by 1; short rest spends rolled Hit Dice (roll + CON, min 0) and resets `short_rest` resources. Pact-slot recovery on short rest is not tracked yet (state has no pact usage field).

## ADR-013: Patches are stored and applied when the index is built

**Context.** The brief says patches are applied at import and the database holds the final result. But a private pack
may patch SRD entities; if its patch were baked into the SRD rows, disabling the private pack would not undo it.

**Decision.** Entities are stored as imported. Patches are stored as rows of type `patch` (owned by their pack).
`RoomContentRepository` loads the rows of the *enabled* packs and runs them through `ContentLoader`, which applies the
patches. The importer validates a pack with the same loader before writing anything.

**Consequences.** Enable/disable is exact. The index is built on first use per set of enabled packs and cached in memory
(invalidate on pack changes). Cost: parsing ~1 MB of JSON once per process start; revisit in stage 6 if the < 2 s cold
start budget is at risk.

## ADR-014: Content ships as files in `shared/data/content/<pack>/`, not Compose resources

**Context.** The brief asks for pack JSON in shared resources. Compose Multiplatform resources would add a UI
framework to a data module that has none.

**Decision.** The pipeline writes `shared/data/content/srd-2024/` (committed). Android packages it as assets
(`assets.srcDir`), iOS as a folder reference in the bundle (`iosApp/project.yml`). Common code only sees the
`ContentSource` interface (`AssetContentSource`, `BundleContentSource`, `DirectoryContentSource` for tests).

**Consequences.** One copy of the data for both platforms. The iOS side is untested without Xcode.

## ADR-015: Pack version carries a content hash

**Decision.** The pipeline sets `version = "5.2.1+<8 hex of SHA-256 over the pack files>"`. Any change to converted
content changes the version and triggers re-import; nobody has to remember to bump it. The same version never
re-imports (verified by `ContentImportTest`).

## ADR-016: Converter mapping rules (what is and is not mechanics)

**Decision.** `content-pipeline` maps only what is structured in 5e-database, or stated literally in a trait text:
class proficiencies/saves/skill choices, hit die, primary ability, multiclass proficiencies and AND-requirements,
spellcasting ability, `columns` from `class_specific`, prepared-spell and cantrip tables, spell lists, structured spell
fields, items (weapon/armor stats), species size/speed, darkvision range, `Damage Resistance: X` traits, species spells
and skill choices, the subclass pick, and feat picks named in a feature's text (ASI, Fighting Style, Epic Boon).
Everything else (resources, actions, modifiers, Weapon Mastery/Expertise picks, bonus subclass spells, Magic Initiate's
spell choices, ...) stays in `description`. `content-pipeline/report.md` lists the gaps. Mechanics for those belong in
curated patches/overlays, not in guesses.

Specific choices:
- Items use ids `srd-2024:item/<index>`, equipment categories `srd-2024:category/<index>` (`spell` `shield` and item
  `shield` would otherwise collide). Items carry their category indexes in `tags`.
- Species variants (Lineage, Ancestry, ...) become `variants` plus a synthetic `<species>/lineage` feature with a
  `feature` choice; the engine now activates a picked variant.
- Heavy armor is `dexCap: 0`, which the engine treats as "no Dexterity modifier at all", penalties included.
- Spellcasting `progression` is not in the source; it is detected by matching the 20 slot rows to our tables. All seven
  slot-table casters match, so **ADR-007's single-class tables are now confirmed against SRD data**; the multiclass
  rounding rule is still unverified. Warlock is `pact`, its slots come from `pact_slots` / `pact_slot_level` columns.
- Source-text defects are repaired conservatively: UTF-8 mojibake, indentation after line breaks, and words broken
  across lines ("ex- pended") are re-joined only when the joined word occurs unbroken elsewhere in the SRD; four leftovers
  are fixed by an explicit list.
- Fighter's multiclass requirement is "STR or DEX 13" (an alternative); the model only has AND, so it is omitted (TODO).
- Room schema stayed at version 1 while adding `spells`, `spell_list_entries`, `subclasses` and `content_packs.name`:
  nothing has shipped. Migrations start with the first release. A `jvm()` target was added to `shared:data` so Room can
  be tested in memory on the host.

## ADR-017: iOS screens without SKIE; Kotlin projections for Swift

**Context.** SKIE is still not wired (ADR-003) and there is no Xcode here, so the SwiftUI code cannot be compiled.

**Decision.** `StateWatcher` (presentation, common) turns a `StateFlow` into a callback + `Subscription`; Swift wraps it in
`ViewModelBox` (an `ObservableObject` owned by `@StateObject`). Kotlin maps, sealed types and default arguments are awkward
from Swift, so `SheetRows.kt` offers flat projections (`header()`, `abilityRows()`, `skillRows()`, ...). Android reads the
domain model directly.

**Consequences.** All Swift in `iosApp/HeroSheet` and `HeroSheetUITests` is **unverified**. Expect small compile fixes
(Kotlin/Native name mangling such as `description_`, `Int32` conversions). View models are never `clear()`ed on iOS yet
(done since: ADR-034).

**Update 2026-12-29.** The Swift code builds with Xcode 27.3 and was checked in the simulator (B-019). Extension functions
such as `SheetUiState.header()` are methods in Swift: `s.header(strings:)`, not `SheetRowsKt.header(s, ...)`.

## ADR-018: Picked feats, subclass and species variants are applied by the engine

**Decision.** A `feat`, `subclass` or `feature` choice template now activates what was picked (scanned until nothing new
appears, since a feat may carry choices of its own). `build.feats` and `ClassLevel.subclassId` still work and win when
both name the same feat/subclass. `CharacterSheet.choices` lists every choice with its options, so UIs never rebuild
filters themselves. The SRD "Ability Score Improvement" feat got a grant (choose 2 x +1; ADR-006 caps one score at +2).
The +20 score cap is not enforced yet (TODO: SRD text says "can't increase an ability score above 20").

## ADR-019: Character creation, level up and spells

- `CreateCharacter` refuses a draft with unmet decisions, so a stored character never starts "Needs decision".
  Armor and shield from starting equipment are equipped; weapons are carried only.
- `LevelUp` keeps `hpRolls` aligned by class level (missing entries filled with the average); the first class's level 1
  is the maximum die as before. Multiclassing checks the ability requirements of the new class **and** the current ones.
  HP gained is added to current HP.
- `PrepareSpells` stores cantrips and prepared spells together in `state.preparedSpells`; limits come from the class
  tables (`cantripsKnown`, `spellsPrepared`), always-prepared spells never count. Wizard spellbook, ritual casting and
  Pact slot usage tracking are not modelled (TODO).
- Weapon attacks on the Actions tab use only content data: ability (finesse/ranged), proficiency in the simple/martial
  group, `attack`/`damage` modifiers. Unarmed Strike is `1 + STR`. Specific-weapon proficiencies (e.g. Rapiers) are not
  matched yet.
- Point Buy costs and the Standard Array are the 2024 core values (`AbilityScoreRules`); not yet checked against the SRD
  text.
- All shared modules now compile their JVM/Android targets with JVM 11 (inline functions such as `ContentIndex.find` are
  used from the Android app).

## ADR-020: Custom packs are imported as one JSON "bundle"

**Context.** Android's Storage Access Framework and iOS `fileImporter` hand over one file at a time; a pack on disk is
a `pack.json` plus many files.

**Decision.** The user imports a single JSON **bundle**: the manifest fields plus an inline `entities` array (entities and
patches). Format and rules: `docs/data-model/pack-bundle.md`. Imported packs are always `private`. Rules: id format,
required manifest fields, every entity id prefixed with `<pack id>:` (a pack cannot overwrite another), `dependsOn`
installed, entities decode, no duplicate ids, patch targets exist, built-in ids are reserved, max 5 MB. Nothing is stored
unless the whole bundle passes; errors name the entity or field (at most 20 are shown). Re-importing an id replaces the
pack and keeps its on/off switch.

**Consequences.** Authors need one file. A directory-style pack with `files` is refused with a hint. A CLI that bundles a
directory is a possible follow-up. The decision closes the third open question of the brief:
`docs/data-model/pack-bundle.schema.json` is the formal JSON Schema. It documents the format for authors and external
validators (draft 2020-12, structure and required fields); the app itself validates with the Kotlin serializers plus
the semantic rules above, because a JSON Schema validator is not worth shipping for the same result. The schema is
checked by hand against the example bundle, which `PackManagementTest` imports, so the documented example cannot rot.

## ADR-021: Switching a pack off removes it everywhere

`RoomContentRepository` intersects the requested pack ids with the enabled ones on every call, so a switched-off pack
vanishes from choices, the compendium and sheet calculations, including for characters that list it in `packs`. Those
characters then report the missing content as `unresolved` instead of failing. Switching a pack back on restores
everything; the in-memory index is invalidated on every import, removal or switch. Removing a private pack deletes its
rows (built-in packs can only be switched off).

## ADR-022: Compendium and About

- The compendium reads the same enabled-pack index as the engine, so private packs show up when on and disappear when
  off. Filters: spells by level, school, concentration, ritual and class list; items and feats by category; all
  categories by name search. Detail pages are generated from the content model (`CompendiumDetails`), no stored text.
- About / Legal shows the app disclaimer, the CC-BY-4.0 note and the `attribution` of every installed pack (required by
  the licence), plus pack versions. The app name and UI avoid the game's trademark.

## ADR-023: Theme, accessibility and performance (stage 6)

- **Theme.** `ThemeMode` (System/Light/Dark) lives in `AppSettings`/DataStore. Android uses two fixed palettes instead
  of dynamic colour, so contrast is measured once (`docs/accessibility.md`) and equal on every device.
- **Large text.** Rows that held several buttons are `FlowRow`s (SwiftUI: adaptive grids); the bottom navigation caps
  its own font scale at 1.3 while all body text scales fully. Layouts were checked at font scale 2.0.
- **Screen readers.** Symbol buttons and counters carry spoken labels; selection state is exposed through
  `selectable`/`toggleable`. Not yet verified by a person with TalkBack or VoiceOver.
- **Edge-to-edge.** The wizard's bottom bar now respects navigation-bar and IME insets (it was covered by the system
  buttons).
- **Performance.** Index parsing and engine runs moved to `Dispatchers.Default`; measurements and the regression test
  are in `docs/performance.md`. No Baseline Profile.
- **SwiftLint** has a config (`iosApp/.swiftlint.yml`) and a CI step; detekt was not added (ktlint covers Kotlin).

## ADR-024: Sheet polish: skills, subclass in the class line, centred cards

- **Skills are grouped by ability** (STR, DEX, CON, INT, WIS, CHA; alphabetical inside a group; abilities without skills,
  today CON, have no group). The group heading is the ability, so rows no longer repeat `(DEX)`. One shared function
  (`SheetUiState.skillGroups()`) feeds Android and iOS.
- **The class line carries the subclass**: `Paladin 3 · Oath of Devotion`, per class for multiclass. One function,
  `classLine(character, index)`, reads `ClassLevel.subclassId` or the `<classId>/subclass#subclass` pick (the same two
  sources as the engine) and is used by the Main tab, `SheetHeader` (iOS) and the character list.
- **Card rows are centred with equal widths** (`FlowRow` with centred arrangement and fixed card width; on iOS an
  adaptive `LazyVGrid` capped to full rows) so rows stay even on wide windows and when they wrap at large font sizes.
- Toolbars use an icon-only Back (`Icons.AutoMirrored.Filled.ArrowBack`, spoken label "Back");
  `material-icons-core` was added through the version catalog.

## ADR-025: Spell limits per class; coins; condition descriptions; magic item grants

- **Spell selection limits** live in `SpellSelectionRules` (domain). A spell on several classes' lists can be assigned to
  any of them, so the check is Hall's condition over sets of classes (exact, and cheap for at most a handful of casting
  classes). Cantrips and level 1+ spells are checked separately; always-prepared spells are never counted. `PrepareSpells`
  rejects a violation, and the UI uses the same rule to disable rows ("limit reached") and to print
  `Cantrips 2/3 · Prepared 4/5`, so nothing is silently dropped.
- **Currency**: `adjustCurrency(unit, delta)` replaces `adjustGold`; amounts never go below zero. GP, SP and CP are shown,
  EP and PP are folded behind a toggle. No conversion between coins.
- **Condition descriptions** are content, not UI strings: the pipeline writes the SRD 5.2.1 glossary entries as
  `reference` entities `srd-2024:condition/<slug>` (kind `condition`, text in `description`). The `ref:` ids used in
  grants are virtual (they have no entity), which is why these use the pack namespace like `srd-2024:category/*`.
  Long press shows the text (a custom accessibility action does the same for screen readers); a short tap still toggles.
- **Magic item grants** now apply while the item is **equipped** (the engine adds an unlisted owner per equipped item).
  Attunement slots are not tracked: "equipped" stands for worn and attuned. Only simple grants are authored
  (modifiers such as AC and saves, resistances); everything else stays in the description.

## ADR-026: Start on the last opened character

`AppSettings.lastCharacterId` (DataStore) is written whenever a sheet is opened. `ResolveStartDestination` decides once per process: the remembered character's sheet; if nothing is remembered (the first
launch after an update) or it was deleted (the stale id is cleared), the sheet of the first character; the character list
**only when there are no characters at all** (an earlier draft opened the builder there; the list with "New character"
is what the owner wanted). `StartupViewModel` keeps the result, and the root applies it once (a saved flag), so rotating
or folding never reopens anything. Back from the sheet goes to the list; in the wide layout the character opens in the
second pane. The remembered id is kept after Back, so the next launch returns to the same character.

## ADR-027: Larger private pack (backgrounds, feats, equipment, magic items)

- Everything from dnd.su goes only to `content/private/my-books.json` (git-ignored); the SRD pack stays SRD-only. Only
  mechanics are taken (names, numbers, lists); descriptions are short English summaries written by us.
- `gen_content.py` (after `gen_artificer.py` and `gen_subclasses.py`) adds backgrounds, non-SRD feats, new gear and the
  magic item list. Its entities are tagged `gen-content` and replaced on every run. Backgrounds use the SRD shape (+2/+1 or
  +1/+1/+1 choice, origin feat, two skills, a tool or a tool choice, equipment A/B); equipment lines are matched against
  SRD item ids through a RU->EN name dictionary taken from the site's own list.
- Feats the SRD lacks (Crafter, Healer, Lucky, Musician, Tough, Tavern Brawler, the Eberron Dragonmark feats and the
  other book feats) are `feat` entities (`origin` or `general`) with a summary only; their spell grants are not modelled.
- Magic items: name, kind, rarity and attunement come from the list; the description says to see the book. Only a few
  items carry grants (Ring and Cloak of Protection). Writing real summaries and grants for the other ~540 items is open work.
- **2014 "legacy" subclasses were not added**: the 2014 pages use another markup and each subclass needs per-level
  paraphrasing. The 2024 list on next.dnd.su matches our 69 subclasses one to one.

## ADR-028: Custom items with effects

A custom inventory entry carries `grants` (the same `ModifierGrant` and `AbilityScoreGrant` that content uses), so the
engine needs no new mechanism: while the entry is **equipped**, its grants are applied exactly like those of a magic item
from content (same "equipped = worn and attuned" rule, ADR-025). The UI offers a fixed set of effects with steppers: AC,
initiative, speed, hit point maximum, attack and damage rolls, spell save DC, spell attack, all saving throws (six
modifiers) and each ability score (an `AbilityScoreGrant`), each clamped to -20..+30. Zero values are dropped, and the
inventory row prints the summary ("Armor Class +2, STR +4"). Not covered: bonuses to single skills, resistances,
conditional bonuses, and editing the effects of an item after it was added (remove and add again).

## ADR-029: Russian UI language

Supersedes the "English only" rule of `AGENT_PROMPT.md` for the UI (decided by the owner, 2026-11-26).

- **Scope:** the UI (screens, buttons, dialogs, messages, accessibility labels) and **game terms**: ability and skill
  names, conditions, damage types, spell schools, sizes, creature types, item and feat categories, weapon properties and
  masteries, armor/weapon training, coins, recharge, units (ft -> фт.), casting time and duration. Content from packs
  (spell, class, species, background, feature and item names and descriptions, choice prompts, condition rules text)
  stays English. *Superseded for pack content by ADR-030: content now follows the UI language too.* Stored data does not change: conditions are still stored by their English names, choices by ids.
- **Language:** the system language (on Android 13+ also the per-app language; `generateLocaleConfig`), unless the
  in-app override in Settings picks English or Russian (`AppSettings.language`, null = system). Unsupported system
  languages get English. Android applies the override by giving the composition a context with localized resources
  (no activity restart; the tree keeps its shape, so saved state survives). iOS rebuilds the root view.
- **Shared layer: a Kotlin catalogue, not Compose Multiplatform resources.** `Strings` is an interface with `EnStrings`
  and `RuStrings`; the compiler checks that every language has every string, plurals are functions, and Swift calls it
  directly (`I18nKt.stringsForTag`). CMP resources would need Compose in the shared module and suspend lookups that
  SwiftUI cannot use well. Pure formatting functions take a `Strings` parameter (`castingLabel(strings)`,
  `header(strings)`, `CompendiumDetails.of(..., strings)`); view-model state keeps `UiText` (resolved when shown, so a
  language change also applies to messages already on screen). `CompendiumViewModel.setStrings` rebuilds its rows.
- **Domain stays language-free:** errors a player can meet carry a stable `AppError.code` + `args` (`ErrorCodes`) that
  `Strings.error` translates (English `message` remains for logs and tests); ability-score validation returns
  `AbilityScoreProblem`; stat breakdown lines made by the engine carry a `StatTerm` (+ `arg`), content lines their name.
- **Platform text:** Android `res/values/strings.xml` + `values-ru` (`plurals` for counts). iOS `tr("English text",
  args...)` reads `ru.lproj/Localizable.strings`, keys are the English text with `%1$@` placeholders; the English text is
  the fallback, so there is no `en.lproj`.
- Russian terminology follows the established Russian 5e translation (Сила, Ловкость, Внимательность, Сбитый с ног, КД,
  Сл, к20). Not translated: the app name. Dice are written "к" in Russian everywhere (`Strings.dice`: "2к6"), spell
  components "В, С, М" (`Strings.components`); tool and weapon proficiencies take the name of the matching item
  (`ContentIndex.refItemName`), so they follow the content translation.

## ADR-030: Pack content in the UI language

Extends ADR-029 (decided by the owner, 2026-11-26: "all content changes with the app language").

- **What is translated:** the text fields of pack content — `name`, `description`, `text`, `prompt`, `higherLevels` and
  `condition` (reaction trigger) — at any depth of an entity or patch. Ids, slugs, dice, formulas and numbers never.
  Stored characters keep ids, so a language switch changes what is shown, not what is saved.
- **Format:** a translation is a flat JSON object from the English text to the translation, one per pack and language:
  `<pack>/i18n/<lang>.json` for bundled packs, `"translations": {"ru": {...}}` inside an imported bundle. Text without an
  entry, or whose English text changed, stays English (no stale translations). Keyed by text rather than by entity path,
  so identical texts (class boilerplate, condition names) are translated once and the pipeline output needs no changes.
  Rejected: the per-entity `i18n` field of the data-model spec (would have to be generated into every content file and
  kept in sync by the pipeline).
- **Storage and loading:** the importer stores each translation as an `entities` row of type `i18n` (no schema change)
  and refreshes it even when the pack version is unchanged (the pipeline's version hash does not cover `i18n/`, and it
  keeps that folder when it regenerates a pack). `RoomContentRepository` applies the dictionary of the current
  `ContentLanguage` while building the index, so the engine, builder, sheet, list and compendium all see translated
  entities; the index cache is keyed by packs and language.
- **Language plumbing:** `ContentLanguage` (domain, a `StateFlow<AppLanguage>`) is set by the platform to the language
  it resolved (Android `ProvideAppLanguage`, iOS `SharedFactory.setContentLanguage`). View models that hold content
  reload when it changes (sheet, builder keeping its draft, character list, compendium keeping the open page).
- **SRD Russian:** `shared/data/content/srd-2024/i18n/ru.json` translates every text of the SRD 5.2.1 pack (CC-BY-4.0
  allows translation; attribution is unchanged). Terms match `RuStrings` (conditions, damage types, «долгий отдых»);
  dice in prose use the Russian «к» (`2к6`), structured dice fields stay `2d6`. A test fails when a pack text has no
  translation, so regenerating the SRD flags new or changed text.
- Private packs carry their translations in the bundle. When the index is built, a pack's own dictionary is merged
  with those of the other loaded packs (its own entries win), so a private pack only translates text the SRD
  translation does not already cover. `content/private/add_translations.py` (git-ignored, like the pack) reads the app
  languages from `AppLanguage`, embeds `content/private/i18n/<lang>.json` for each and reports untranslated text.

## ADR-031: Reading an option before picking it

Every picker whose options have text (class, species, background, subclass, feat, feature variant, spell, item) shows
each option as a card with the first two lines of its description and an info button. The button opens the whole page in
a bottom sheet with the pick action under it; tapping the card itself still picks at once. The page is the compendium's
(`CompendiumDetails.forOption`), so both read the same. Options with nothing to read (skills, abilities) stay plain rows.

- Pickers that were alert dialogs (decisions, level up, spells, add item) are full-screen dialogs, because cards with
  text do not fit an alert dialog. A decision stays listed after it is answered until the dialog is closed.
- Rejected: expanding the description inside the list — a class or subclass page is many screens long and would push the
  other options away.
- Dialogs and sheets are separate windows with the system's configuration, so they re-provide the in-app language
  (`captureAppLanguage`).
- iOS pickers are unchanged (B-019).


## ADR-032: Traits and features change the sheet

Reading a trait is not enough: what it does has to show on the sheet. The mechanics are part of the content, and the
engine knows a few more of them.

- A feat granted by a feature (every 2024 background grants one) is activated like a picked feat, with its own choices.
- New grants: `attack` (natural weapons, Martial Arts; a form of Unarmed Strike replaces the plain one) and
  `armor_class` (Unarmored Defense; the best formula applies without body armor).
- Modifiers know the conditions `armored`, `unarmored`, `unarmored_no_shield`, `no_heavy_armor`, and the targets
  `attack:ranged` and `skill:unproficient`. Unknown conditions are still only shown.
- `speed` grants may say `speed` (equal to the walking speed, bonuses included); other modes keep their source for the
  speed breakdown.
- `action` and `resource` grants without a name (and actions without a description) use the feature's own text, so
  adding mechanics to content needs no new text to translate (ADR-030).
- An Expertise choice offers only the skills the character is proficient in. Each further pick of a repeatable feat
  has its own choices. Increases above 20 (Primal Champion) apply after the picks capped at 20.
- Pickers mark proficiencies the character already has from elsewhere, because a second one gives nothing.
- A patch may target a feature or variant id, so curated mechanics can sit beside generated content: SRD mechanics are
  in `shared/data/content/srd-2024/mechanics.json` (hand-written; the pipeline keeps it), see ADR-016.
- Mechanics the model cannot express (triggers, advantage, conditional bonuses during Rage, ...) stay in the
  description.

## ADR-033: Order of the inventory

Equipped items are listed first, then the rest; each group by name until the player presses and holds an item and drags it (no grip is drawn on the cards). The hand-made
place is `InventoryEntry.sortIndex`: the stored list itself is not reordered, so positions (used by edits and by custom
item effects) stay stable. Dragging stays within a group. An item that is equipped or unequipped forgets its place; in a
hand-ordered group, items without a place follow by name. "Sort by name" drops every place.

## ADR-034: iOS screens own and clear their view models; edits outlive the screen

**Context.** Shared view models extend `androidx.lifecycle.ViewModel`. On Android the activity's `ViewModelStore` clears
them. On iOS nobody did: `ViewModelBox` closed its state subscription only, so `viewModelScope` stayed active and every
opened sheet kept listening to `ContentLanguage` (seen in the simulator: two sheets opened and closed, none cleared).

**Decision.**

- `ViewModelOwner` (presentation, common) puts a view model into its own `ViewModelStore`. `ViewModelBox` holds one and
  calls `clear()` in `deinit`. Objects that are not view models (`ContentBootstrap`) are ignored.
- The view model is created **inside** the `StateObject` autoclosure. `SheetView.init` created it before the closure, so
  each extra run of that init would have made another view model.
- Clearing cancels `viewModelScope`, so `SheetViewModel` runs every edit in `NonCancellable`: an edit made just before
  Back is still saved, in order.
- Android notes are saved when the field leaves the screen and on `ON_STOP`, not only 600 ms after the last keystroke.
  The fields belong to one view model (`key(vm)`): in the wide layout the text typed for one character used to stay in the
  field, and be saved, for the next one.

**Consequences.** New iOS screens get this for free through `ViewModelBox`. An edit that never finishes would keep its view
model alive; edits only touch the local database.

## ADR-035: Metro instead of Koin

**Context.** Koin resolves the object graph at run time, so a forgotten binding shows up as a crash on the screen that
needs it. Metro is a Kotlin compiler plugin: a missing or duplicate binding fails the build, on Android and iOS alike.

**Decision.** Metro 1.6.1, the release that supports Kotlin 2.4.20 and later.

- `DataGraph` (data) is what the data layer offers: repositories, settings, the importer and the content language, each a
  single instance. Every platform has its own graph (`AndroidDataGraph`, `IosDataGraph`) on top of the shared
  `DataBindings`; Room, the DAOs and DataStore are not visible outside. The app graphs take it with `@Includes`.
- `AppGraph` (presentation) lists what the screens need. `AndroidAppGraph` (androidApp) and `IosAppGraph` (presentation,
  iosMain) implement it, so a platform can add its own bindings.
- View models, `ContentBootstrap` and the repositories use `@Inject`. The domain module stays free of frameworks (brief §3),
  so use cases are bound by hand in `UseCaseBindings`.
- `SheetViewModel` needs the character id: screens call `sheetViewModelFactory.create(id)` (assisted injection).
- `optionalBindingBehavior = REQUIRE_OPTIONAL_BINDING`: several constructors default to `ContentLanguage()` for tests.
  Without this option a missing binding would silently give a screen its own language instead of failing the build.
- There is no global container. `HeroSheetApp` owns the Android graph and screens reach it through `LocalAppGraph` and
  `graphViewModel { ... }`; Swift keeps it in `AppDependencies.graph`, which replaces `SharedFactory`.

**Consequences.** A Kotlin update needs a Metro release that supports it: check Metro's compatibility table first. A new use
case needs a line in `UseCaseBindings`. `DataGraphTest` covers what the compiler cannot: which instances are shared.

## ADR-036: Domain, Data and Presentation inside the apps

**Context.** The shared modules follow Clean Architecture, but each app was one flat folder, and screens called the platform
directly: the settings screen read the picked file and asked the package manager for the version.

**Decision.** Each app has the same three layers, as packages on Android and folders on iOS:

| Layer | Android (`com.herosheet.app`) | iOS (`iosApp/HeroSheet`) |
|---|---|---|
| Domain: what the app needs from the platform | `domain`: `PackFileReader`, `AppInfo` | `Domain`: `PackFileReader` |
| Data: how the platform does it | `data`: `UriPackFileReader`, `PackageAppInfo`, `AndroidPlatformPaths` | `Data`: `SecurityScopedPackFileReader`, `StoragePaths` |
| Presentation: screens, theme, UI language | `presentation` (was `ui`), with `MainActivity` | `Presentation` |

- Presentation and data depend on domain, never on each other. `di` / `DI` and the app class (`HeroSheetApp`) connect them
  and are the only place that knows all three.
- The layers stay thin: rules, repositories and view models belong in the shared modules. Only code that needs a platform API
  goes here.

**Consequences.** The Android launcher activity is now `com.herosheet.app.presentation.MainActivity`; a home-screen icon placed
by hand has to be added again after the update. Older ADRs and `docs/prompts` name the old paths.
