# HeroSheet — instructions for agents

- The implementation brief is `docs/AGENT_PROMPT.md`. Follow it; it has priority over other docs.
- Data schema: `docs/data-model/README.md`. Reference values for engine tests: run
  `python3 docs/data-model/tools/check.py docs/data-model/examples`.
- Record architectural decisions in `docs/decisions.md` (ADR format).
- English only (UI and content). Default ruleset: 5e-2024. Fully offline, no network at runtime.
- Never commit content from closed books. Private content lives in `content/private/` (git-ignored).
- Do not use the "Dungeons & Dragons" / "D&D" trademarks in app name, UI or store metadata.
