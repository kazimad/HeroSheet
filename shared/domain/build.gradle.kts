plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.kotlinSerialization)
    alias(libs.plugins.androidKmpLibrary)
    alias(libs.plugins.ktlint)
    alias(libs.plugins.kover)
}

val iosEnabled = gradle.extra["iosEnabled"] as Boolean

kotlin {
    android {
        namespace = "com.herosheet.domain"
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
            api(project(":shared:core"))
            api(libs.kotlinx.serialization.json)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}

// Rules engine coverage gate (AGENT_PROMPT §5: >= 90%). Model classes are generated-code heavy, so they are excluded.
kover {
    reports {
        filters {
            includes {
                packages(
                    "com.herosheet.domain.engine",
                    "com.herosheet.domain.formula",
                    "com.herosheet.domain.usecase",
                )
            }
        }
        verify {
            rule("Rules engine line coverage") {
                bound {
                    minValue = 90
                    coverageUnits = kotlinx.kover.gradle.plugin.dsl.CoverageUnit.LINE
                }
            }
        }
    }
}
