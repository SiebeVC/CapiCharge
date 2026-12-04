import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

/**
 * Release signing (P6.2, ADR-4): from the git-ignored `keystore.properties` on a PC
 * (created by `scripts/create-release-keystore.sh`), or from the CAPI_* environment
 * variables that the release workflow fills from repository secrets. Without either,
 * release builds stay unsigned.
 */
val releaseSigning: Map<String, String>? = run {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) {
        val props = Properties().apply { file.inputStream().use(::load) }
        listOf("storeFile", "storePassword", "keyAlias", "keyPassword").associateWith { props.getProperty(it).orEmpty() }
    } else {
        val env = mapOf(
            "storeFile" to "CAPI_KEYSTORE_FILE",
            "storePassword" to "CAPI_KEYSTORE_PASSWORD",
            "keyAlias" to "CAPI_KEY_ALIAS",
            "keyPassword" to "CAPI_KEY_PASSWORD",
        ).mapValues { System.getenv(it.value).orEmpty() }
        env.takeIf { values -> values.values.all { it.isNotEmpty() } }
    }
}

android {
    namespace = "be.capicharge"
    // Current AndroidX/Compose need compileSdk 37.1+. targetSdk stays 36.
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "be.capicharge"
        minSdk = 26
        targetSdk = 36
        versionCode = 4
        versionName = "1.1.0"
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
            // Own builds sit next to the release build: they're signed with another key, so
            // they couldn't be installed over it (P6.4).
            applicationIdSuffix = ".debug"
        }
        release {
            signingConfig = signingConfigs.findByName("release")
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

    buildFeatures {
        compose = true
    }
    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
}

ksp {
    // Exported Room schemas are committed (P1.3) so migrations can be tested later (P6.7).
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.car.app)
    implementation(libs.androidx.core.ktx)
    // Lets the car app run on phones projecting to Android Auto.
    runtimeOnly(libs.androidx.car.app.projected)

    implementation(project(":ui"))
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.activity.compose)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.webkit)

    testImplementation(libs.junit)
    testImplementation(libs.mockito.core)
    // Room migration tests on the JVM (P6.7): an instrumented test would uninstall the app.
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
}
