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
