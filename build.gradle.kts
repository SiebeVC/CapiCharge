import java.util.Properties

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
}

/**
 * Release signing (P6.2, ADR-4), shared by the app and CapiCharge Installer: from the git-ignored
 * `keystore.properties` on a PC (created by `scripts/create-release-keystore.sh`), or from the
 * CAPI_* environment variables that the release workflow fills from repository secrets. Without
 * either, release builds stay unsigned. Read it in a module with
 * `rootProject.extra["releaseSigning"]`.
 */
extra["releaseSigning"] = run {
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
