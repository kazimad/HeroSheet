import dev.zacsweers.metro.gradle.OptionalBindingBehavior

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.kotlinCompose)
    alias(libs.plugins.metro)
    alias(libs.plugins.ktlint)
}

android {
    namespace = "com.herosheet.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.herosheet.app"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }
    // Bundled content packs (shared with iOS) are packaged as assets: assets/<pack-id>/...
    sourceSets.getByName("main").assets.srcDir("../shared/data/content")
    buildFeatures {
        compose = true
    }
    // UI languages (ADR-029): Android 13+ lists them under per-app language settings. The default `values/` is English.
    androidResources {
        generateLocaleConfig = true
    }
    // The in-app language switch needs every language's resources on the device, not only the system one's.
    bundle {
        language {
            enableSplit = false
        }
    }
}

// A constructor default is used only where `@OptionalBinding` says so; otherwise a missing binding fails the build instead of
// silently creating a second instance (ADR-035).
metro {
    optionalBindingBehavior.set(OptionalBindingBehavior.REQUIRE_OPTIONAL_BINDING)
}

dependencies {
    implementation(project(":shared:presentation"))
    implementation(project(":shared:data"))
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.core)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.androidx.window)
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test.junit4)
    debugImplementation(libs.compose.ui.tooling)
    debugImplementation(libs.compose.ui.test.manifest)
}
