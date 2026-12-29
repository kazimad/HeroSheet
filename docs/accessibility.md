# Accessibility and theming

## Themes

`ThemeMode` (System / Light / Dark) is a setting stored in DataStore and offered in *Settings → Theme*; the default
follows the system. Android uses two fixed Material 3 palettes, the "Lantern" direction (`ui/Theme.kt`, `docs/design/lantern.md`), rather than wallpaper colours, so contrast
is the same on every phone; status/navigation bar icons follow the in-app choice. SwiftUI applies
`preferredColorScheme` from the same setting.

Measured WCAG contrast of the palettes (computed from the colour values; 4.5:1 is the AA minimum for text, 3:1 for
non-text UI):

| Pair | Light | Dark |
|---|---:|---:|
| Text on background | 15.8 | 15.0 |
| Text on card | 12.5 | 11.9 |
| Secondary text on background | 7.2 | 7.5 |
| Secondary text on card | 5.8 | 6.0 |
| Primary (accent) on background | 6.3 | 8.7 |
| On-primary on primary | 6.8 | 8.1 |
| On-primary-container on container | 13.3 | 8.1 |
| Secondary (magic) on background | 6.0 | 8.7 |
| On-secondary-container on container | 13.2 | 10.6 |
| Tertiary (healing) on background | 6.0 | 10.7 |
| On-tertiary-container on container | 13.3 | 8.8 |
| Error (damage) on background | 6.0 | 8.6 |
| On-error-container on container | 13.3 | 10.0 |
| Outline on background (non-text) | 4.1 | 3.8 |

## Text size

All text is in `sp` / Dynamic Type and follows the system size. Checked on Android at font scale 2.0 in dark mode: the
class list, character sheet (Main, Actions, Features) and wizard buttons stay reachable. Fixes made because of that
check: stat cards, HP buttons, rests, resource, gold and inventory rows wrap (`FlowRow`) instead of overflowing or
breaking words, and the bottom bar caps its own font scale at 1.3 so labels stay on one line. The same wrapping is
done in SwiftUI with `FlowLayout`, `ViewThatFits` and `AdaptiveRow` (controls go under the text).

Lantern redesign (B-021), checked at font scale 2.0: the combat strip stats share one row (short labels), the HP keypad
sheet scrolls if it does not fit, ability tiles stay three per row, and skills switch from two columns to one at font
scale ≥ 1.5. Slot pips and keypad keys keep ≥ 48 dp touch targets; each ability tile reads as one sentence in TalkBack
("Wisdom 11, modifier +0, saving throw +2, proficient").

iOS, checked at accessibility-extra-large in the simulator: ability tiles go two per row, skills use one column, slot pips
go under their level, and the combat strip starts as one line. The strip and segmented controls cap their own text size
(`docs/design/lantern.md`). Navigation bar titles in Russian are cut off at this size; the system draws them.

## Screen readers

- Counters and symbol buttons (`+`, `−`, `✕`) have spoken labels that name the thing changed ("Use one Channel
  Divinity", "Take 5 damage", "Increase STR").
- Stat cards, saving throws and skills read as one phrase ("Armor Class 18", "Athletics +4, proficient").
- Radio and checkbox rows expose their selected state (`selectable` / `toggleable`; `.isSelected` on iOS).
- Section titles are headings; expandable cards announce *Expand* / *Collapse*; spell slots and death saves announce
  their state.
- Touch targets are at least 48 dp (44 pt) for every counter and button.

## Verification status

| Item | Status |
|---|---|
| Contrast ratios | computed |
| Font scale 2.0 + dark theme, Android | checked by screenshots on the emulator |
| Compose smoke tests | pass |
| TalkBack pass by a person | **not done**: labels are set, nobody has listened to them yet |
| Dynamic Type (accessibility-extra-large) and dark mode, iOS | checked by screenshots in the simulator |
| VoiceOver pass by a person | **not done** (B-019): labels are set |
