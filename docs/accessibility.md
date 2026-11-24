# Accessibility and theming

## Themes

`ThemeMode` (System / Light / Dark) is a setting stored in DataStore and offered in *Settings → Theme*; the default
follows the system. Android uses two fixed Material 3 palettes (`ui/Theme.kt`) rather than wallpaper colours, so contrast
is the same on every phone; status/navigation bar icons follow the in-app choice. SwiftUI applies
`preferredColorScheme` from the same setting.

Measured WCAG contrast of the palettes (computed from the colour values; 4.5:1 is the AA minimum for text, 3:1 for
non-text UI):

| Pair | Light | Dark |
|---|---:|---:|
| Text on background | 16.3 | 14.3 |
| Secondary text on background | 8.9 | 10.9 |
| Primary on background | 7.1 | 10.9 |
| On-primary on primary | 7.4 | 7.7 |
| Error on background | 6.1 | 10.9 |
| On-secondary-container on container | 12.6 | 7.6 |
| Text on card | 14.0 | 11.2 |
| Outline on background (non-text) | 4.3 | 5.9 |

## Text size

All text is in `sp` / Dynamic Type and follows the system size. Checked on Android at font scale 2.0 in dark mode: the
class list, character sheet (Main, Actions, Features) and wizard buttons stay reachable. Fixes made because of that
check: stat cards, HP buttons, rests, resource, gold and inventory rows wrap (`FlowRow`) instead of overflowing or
breaking words, and the bottom bar caps its own font scale at 1.3 so labels stay on one line. The same wrapping is
done with adaptive `LazyVGrid`s in SwiftUI (unverified).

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
| VoiceOver, Dynamic Type, dark mode on iOS | **not done**: no Xcode |
