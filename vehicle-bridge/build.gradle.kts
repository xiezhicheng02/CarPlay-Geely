// Vehicle bridge: the separately installed read-only vehicle property provider.
// It implements the `:vehicle-api` AIDL contract and keeps the ECARX/OneOS/VHAL detail in this
// APK, so the app and the API module stay firmware-agnostic.
plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.geely.desktop.vehicle.bridge"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.geely.desktop.vehicle.bridge"
        // Matches the head unit: the bridge talks to vendor services that require Android 9.
        minSdk = 28
        targetSdk = 30
        versionCode = 49
        versionName = "1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    buildFeatures {
        aidl = true
        buildConfig = true
    }

    lint {
        // The bridge matches the head unit's platform target (Android 11), not Play requirements.
        disable += "ExpiredTargetSdkVersion"
        // Keep the installed bridge module buildable while legacy findings are cleaned up.
        baseline = file("lint-baseline.xml")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
}

dependencies {
    // The AIDL contract and typed client are shared, not copied: the bridge implements the API.
    implementation(project(":vehicle-api"))
}
