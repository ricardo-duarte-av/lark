import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// CI passes the signing key through the environment, locally it's read from the
// ignored signing directory. Without either, release builds are left unsigned.
val signingProperties = Properties().apply {
    val file = rootProject.file("signing/keystore.properties")
    if (file.exists()) file.inputStream().use(::load)
}

fun signingValue(env: String, property: String): String? =
    providers.environmentVariable(env).orNull?.takeIf(String::isNotBlank) ?: signingProperties.getProperty(property)

val keystore = providers.environmentVariable("SIGNING_KEYSTORE_FILE").orNull?.takeIf(String::isNotBlank)?.let(::file)
    ?: signingProperties.getProperty("storeFile")?.let { rootProject.file("signing/$it") }

android {
    namespace = "pt.aguiarvieira.lark"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "pt.aguiarvieira.lark"
        minSdk = 29
        targetSdk = 37
        versionCode = providers.environmentVariable("LARK_VERSION_CODE").orNull?.toInt() ?: 1
        versionName = providers.environmentVariable("LARK_VERSION_NAME").orNull ?: "dev"
    }

    signingConfigs {
        if (keystore?.exists() == true) {
            create("release") {
                storeFile = keystore
                storePassword = signingValue("SIGNING_STORE_PASSWORD", "storePassword")
                keyAlias = signingValue("SIGNING_KEY_ALIAS", "keyAlias")
                keyPassword = signingValue("SIGNING_KEY_PASSWORD", "keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.all { test ->
            // required by Robolectric, see https://robolectric.org/getting-started/
            val packages = listOf("lang", "util", "io", "net", "security", "text").map { "java.base/java.$it" } +
                listOf("java.base/jdk.internal.access", "java.desktop/java.awt.font")
            test.jvmArgs(packages.map { "--add-opens=$it=ALL-UNNAMED" })
            // -Pscreenshots runs the tests that take pictures for the screenshots workflow, and only those
            if (providers.gradleProperty("screenshots").isPresent) {
                val pictures = layout.buildDirectory.dir("screenshots")
                test.filter.includeTestsMatching("*Screenshots")
                test.outputs.dir(pictures)
                test.doFirst { pictures.get().asFile.deleteRecursively() }
            } else {
                test.filter.excludeTestsMatching("*Screenshots")
            }
        }
    }

    lint {
        warningsAsErrors = true
        // These depend on what was released since the last commit, not on the code
        disable += setOf(
            "AndroidGradlePluginVersion",
            "GradleDependency",
            "NewerVersionAvailable",
            "OldTargetApi",
        )
    }
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_17
        optIn.addAll(
            "androidx.compose.material3.ExperimentalMaterial3Api",
            "androidx.compose.material3.ExperimentalMaterial3ExpressiveApi",
            "kotlinx.coroutines.ExperimentalCoroutinesApi",
        )
    }
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons)
    implementation(libs.activity.compose)
    implementation(libs.core.ktx)
    implementation(libs.core.splashscreen)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.navigation.compose)
    implementation(libs.datastore)
    implementation(libs.browser)
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.exoplayer.hls)
    implementation(libs.media3.datasource.okhttp)
    implementation(libs.media3.ui)
    implementation(libs.coroutines.android)
    implementation(libs.serialization.json)
    implementation(libs.okhttp)
    implementation(libs.okhttp.coroutines)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.telephoto)

    debugImplementation(libs.compose.ui.tooling)
    debugImplementation(libs.compose.ui.test.manifest)

    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.junit)
    testImplementation(libs.coroutines.test)
    testImplementation(libs.turbine)
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation(libs.robolectric)
    testImplementation(libs.compose.ui.test.junit4)
}
