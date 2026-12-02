plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "be.capicharge"
    compileSdk = 36

    defaultConfig {
        applicationId = "be.capicharge"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(libs.androidx.car.app)
    implementation(libs.androidx.core.ktx)
    // Lets the car app run on phones projecting to Android Auto.
    runtimeOnly(libs.androidx.car.app.projected)

    testImplementation(libs.junit)
}
