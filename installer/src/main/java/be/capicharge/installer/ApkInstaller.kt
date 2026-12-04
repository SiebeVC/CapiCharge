package be.capicharge.installer

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File
import java.security.MessageDigest

/** What an APK file holds, read before installing it. */
data class ApkInfo(
    val packageName: String,
    val version: String,
    /** SHA-256 of the signing certificates, lowercase hex. */
    val certificates: Set<String>,
)

/** The checks before an APK goes to Android's installer; each answer is a message for the user, null is fine. */
object ApkCheck {
    /** CapiCharge's release key (`CN=CapiCharge`, P6.1): releases from GitHub must be signed with it. */
    const val RELEASE_CERTIFICATE = "7ba81c0882ebc2be4ee9fbc5294a82ff22b28be4357c3f8e222d4d90d7fa4e76"

    fun problem(apk: ApkInfo, installed: InstalledApp?, installedCertificates: Set<String>?): String? {
        val app = TargetApp.of(apk.packageName)
            ?: return "This APK isn't CapiCharge (it's ${apk.packageName})."
        if (app == TargetApp.RELEASE && RELEASE_CERTIFICATE !in apk.certificates) {
            return "This APK isn't signed with CapiCharge's release key, so it isn't installed."
        }
        if (installed != null && Versions.compare(apk.version, installed.version) < 0) {
            return "${app.label} ${installed.version} is installed and Android can't install an older version " +
                "(${apk.version}) over it. Going back to an older version comes later (X.10)."
        }
        if (installedCertificates != null && installedCertificates.isNotEmpty() &&
            installedCertificates.intersect(apk.certificates).isEmpty()
        ) {
            return "This APK is signed with another key than the installed ${app.label}, so Android would refuse " +
                "it. Uninstall ${app.label} first (that removes its tabs, pinned sites and logins)."
        }
        return null
    }
}

/**
 * Installs an APK the way KingInstaller's classic method does: through Android's own package
 * installer, with the Play Store named as installer. The record then reads "initiated by the
 * package installer, installed by the Play Store", which Android Auto accepts (ADR-4).
 */
class ApkInstaller(private val context: Context) {
    private val packages = context.packageManager

    /** Reads package name, version and signing certificates of an APK file; null when it isn't one. */
    fun inspect(file: File): ApkInfo? {
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }
        val info = packages.getPackageArchiveInfo(file.path, flags) ?: return null
        return ApkInfo(info.packageName, info.versionName.orEmpty(), certificates(info))
    }

    /** Signing certificates of an installed app; null when it isn't installed. */
    fun installedCertificates(packageName: String): Set<String>? = try {
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }
        certificates(packages.getPackageInfo(packageName, flags))
    } catch (_: PackageManager.NameNotFoundException) {
        null
    }

    /** Android asks the user once to let this app install apps ("Install unknown apps"). */
    fun mayInstall(): Boolean = packages.canRequestPackageInstalls()

    /** Opens the setting where the user allows this app to install apps. */
    fun permissionIntent(): Intent =
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))

    /** The intent that hands [file] to Android's package installer, naming the Play Store as installer. */
    @SuppressLint("RequestInstallPackagesPolicy")
    fun installIntent(file: File): Intent {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        @Suppress("DEPRECATION")
        return Intent(Intent.ACTION_INSTALL_PACKAGE).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            putExtra(Intent.EXTRA_NOT_UNKNOWN_SOURCE, true)
            putExtra(Intent.EXTRA_INSTALLER_PACKAGE_NAME, InstallRecord.PLAY_STORE)
            // The same extras as KingInstaller, which is known to work on Samsung and Pixel phones.
            putExtra("installerPackageName", InstallRecord.PLAY_STORE)
            putExtra("android.intent.extra.INSTALL_REASON", 1)
            // Straight to Android's own installer: other apps that install APKs (KingInstaller) would
            // otherwise make Android ask which app to use, and only Android's own gives the right record.
            systemInstaller(this)?.let(::setPackage)
        }
    }

    /** The system app among those that handle [intent], e.g. `com.google.android.packageinstaller`. */
    private fun systemInstaller(intent: Intent): String? {
        val candidates = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packages.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_SYSTEM_ONLY.toLong()))
        } else {
            @Suppress("DEPRECATION")
            packages.queryIntentActivities(intent, PackageManager.MATCH_SYSTEM_ONLY)
        }
        return candidates.firstOrNull()?.activityInfo?.packageName
    }

    private fun certificates(info: PackageInfo): Set<String> {
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signing = info.signingInfo ?: return emptySet()
            if (signing.hasMultipleSigners()) signing.apkContentsSigners else signing.signingCertificateHistory
        } else {
            @Suppress("DEPRECATION")
            info.signatures
        }
        return signatures.orEmpty().map { sha256(it.toByteArray()) }.toSet()
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}
