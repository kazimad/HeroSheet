# HeroSheet — instructions for agents

- The implementation brief is `docs/AGENT_PROMPT.md`. Follow it; it has priority over other docs.
- Data schema: `docs/data-model/README.md`. Reference values for engine tests: run
  `python3 docs/data-model/tools/check.py docs/data-model/examples`.
- Record architectural decisions in `docs/decisions.md` (ADR format).
- Post-MVP work is tracked in `docs/BACKLOG.md`: take items from there, update their status, add new ideas as new items.
- UI languages: English and Russian (ADR-029); game content from packs stays English. Default ruleset: 5e-2024.
  Fully offline, no network at runtime.
- New UI text: Android `res/values` + `values-ru`, iOS `tr("…")` + `ru.lproj/Localizable.strings`, shared-layer text and
  game terms in `shared/presentation/.../i18n` (`Strings`, `EnStrings`, `RuStrings`). Never hardcode user-facing text.
- Never commit content from closed books. Private content lives in `content/private/` (git-ignored).
- Do not use the "Dungeons & Dragons" / "D&D" trademarks in app name, UI or store metadata.
