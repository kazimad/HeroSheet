# HeroSheet

Offline character sheet for 5th-edition fantasy tabletop RPGs (rules 2024 by default).
Kotlin Multiplatform + Room/SQLite, Jetpack Compose (Android), SwiftUI (iOS), Clean Architecture.

Personal, non-commercial project.

## Docs

- [docs/AGENT_PROMPT.md](docs/AGENT_PROMPT.md) — implementation brief (requirements, architecture, stages).
- [docs/data-model/README.md](docs/data-model/README.md) — data schema spec.
- [docs/data-model/examples/](docs/data-model/examples) — reference content and character JSON.
- [docs/research.md](docs/research.md) — open content sources and licensing notes.

Check the reference engine prototype:

    python3 docs/data-model/tools/check.py docs/data-model/examples

## Content license

Contains material from the System Reference Document 5.2.1 ("SRD 5.2.1") by Wizards of the Coast LLC,
available at https://www.dndbeyond.com/srd, licensed under CC-BY-4.0
(https://creativecommons.org/licenses/by/4.0/legalcode).
