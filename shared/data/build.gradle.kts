import dev.zacsweers.metro.gradle.OptionalBindingBehavior

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.kotlinSerialization)
    alias(libs.plugins.androidKmpLibrary)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
    alias(libs.plugins.metro)
    alias(libs.plugins.ktlint)
}

val iosEnabled = gradle.extra["iosEnabled"] as Boolean

kotlin {
    android {
        namespace = "com.herosheet.data"
        compileSdk = 36
        minSdk = 26
        withHostTestBuilder {}
        compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_11) }
    }
    jvm {
        compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_11) }
    }
    if (iosEnabled) {
        iosArm64()
        iosSimulatorArm64()
    }

    sourceSets {
        commonMain.dependencies {
            api(project(":shared:domain"))
            implementation(libs.room.runtime)
            implementation(libs.sqlite.bundled)
            implementation(libs.datastore.preferences.core)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}

// A constructor default is used only where `@OptionalBinding` says so; otherwise a missing binding fails the build instead of
// silently creating a second instance (ADR-035).
metro {
    optionalBindingBehavior.set(OptionalBindingBehavior.REQUIRE_OPTIONAL_BINDING)
}

room {
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    add("kspAndroid", libs.room.compiler)
    add("kspJvm", libs.room.compiler)
    if (iosEnabled) {
        add("kspIosArm64", libs.room.compiler)
        add("kspIosSimulatorArm64", libs.room.compiler)
    }
}

// KSP's generated Room code lands in the jvm and per-architecture iOS source sets, where ktlint cannot filter it. The jvm
// target exists for tests only; its one small hand-written file is formatted by `ktlintFormat` on the common/test source
// sets. The iosArm64/iosSimulatorArm64 source sets hold generated code only (hand-written iOS code is in iosMain).
val generatedOnlySourceSets = Regex("ktlint(JvmMain|IosArm64Main|IosSimulatorArm64Main)SourceSet.*")
tasks.matching { it.name.matches(generatedOnlySourceSets) }.configureEach {
    enabled = false
}
