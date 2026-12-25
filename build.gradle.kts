buildscript {
    repositories {
        google()
        mavenCentral()
    }
    dependencies {
        // AGP ships with its own Kotlin, this selects the version instead
        classpath(libs.kotlin.gradle.plugin)
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
}

// The detekt Gradle plugin doesn't support AGP 9, so the CLI is used directly
val detektClasspath = configurations.create("detektClasspath")

dependencies {
    detektClasspath.name(libs.detekt.cli)
    detektClasspath.name(libs.detekt.formatting)
}

val detektReport = layout.buildDirectory.file("reports/detekt/detekt.html")

tasks.register<JavaExec>("detekt") {
    group = "verification"
    description = "Runs static analysis and formatting checks on the Kotlin sources."
    classpath = detektClasspath
    mainClass = "io.gitlab.arturbosch.detekt.cli.Main"
    args(
        "--input", file("app/src").path,
        "--config", file("config/detekt.yml").path,
        "--build-upon-default-config",
        "--jvm-target", "17",
        "--report", "html:${detektReport.get().asFile.path}",
    )
    if (providers.gradleProperty("detekt.autoCorrect").isPresent) args("--auto-correct")
}
