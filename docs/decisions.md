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
