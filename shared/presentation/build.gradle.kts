import org.jetbrains.kotlin.gradle.plugin.mpp.apple.XCFramework

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidKmpLibrary)
    alias(libs.plugins.ktlint)
}

val iosEnabled = gradle.extra["iosEnabled"] as Boolean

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
            api(libs.koin.core)
            api(libs.koin.core.viewmodel)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}
