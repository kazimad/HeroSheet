# Backlog

Improvements after the MVP (stages 1–6). One item = one section. Newest ideas go to the bottom of their priority group.

**Statuses:** `todo` · `in progress` · `done` · `dropped`
**Priority:** P1 (next) · P2 (soon) · P3 (someday)

| ID | Title | Priority | Status |
|---|---|---|---|
| [B-001](#b-001-foldable-devices-adaptive-layout) | Foldable devices: adaptive layout | P1 | in progress (Android done; iOS and tabletop posture left) |
| [B-002](#b-002-remove-duplicate-spec-files-in-repo-root) | Remove duplicate spec files in repo root | P3 | done |
| [B-003](#b-003-choose-size-for-species-with-several-sizes) | Choose size for species with several sizes | P2 | done |
| [B-004](#b-004-spellcasting-granted-by-a-subclass) | Spellcasting granted by a subclass | P2 | done |
| [B-005](#b-005-more-subclasses) | Subclasses: check and extend | P2 | in progress (2024 complete; 2014 legacy open, see B-017) |
| [B-006](#b-006-ui-polish-from-the-2026-11-25-prompt) | Sheet UI polish (skills by ability, subclass in class line, centred cards, HP field, icon Back, coins) | P2 | done |
| [B-007](#b-007-more-backgrounds-and-origin-feats) | More backgrounds and origin feats (private pack) | P2 | done |
| [B-008](#b-008-more-equipment-and-magic-items) | More equipment and magic items (private pack) | P2 | in progress (list and gear done; descriptions and grants open, see B-018) |
| [B-009](#b-009-spell-limits-per-class) | Spell and cantrip limits per class | P1 | done |
| [B-010](#b-010-condition-descriptions) | Condition descriptions on long press | P2 | done |
| [B-011](#b-011-start-on-the-last-character) | Start on the last opened character | P2 | done |
| [B-020](#b-020-custom-items-with-effects) | Custom items that change stats | P2 | done on Android and iOS; editing open |
| [B-017](#b-017-2014-legacy-subclasses) | 2014 legacy subclasses (private pack) | P3 | todo |
| [B-018](#b-018-magic-item-summaries-and-grants) | Magic item summaries and grants | P3 | todo |
| [B-019](#b-019-build-and-verify-ios-changes) | Build and verify the iOS changes of 2026-11-25 | P1 | in progress (built, checked in the simulator; CI and a device left) |
| [B-021](#b-021-lantern-visual-redesign) | Lantern visual redesign (theme, combat strip, HP keypad, spells, list) | P2 | in progress (Android and iOS screens done; font and smaller items open) |
| [B-022](#b-022-stat-breakdowns) | Long press on AC / Init / Speed / Prof shows how the value is built | P2 | done on Android |
| [B-023](#b-023-russian-ui-language) | Russian UI language and pack content (system language or in-app choice) | P2 | done on Android and iOS |
| [B-024](#b-024-option-descriptions-in-pickers) | Read what an option does before picking it | P2 | done on Android |
| [B-026](#b-026-inventory-order) | Equipped items first, by name, and ordering by hand | P2 | done on Android |
| [B-025](#b-025-features-change-the-sheet) | Species, class and feat features change the sheet | P1 | done on Android; limits open |

---

## B-001: Foldable devices: adaptive layout

**Priority:** P1 · **Status:** todo · **Platforms:** Android, iOS

### Goal
Support foldable phones. **Folded** (narrow screen): keep the current vertical layout. **Unfolded** (wide screen): use a more horizontal layout that makes use of the extra width.

### Current state
- Android: a single-column layout everywhere. The root has a bottom `NavigationBar` (`HeroSheetRoot.kt`). The character sheet is a `ScrollableTabRow` with 6 tabs (`SheetScreen.kt`). Sheet and Builder open full screen instead of the tab bar. The app has no window size or fold handling.
- iOS: a `TabView` with a `NavigationStack` in each tab (`ContentView.swift`, `CharactersView.swift`). Only some grids in `SheetView.swift` adapt (`LazyVGrid(.adaptive)`).

### Approach
Decide on the layout from the **window width**, not the device model. That way the same code also works for tablets, split screen and resizable windows.

| Window width | Android | iOS | Layout |
|---|---|---|---|
| Compact (< 600dp) | `WindowWidthSizeClass.COMPACT` | `horizontalSizeClass == .compact` | Current vertical layout, no changes |
| Medium / Expanded (≥ 600dp) | `MEDIUM` / `EXPANDED` | `.regular` | Horizontal layout (see below) |

**Android:**
- Use `currentWindowAdaptiveInfo()` from `androidx.compose.material3.adaptive` to get the size class and posture.
- Replace the root `Scaffold + NavigationBar` with `NavigationSuiteScaffold`. It switches automatically: bottom bar on compact, `NavigationRail` on medium and expanded.
- Characters: `ListDetailPaneScaffold`, with the character list on the left and the opened sheet on the right.
- Compendium: list-detail as well.
- Get the hinge from Jetpack WindowManager (`WindowInfoTracker` → `FoldingFeature`). When `isSeparating == true`, panes split along the hinge and no content goes across it.
- Optional: **tabletop posture** (half-opened, horizontal hinge). Put stats and HP in the top half and actions and dice in the bottom half.

**iOS:**
- Regular width: use `NavigationSplitView` instead of `TabView` + `NavigationStack`, with a sidebar (Characters / Compendium / Settings), a list and a detail.
- Compact width: keep the current `TabView`.
- Read the size class from `@Environment(\.horizontalSizeClass)`. Test on iPhone Duo (the simulator supports closed, half-open and open postures) and on iPad.

**Character sheet, wide layout (both platforms):**
- Left column, always visible: abilities, saving throws, skills, AC, HP, conditions (the current "Main" tab).
- Right column: the remaining tabs (Actions, Spells, Features, Inventory, Notes).
- HP and resources stay visible while you work in the Spells or Actions tab. That is the main win at the table.

**Builder, wide layout:** the list of steps on the left (with ✓ for completed ones), the current step on the right.

### Constraints
- Layout logic lives **only in the UI layer** (`androidApp`, `iosApp`). `domain` and `presentation` do not change. If shared state is needed (for example, the selected character in list-detail), it is a ViewModel field, not a layout check.
- **Folding or unfolding must not lose state:** the open tab, the builder step, text being typed, scroll position. On Android, check activity recreation and `rememberSaveable`. On iOS, check `@SceneStorage` / `@State`.
- Keep-screen-on keeps working through folding and unfolding.
- Large-font support from ADR-023 still works in both layouts.

### Acceptance criteria
- [ ] Android, folded (Pixel Fold emulator / resizable emulator, compact): looks and works as before.
- [ ] Android, unfolded: navigation rail; characters as list + sheet side by side; two-column sheet; nothing sits on the hinge.
- [ ] Folding and unfolding with an open sheet keeps the character, the tab and the entered data.
- [ ] iOS, iPhone Duo `open` and iPad: `NavigationSplitView`, two-column sheet. iPhone Duo `closed` and a regular iPhone: as before.
- [ ] Compose UI tests: a smoke test at compact and expanded widths (`DeviceConfigurationOverride` / `ForcedSize`).
- [ ] An ADR in `docs/decisions.md`: breakpoints, chosen libraries, behaviour on the hinge.

### Open questions
- Is the tabletop posture needed in the first iteration, or should it be a separate item?
- In landscape on a regular phone (compact height, medium width), should the horizontal layout turn on? Suggestion: decide by width only, landscape included.

---

## B-002: Remove duplicate spec files in repo root

**Priority:** P3 · **Status:** todo

`AGENT_PROMPT.md` and `data-model/` in the repo root are tracked in git and duplicate `docs/AGENT_PROMPT.md` and `docs/data-model/`. Checked on 2026-11-25:
- `AGENT_PROMPT.md` differs from the `docs/` copy only by leading spaces on line 1.
- The root `data-model/` is older: it lacks `pack-bundle.md`, `pack-bundle.schema.json` and `examples/pack-bundle-example.json`, which were added in stage 5 to `docs/data-model/` only.

Delete both from the root, keep `docs/` as the single source, and check that nothing (CI, README, CLAUDE.md, tests) points to the root paths.

---

## B-003: Choose size for species with several sizes

**Priority:** P2 · **Status:** todo · **Platforms:** Android, iOS (shared domain + UI)

### Problem
`SpeciesDef.size` can list several sizes (`["small", "medium"]`), but the player cannot pick one. The engine has no size choice, and the character does not store a size. The rules say the size is chosen when the species is picked.

Affected now:
- SRD 2024 **Tiefling** (`["small", "medium"]`).
- Private-pack **Tabaxi** (`content/private/my-books.json`, `["medium", "small"]`). Its size is mentioned only in the description.
- Possibly SRD 2024 **Human**: the SRD text gives Medium or Small, but the pipeline left `size` empty (defaults to `medium`). Check the converter (`content-pipeline`) and `report.md`.

### Approach
- Store the choice in the character: `build.size` (one of `species.size`) or a regular choice key `"<speciesId>#size"`. Decide in an ADR. The choice key needs no new schema field but needs `ref:size/*` references.
- Builder: on the Species step, when `size.size > 1`, show a Small / Medium picker. With one value, take it silently.
- Engine: `CharacterSheet.size` = the chosen value or the only one. While a choice is missing, add it to `pendingChoices` ("Needs decision").
- Sheet: show the size on the Main tab.
- Changing the species resets the size choice if the new species does not allow it.

### Acceptance criteria
- [ ] Tiefling and Tabaxi: the builder asks for the size, and the sheet shows the chosen one.
- [ ] Dwarf (one size): no question, the sheet shows Medium.
- [ ] Existing characters without a stored size: Tiefling gets "Needs decision", single-size species get the size silently. No migration crash.
- [ ] Engine tests for all three cases; Human size checked against SRD 5.2.1 and fixed in the pipeline if needed.

---

## B-004: Spellcasting granted by a subclass

**Priority:** P2 · **Status:** todo · **Platforms:** shared domain + UI

### Problem
Some subclasses turn a non-caster into a caster: Eldritch Knight (Fighter) and Arcane Trickster (Rogue) are third-casters with INT; Warrior of the Mystic Arts (Monk, private pack) has its own slot table. `SubclassDef` has no `spellcasting`, so the engine gives these characters no slots, cantrips or prepared-spell counts. Today the subclass description only says "this app does not count these slots yet".

Related: subclass features that offer a choice between variants (Armorer models, Battle Master maneuvers, Arcane Shot options, Wild Magic surges) can only be described in text, because `feature` choices resolve only against species `variants`.

### Approach
- Add optional `spellcasting` to `SubclassDef` (same shape as the class one, `progression: "third"` or a `columns`-driven table) and merge it in the engine when the subclass is active; multiclass caster level uses it.
- Allow `variants` on classes and subclasses so `choice` + `{"type": "feature"}` can pick maneuvers, armor models, etc.

### Acceptance criteria
- [ ] Eldritch Knight 3: 2 cantrips, 3 prepared spells, 2 level 1 slots; level 7: 2 level 2 slots... (third-caster table).
- [ ] Fighter 3 (Eldritch Knight) / Wizard 3 multiclass computes caster level 4.
- [ ] Battle Master can pick 3 maneuvers from a list in the builder.

---

## B-005: More subclasses

**Status:** in progress. Checked 2026-11-25: `my-books` 1.3.0 gives every class its subclasses (Cleric 7 with the SRD
one, Wizard 9, Artificer 6) and the pickers show them all; the engine and the UI were checked with the real bundle, so
"only one Cleric subclass" meant an old pack version on the device (re-import `my-books.json`). The list on
next.dnd.su (2024) matches our 69 subclasses one to one, so nothing 2024 is missing. 2014 subclasses: B-017.

## B-006: UI polish from the 2026-11-25 prompt

**Status:** done on Android; iOS built and checked in the simulator (B-019). Skills grouped by ability; subclass in the class line (sheet header
and character list); centred, equal-width card rows; compact HP "Amount" field (3 digits); icon-only Back; GP/SP/CP
(+ folded EP/PP) with ± buttons. ADR-024, ADR-025.

## B-007: More backgrounds and origin feats

**Status:** done. 66 backgrounds (PHB 2024, Eberron, Heroes of Faerun, Ravenloft, Arcana Unleashed, others) and 44 feats
in `my-books` 1.4.0. Checked with a temporary JVM test: every new background creates and computes a character with no
`unresolved` references and no open choices. The generic "(chosen above)" tool is not added to the equipment list.

## B-008: More equipment and magic items

**Status:** in progress. 12 new gear items and 544 magic items (name, kind, rarity, attunement). Descriptions of magic
items only point to the book; B-018.

## B-009: Spell limits per class

**Status:** done. `SpellSelectionRules`, `PrepareSpells`, disabled rows in the Manage spells dialog. Tests:
`SpellSelectionRulesTest` (exact maximum, one over, no limit, multiclass, shared spells).

## B-010: Condition descriptions

**Status:** done. `srd-2024:condition/*` references with SRD text; long press (and an accessibility action) shows it.
Not yet shown in the compendium.

## B-011: Start on the last character

**Status:** done on Android (the sheet opens at start; the list only when there are no characters) (checked on the emulator: restart opens the sheet, Back shows the list); on iOS the sheet opens at start (checked in the simulator, B-019).

## B-017: 2014 legacy subclasses

**Priority:** P3 · **Status:** todo. Add the 2014 subclasses that have no 2024 version (Xanathar's, Tasha's and others)
to `my-books` with `source.book` set and "(2014 rules, legacy)" in the description; keep the 2014 feature levels.
The 2014 pages on dnd.su use a different markup (no `data-code="subclass.*"`); about 80 subclasses need per-level
paraphrasing in `subclass_data.py` format, with `variants` for choices and `EXTRAS` for spellcasting.

## B-018: Magic item summaries and grants

**Priority:** P3 · **Status:** todo. Replace "See the book" with a short own-words summary for the ~540 magic items in
`gen_content.py`, and add simple grants (AC and save bonuses, resistances) where the engine supports them.

## B-019: Build and verify the iOS changes

**Priority:** P1 · **Status:** in progress. The Swift code was written without Xcode; first built on 2026-12-29 with
Xcode 27.3.

- [x] Compile fixes: a JVM-only `toSortedMap` in `SheetRows.kt`; Swift calls the sheet projections as methods
  (`s.header(strings:)`), because Kotlin/Native exports extension functions as Objective-C categories.
- [x] `./gradlew check` passes with the iOS targets on: ktlint skips the generated Room code in the per-architecture
  source sets.
- [x] Checked in the simulator (iOS 27.3), in English: builder, all sheet tabs, short rest, level up, custom item, notes,
  settings; in Russian: the main tab, compendium, settings. `CreateCharacterUITests` passes on a clean install.
- [x] Bugs found there and fixed: "Manage spells" did not open; option rows took taps only on the text; a long press on a
  condition toggled it instead of showing its description; "Keep screen on" was not restored after a restart.
- [x] XcodeGen 2.49.1 generates `HeroSheet.xcodeproj` from `project.yml` (git-ignored); it builds for the simulator and,
  unsigned, for a device. SwiftLint 0.65.1 reports no violations; the sheets of `SheetView.swift` moved to
  `SheetDialogs.swift`.
- [ ] Run the CI job (`ci.yml`, never exercised).
- [x] Large Dynamic Type and the dark theme checked in the simulator with the Lantern port (B-021).
- [ ] Run on a real iPhone; check iPad and VoiceOver.
- [x] `CreateCharacterUITests` also passes when a character exists: it goes back from the sheet to the list first.

## B-020: Custom items with effects

**Status:** done on Android (checked on the emulator: a Ring of Might with AC +2 and STR +4 raised STR 16 to 20 and the
dependent modifier, save and skill). On iOS a ring with AC +1 raised AC 18 to 19 in the simulator. ADR-028. Open: edit an existing custom item,
skill bonuses, resistances, conditional bonuses.

## B-021: Lantern visual redesign

**Priority:** P2 · **Status:** in progress · **Platforms:** Android, iOS

Direction, colour roles and screen list: [docs/design/lantern.md](design/lantern.md).

- [x] Android theme: Lantern light/dark palettes, shapes, tabular figures, window background (`ui/Theme.kt`,
  `res/values*/themes.xml`); neutral tonal buttons and muted unselected tabs. Checked on the emulator in both modes.
- [x] Pinned combat strip on the sheet (`ui/CombatStrip.kt`): HP with Hit / Heal, AC, initiative, speed, proficiency,
  active conditions, inspiration. Collapses to one line on other tabs and once Main is scrolled; tap opens it. Wide layout:
  always open above the left pane. Conditions and exhaustion are set in a dialog from the strip; death saves stay on Main
  at 0 HP. Hit / Heal open an interim amount dialog (Damage / Heal / Temp HP; temp HP keeps the higher value).
  Checked on the emulator (damage, conditions, collapse, font scale 2.0).
- [ ] Connected UI smoke tests fail on the API 37 emulator before any UI step (`InputManager.getInstance` missing in
  the Espresso version used); same failure without these changes. Note: the connected run uninstalls the app, which
  wipes characters on the device. Update the test dependencies or run on API ≤ 36.
- [x] HP keypad bottom sheet (`ui/HpKeypad.kt`), opened by Hit / Heal in the combat strip; replaces the interim
  amount dialog. Damage / Heal / Temp HP, large keys (no system keyboard), +1/+5/+10, ½ for resistance, result preview
  (temp HP absorbs first; warnings for dropping to 0 and for instant death). Preview logic is shared
  (`presentation/sheet/HpChange.kt`, `HpChangeTest`). Checked on the emulator, also at font scale 2.0.
- [ ] Concentration: not tracked yet, so the keypad shows no concentration save prompt (mockup has one).
- [x] Main tab (`ui/MainTab.kt`): six ability tiles (modifier, score, saving throw; proficient saves in amber with a
  dot) replace the ability cards and the separate Saving throws section. Skills keep the B-006 grouping by ability, split
  over two balanced columns; one column below 320 dp or at font scale ≥ 1.5. Checked on the emulator at 1.0 and 2.0.
- [x] Spells tab (`ui/SpellsTab.kt`, moved out of `OtherTabs.kt`): save DC / attack / ability tiles per casting class,
  slots as pips in the magic colour (tap a filled pip to spend, a hollow one to restore; 48 dp targets), filter + Manage
  in one row, cards with casting time, range, concentration / ritual / always-prepared tags and the effect
  ("2d8 radiant", "Ranged attack · 1d10 fire"); tap for the full text. Labels are shared
  (`presentation/sheet/SpellLabels.kt`, `SpellLabelsTest`). Checked on the emulator.
- [ ] Spell cards: saving throws are missing in the SRD bundle (`save` is null for most spells), so the effect shows
  damage and attack type only; map saves in the content pipeline.
- [ ] Pact slots: still text only ("tracked on your table"); track them as pips too.
- [x] Characters list (`ui/CharactersScreen.kt`): "Last played" (from `AppSettings.lastCharacterId`) above "All",
  cards with monogram, class line and HP bar; HP max computed with the engine off the main thread
  (`CharactersViewModel`). Bottom bar and rail: icons (Person, Book, Settings) and amber selection. Checked on the
  emulator, folded and unfolded, light and dark.
- [ ] Unfolded: the list pane (35 %) is narrow for the cards, so names and class lines wrap; consider a smaller card or
  a wider pane.
- [ ] Bundled display font for character names.
- [x] iOS: palettes and layout ported (`Theme.swift`, `LanternStyles.swift`): character list, combat strip, HP keypad, Main
  and Spells tabs, icons on the bottom tabs. Swift reads the same shared logic (`HpChange.kt`, `SpellLabels.kt`) and flat
  rows from `SheetRows.kt` (`SheetRowsTest`). Unlike Android, a swipe up closes the strip, and at accessibility text sizes
  it is one line on Main too. Checked in the simulator (iOS 27.3), light and dark, English and Russian, at the default and
  the accessibility-extra-large text size. `CreateCharacterUITests` passes.
- [ ] iOS: check on iOS 16 (only the 27.3 runtime was at hand), on a real iPhone and with VoiceOver (B-019).
- [ ] iOS: the list title shows no character count (Android does); it needs plural forms.

## B-022: Stat breakdowns

**Status:** done on Android (checked on the emulator); iOS open. The engine records how AC, initiative, walking speed
and proficiency bonus are built (`CharacterSheet.breakdown`, `StatPart`; parts add up to the value, a manual override
is its own line; `statBreakdownsAddUpToTheValues`). Long press on a combat-strip stat (TalkBack action "Show how it's
calculated") opens a dialog: a one-line rule, each part with its source (armor, DEX with the armor's cap, shield,
features and items), the total, other speeds, and conditional modifiers that are not applied automatically.

## B-023: Russian UI language

**Priority:** P2 · **Status:** done on Android and iOS. ADR-029.

- [x] Shared layer: `Strings` / `EnStrings` / `RuStrings` (UI text and game terms), `UiText` in view-model state, error
  codes for domain errors, `AbilityScoreProblem`, `StatTerm` for breakdown lines; tests in `StringsTest`.
- [x] Android: all screen text in `res/values` + `values-ru` (250 strings, 3 plurals); language follows the system
  (Android 13+ per-app language via `generateLocaleConfig`) with an override in Settings → Language.
- [x] Checked on the emulator with the system language set to Russian, at font scale 1.0 and 2.0: sheet, combat strip,
  AC breakdown, HP keypad, settings, compendium detail, character list (plurals), builder validation. The in-app switch
  changes the language at once and keeps the current screen.
- [x] iOS: `tr()` + `ru.lproj/Localizable.strings` and the Settings picker; the main tab, compendium and settings were
  checked in Russian in the simulator. A language change returns to the first tab.
- [x] Builder checked in Russian, all seven steps, at font scale 1.0 and 2.0 (Wizard / Human / Sage). Fixed: the
  method buttons (Standard Array / Point Buy / Rolled) broke "Стандартный" mid-word (now sized to their labels and
  wrapping); the ability-increase stepper overlapped "Телосложение" (now moves under the name when it does not fit);
  the engine's own texts "Choose your size" and "Class proficiencies" are translated (`Strings.engineText`).
- [ ] Open: at font scale 2.0 the "Врем. хиты" segment of the HP keypad is cut to "Врем.".
- [x] Pack content in Russian too (ADR-030): per-pack translation `srd-2024/i18n/ru.json` covering every SRD text
  (classes, subclasses, species, backgrounds, feats, items, spells, conditions), applied when the content index is
  built; screens reload on a language switch. `ContentTranslationTest` fails on untranslated SRD text.
- [x] Private pack `my-books` 1.5.0 carries a Russian translation for all its 2,020 own texts (Artificer and subclasses,
  Tabaxi, backgrounds, feats, magic items); shared SRD text uses the SRD translation. Regenerate with
  `python3 -I content/private/add_translations.py content/private/my-books.json .` after the `gen_*.py` scripts, then
  re-import the bundle on the device. Checked on the emulator: import, compendium class list and Artificer page.

## B-024: Option descriptions in pickers

**Priority:** P2 · **Status:** done on Android. ADR-031.

- [x] Cards with a description preview and an info sheet with the full page in the builder, decisions, level up, spell
  and add-item pickers; checked on the emulator in Russian.
- [ ] iOS pickers still show names only (B-019).


## B-025: Features change the sheet

**Priority:** P1 · **Status:** done on Android; limits open. ADR-032.

- [x] Engine: granted feats, natural weapons, AC formulas, conditional modifiers, movement sources, Expertise,
  weapon proficiency by weapon name.
- [x] Mechanics for SRD species, classes, subclasses and feats (`mechanics.json`); the same for private packs.
- [x] Sheet: attacks from features, movement sources in the speed details, action cards open on tap, duplicate
  proficiencies marked in pickers.
- [ ] Active states (Rage, Bladesong...), advantage, immunities and extra dice stay in the text.
- [ ] Spells a species gains at levels 3 and 5 are granted from level 1; `SpellGrant.uses` is ignored.
- [ ] Choices the model cannot limit or offer (Metamagic, Invocations, Divine/Primal Order, Weapon Mastery, Skilled
  tools).
- [ ] A resource recovers on one kind of rest only ("regain one on a Short Rest"); resource dice do not grow.
- [ ] iOS screens (B-019); iOS action rows are keyed by name.

## B-026: Inventory order

**Priority:** P2 · **Status:** done on Android. ADR-033.

- [x] Equipped items first, then the rest, each by name; press and hold a card to drag it within its group; "Sort by name".
- [ ] Try dragging on a device (long lists scroll while dragging); not checked on the emulator.
- [ ] iOS lists in the same order but has no dragging (B-019).
