pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "HeroSheet"

include(":shared:core")
include(":shared:domain")
include(":shared:data")
include(":shared:presentation")
include(":androidApp")
include(":content-pipeline")

// Apple targets need a full Xcode install. Auto-detect it; override with -Pherosheet.ios=true|false.
val iosEnabled: Boolean = providers.gradleProperty("herosheet.ios").map { it.toBoolean() }.orElse(
    providers.exec {
        commandLine("xcodebuild", "-version")
        isIgnoreExitValue = true
    }.result.map { it.exitValue == 0 },
).get()
gradle.extra["iosEnabled"] = iosEnabled
