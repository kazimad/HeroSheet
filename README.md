# HeroSheet

Offline character sheet for 5th-edition fantasy tabletop RPGs (rules 2024 by default).
Kotlin Multiplatform + Room/SQLite, Jetpack Compose (Android), SwiftUI (iOS), Clean Architecture.

Personal, non-commercial project.

## Status

All six stages of the brief are implemented on Android and verified on an emulator. The SwiftUI app builds
and was checked in the iOS simulator, but not on a device; it lags behind Android (see `docs/BACKLOG.md`, B-019).

    ./gradlew check :androidApp:assembleDebug        # unit tests, lint, coverage gate, debug APK
    ./gradlew :androidApp:connectedDebugAndroidTest  # Compose smoke tests (needs an emulator/device)
    cd iosApp && swiftlint && xcodegen               # iOS: lint, then generate HeroSheet.xcodeproj (brew install xcodegen swiftlint)
    ./gradlew :content-pipeline:run --args="--source <5e-database>/src/2024/en --out shared/data/content/srd-2024 --report content-pipeline/report.md"

## Docs

- [docs/decisions.md](docs/decisions.md) — architecture decision records (ADR-001..023).
- [docs/accessibility.md](docs/accessibility.md), [docs/performance.md](docs/performance.md) — stage 6 results.
- [docs/data-model/pack-bundle.md](docs/data-model/pack-bundle.md) — importing your own content.
- [content-pipeline/report.md](content-pipeline/report.md) — what the SRD converter mapped and what it left as text.

- [docs/AGENT_PROMPT.md](docs/AGENT_PROMPT.md) — implementation brief (requirements, architecture, stages).
- [docs/data-model/README.md](docs/data-model/README.md) — data schema spec.
- [docs/data-model/examples/](docs/data-model/examples) — reference content and character JSON.
- [docs/research.md](docs/research.md) — open content sources and licensing notes.
- [docs/BACKLOG.md](docs/BACKLOG.md) — improvements after the MVP.

Check the reference engine prototype:

    python3 docs/data-model/tools/check.py docs/data-model/examples

## Content license

Contains material from the System Reference Document 5.2.1 ("SRD 5.2.1") by Wizards of the Coast LLC,
available at https://www.dndbeyond.com/srd, licensed under CC-BY-4.0
(https://creativecommons.org/licenses/by/4.0/legalcode).
