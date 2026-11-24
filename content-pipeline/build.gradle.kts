plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.kotlinSerialization)
    alias(libs.plugins.ktlint)
    application
}

application {
    mainClass.set("com.herosheet.pipeline.MainKt")
}

dependencies {
    implementation(project(":shared:domain"))
    implementation(libs.kotlinx.serialization.json)
    testImplementation(libs.kotlin.test)
}
