// P0 spike: throw-away module that tests drawing a WebView on the Android Auto navigation surface.
// Delete this module once P0 is done (see docs/planning.md).
plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "be.capicharge.spike"
    compileSdk = 36

    defaultConfig {
        applicationId = "be.capicharge.spike"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.0.1-spike"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(libs.androidx.car.app)
    implementation(libs.androidx.core.ktx)
    runtimeOnly(libs.androidx.car.app.projected)
}
