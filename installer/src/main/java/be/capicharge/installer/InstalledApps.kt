package be.capicharge.installer

import android.content.pm.PackageManager
import android.os.Build

/** The apps this installer installs. */
enum class TargetApp(val packageName: String, val label: String) {
    /** The release build from GitHub. */
    RELEASE("be.capicharge", "CapiCharge"),

    /** Own builds (scripts/install-as-play.sh); never on GitHub. */
    DEV("be.capicharge.debug", "CapiCharge Dev");

    companion object {
        fun of(packageName: String) = entries.firstOrNull { it.packageName == packageName }
    }
}

/**
 * Who installed an app. Android Auto only shows apps that look installed by the Play Store: it
 * checks the installer, and refuses installs that adb started (`com.android.shell`) even when adb
 * named the Play Store as installer (ADR-4).
 */
data class InstallRecord(
    /** The app that started the install, e.g. `com.google.android.packageinstaller`; null before Android 11. */
    val initiating: String?,
    /** The app recorded as installer, e.g. `com.android.vending`. */
    val installer: String?,
) {
    val visibleInCar: Boolean get() = installer == PLAY_STORE && initiating != ADB_SHELL

    companion object {
        const val PLAY_STORE = "com.android.vending"
        const val ADB_SHELL = "com.android.shell"
    }
}

/** An installed CapiCharge; [updated] is when it was last installed (ms), to see whether a reinstall happened. */
data class InstalledApp(val app: TargetApp, val version: String, val record: InstallRecord, val updated: Long = 0)

/** Reads which CapiCharge apps are installed and how. */
class InstalledApps(private val packages: PackageManager) {
    fun find(app: TargetApp): InstalledApp? {
        val info = try {
            packages.getPackageInfo(app.packageName, 0)
        } catch (_: PackageManager.NameNotFoundException) {
            return null
        }
        return InstalledApp(app, info.versionName.orEmpty(), record(app.packageName), info.lastUpdateTime)
    }

    fun all(): List<InstalledApp> = TargetApp.entries.mapNotNull(::find)

    private fun record(packageName: String): InstallRecord =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val source = packages.getInstallSourceInfo(packageName)
            InstallRecord(source.initiatingPackageName, source.installingPackageName)
        } else {
            @Suppress("DEPRECATION")
            InstallRecord(null, packages.getInstallerPackageName(packageName))
        }
}
