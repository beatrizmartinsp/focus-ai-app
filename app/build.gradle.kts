plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.novaera.focusia"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.novaera.focusia"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Focus AI API (weather + chat). Default: the dev API on the host machine as seen from
        // the Android emulator (10.0.2.2 = host loopback).
        // Override without editing this file, e.g. for a USB-connected phone via `adb reverse`
        // (see adbReverseApi below):
        //   ./gradlew installDebug -PapiBaseUrl=http://127.0.0.1:8000
        // (or `apiBaseUrl=...` in ~/.gradle/gradle.properties). Other hosts also need an
        // entry in src/debug/res/xml/network_security_config.xml to allow plain HTTP.
        val apiBaseUrl = providers.gradleProperty("apiBaseUrl").getOrElse("http://10.0.2.2:8000")
        buildConfigField("String", "API_BASE_URL", "\"$apiBaseUrl\"")
    }

    buildTypes {
        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

// Forwards the device's port 8000 to the API running on this machine, before every debug build.
// Ignored when no device is connected.
val adbReverseApi = tasks.register<Exec>("adbReverseApi") {
    description = "Runs `adb reverse tcp:8000 tcp:8000` so the app can reach the local API."
    executable = androidComponents.sdkComponents.adb.get().asFile.absolutePath
    args("reverse", "tcp:8000", "tcp:8000")
    isIgnoreExitValue = true
}
tasks.matching { it.name == "preDebugBuild" }.configureEach { dependsOn(adbReverseApi) }

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.material)
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.kotlinx.serialization)
    implementation(libs.okhttp)
    implementation(libs.kotlinx.serialization.json)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}