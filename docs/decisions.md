# Architecture decisions

## ADR-001: Toolchain versions (stage 1)
- **Context:** Brief requires latest stable versions pinned in `gradle/libs.versions.toml`.
- **Decision:** Kotlin 2.4.21, AGP 9.5.1 (needs Gradle 9.6.0), Room 2.8.5 + `BundledSQLiteDriver`, Koin 4.2.2, DataStore 1.3.0.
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
