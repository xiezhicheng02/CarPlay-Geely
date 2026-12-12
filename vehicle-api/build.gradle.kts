// Vehicle bridge API: the firmware-agnostic vehicle abstraction consumed by the app.
// This module is contracts only - AIDL (`com.geely.desktop.vehicle.properties`), the typed
// client facade and the profile DTOs. The implementation lives in the `vehicle-bridge` APK, so a
// different bridge/firmware can be swapped in without touching the app module.
plugins {
    // AGP is already on the build classpath (the app module applies it), so no version here.
    id("com.android.library")
}

android {
    namespace = "com.shilapi.xcertplay.vehicle.api"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        minSdk = 28
        consumerProguardFiles("consumer-rules.pro")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    buildFeatures {
        aidl = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
}
