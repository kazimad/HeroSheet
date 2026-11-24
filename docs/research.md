# Research: open content sources & licensing (2026-11)

## Use
| Source | Content | License | Notes |
|---|---|---|---|
| SRD 5.2.1 (WotC) | 2024 rules: 12 classes, 1 subclass each, 9 species, 4 backgrounds, 17 feats, 339 spells | CC-BY-4.0 | Base pack. Attribution required. https://www.dndbeyond.com/srd |
| SRD 5.1 (WotC) | 2014 rules: 12 classes, 1 subclass each, 9 races, 1 background, 1 feat, 319 spells | CC-BY-4.0 | Optional later |
| 5e-bits/5e-database | SRD 5.1 + 5.2 as structured JSON (`src/2014`, `src/2024/en`) | data: SRD CC-BY; code MIT | Primary import source (best structure) |
| Open5e API v2 | SRD + third-party docs (Kobold Press Tome of Heroes, Deep Magic, A5E, Black Flag…) | mixed CC-BY / OGL-1.0a | Optional extra packs; some features lack level data |

## Avoid
- 5etools mirrors, "compendium" dumps on GitHub — copies of closed books.
- Scraping D&D Beyond — violates ToS; no public API.
- Trademarks: no "Dungeons & Dragons"/"D&D", logos, product-identity names in branding.

## Coverage reality (Paladin example)
- SRD only: 1 subclass (Devotion) of 9 official.
- SRD + Open5e 5e-compatible docs: 8 subclasses, but only Devotion is official.
- Missing official content → user's private pack entered from own books (`content/private/`).
