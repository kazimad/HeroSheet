import dev.zacsweers.metro.gradle.OptionalBindingBehavior
import org.jetbrains.kotlin.gradle.plugin.mpp.apple.XCFramework

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidKmpLibrary)
    alias(libs.plugins.metro)
    alias(libs.plugins.ktlint)
}

val iosEnabled = gradle.extra["iosEnabled"] as Boolean

// A constructor default is used only where `@OptionalBinding` says so; otherwise a missing binding fails the build instead of
// silently creating a second instance (ADR-035).
metro {
    optionalBindingBehavior.set(OptionalBindingBehavior.REQUIRE_OPTIONAL_BINDING)
}

kotlin {
    android {
        namespace = "com.herosheet.presentation"
        compileSdk = 36
        minSdk = 26
        withHostTestBuilder {}
        compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_11) }
    }

    if (iosEnabled) {
        val xcf = XCFramework("HeroSheetShared")
        listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
            target.binaries.framework {
                baseName = "HeroSheetShared"
                isStatic = true
                export(project(":shared:domain"))
                export(project(":shared:core"))
                xcf.add(this)
            }
        }
    }

    sourceSets {
        commonMain.dependencies {
            api(project(":shared:domain"))
            api(project(":shared:core"))
            implementation(project(":shared:data"))
            api(libs.lifecycle.viewmodel)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}
