// CapiCharge Installer (P6.9): installs CapiCharge from GitHub (or an APK file) through Android's
// own package installer with the Play Store named as installer, so Android Auto shows the app.
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

@Suppress("UNCHECKED_CAST")
val releaseSigning = rootProject.extra["releaseSigning"] as Map<String, String>?

android {
    namespace = "be.capicharge.installer"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "be.capicharge.installer"
        minSdk = 26
        targetSdk = 36
        // Released together with the app, with the same version (gradle.properties).
        versionCode = providers.gradleProperty("capicharge.versionCode").get().toInt()
        versionName = providers.gradleProperty("capicharge.versionName").get()
    }

    signingConfigs {
        releaseSigning?.let { key ->
            create("release") {
                storeFile = file(key.getValue("storeFile"))
                storePassword = key.getValue("storePassword")
                keyAlias = key.getValue("keyAlias")
                keyPassword = key.getValue("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            // Like the app's own builds: next to the released installer, signed with another key.
            applicationIdSuffix = ".debug"
        }
        release {
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }
    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
}

dependencies {
    implementation(project(":ui"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    // org.json in the JVM tests.
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
}
