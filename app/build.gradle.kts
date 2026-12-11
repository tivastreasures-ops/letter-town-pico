plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.compose.compiler)
}

android {
    namespace = "com.lettertown.pico"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.lettertown.pico"
        minSdk = 35
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
        ndk { abiFilters.add("arm64-v8a") }
    }

    sourceSets {
        getByName("main") {
            // Her approved art, models, voices and video ship straight from the web build (no copies),
            // plus the model sizes measured by tools/glb_bounds.py.
            assets.srcDirs("../source-webxr/assets", "src/main/assets-gen")
        }
    }

    androidResources {
        // Voices and video play straight from the APK.
        noCompress += listOf("mp3", "mp4", "glb")
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            // Signed with the debug key so the contest APK installs on the emulator without extra setup.
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    kotlinOptions { jvmTarget = "11" }
    buildFeatures { compose = true }
}

dependencies {
    implementation("com.lettertown:core:1.0")
    implementation(libs.androidx.core.ktx)
    implementation(platform(libs.spatial.bom))
    implementation(libs.spatial.core)
    implementation(libs.spatial.ui.platform)
    implementation(libs.spatial.ui.foundation)
    implementation(libs.spatial.ui.design)
    implementation(libs.spatial.ui.sense)
    implementation(libs.spatial.ui.tracking)
    implementation(libs.androidx.ui.tooling)
    implementation(libs.androidx.annotation)
    implementation(libs.androidx.appcompat)
}

configurations.all {
    resolutionStrategy {
        // The PICO Spatial UI libraries bring their own Compose UI and foundation.
        exclude("androidx.compose.ui", "ui")
        exclude("androidx.compose.ui", "ui-graphics")
        exclude("androidx.compose.ui", "ui-text")
        exclude("androidx.compose.foundation", "foundation")
    }
}
