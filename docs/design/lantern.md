# Lantern: visual direction

Proposal of 2026-11-25 (mockups on a private design canvas: https://claude.ai/artifact/49MrPEm8pq3L4asiWxcuMf).
Tracked as backlog item B-021.

## Principles

- **Table-first.** What you need mid-fight (HP, AC, initiative, speed, proficiency, conditions, inspiration) sits in a
  combat strip pinned above the sheet tabs. It collapses to one line (HP bar + AC + condition dot) outside the Main tab.
- **Dark-first, one warm accent.** Fixed palettes, no wallpaper colours. Colour roles carry game meaning and are used
  the same way on every screen:

  | Material role | Meaning | Dark | Light |
  |---|---|---|---|
  | primary | accent: selection, proficiency, HP bar | `#F0A35B` | `#8A4B10` |
  | secondary | magic: spell slots, temp HP, concentration | `#8FB4FF` | `#2F5BB0` |
  | tertiary | healing | `#86D8AE` | `#1E6B47` |
  | error | damage, warnings | `#F59A9C` | `#B3261E` |
  | background / surface | ground | `#14161B` | `#F7F6F3` |
  | surfaceContainerHighest | cards, neutral buttons | `#262A33` | `#E0DDD5` |

  Generic buttons use a neutral container, never `secondaryContainer` (that is magic).
  Damage and healing also differ in lightness, not only hue.
- **Numbers don't jump.** Every text style uses tabular figures (`tnum`).
- **Shapes:** 6 / 10 / 14 / 18 / 24 dp (extraSmall … extraLarge). Touch targets stay ≥ 48 dp.

## Screens proposed

Built on Android and iOS: theme, combat strip, HP keypad, ability tiles and skills, spells tab, character list. Open items are on
the B-021 checklist.

1. Sheet Main: pinned combat strip with Hit / Heal buttons; saves merged into the six ability tiles; skills in two
   columns.
2. HP keypad: a bottom sheet (Damage / Heal / Temp HP, number pad, quick amounts 1/5/10/half) replacing the
   −5/−1/+1/+5 buttons and the Amount field; shows the result before applying (temp HP absorbs first) and the
   concentration save DC.
3. Spells: save DC, attack and current concentration on top; slots as tappable pips; cards with casting time, range,
   effect.
4. Characters: "Last played" card, HP bar per character, icons in the bottom bar.
5. Wide / unfolded: rail + always-visible core column (HP, abilities, rests, level up) + tabbed detail pane.

## iOS differences

- Colours are dynamic `UIColor`s (`Lantern` in `Theme.swift`), so they follow the in-app theme choice. Text uses the
  system text styles with tabular figures; touch targets are ≥ 44 pt.
- A swipe up on the open strip closes it; after that it opens by a tap until the tab changes. At accessibility text sizes
  the strip is one line on Main too, because the full strip covers most of the screen there.
- The strip caps its text at `accessibility2`, segmented controls at `accessibility1`.

## Open

- Display font for character names (mockups use Fraunces, a serif). Must be bundled as a font resource (no network at
  runtime); not added yet. Body stays the platform sans.
