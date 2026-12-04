package be.capicharge.installer

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import be.capicharge.ui.theme.CapiTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.io.File

/**
 * CapiCharge Installer (P6.9): lists the releases on GitHub, downloads the chosen one and hands it
 * to Android's own package installer with the Play Store named as installer, so Android Auto
 * shows CapiCharge (ADR-4). Also installs an APK file from the phone, and the APK that
 * `scripts/install-as-play.sh` pushes (intent [ACTION_INSTALL_FILE] with extra [EXTRA_FILE]).
 */
class InstallerActivity : ComponentActivity() {
    private val installer by lazy { ApkInstaller(this) }
    private val installedApps by lazy { InstalledApps(packageManager) }
    private val downloads by lazy { Downloads(cacheDir) }

    private var state by mutableStateOf(InstallerState())

    /**
     * The APK handed to Android's installer and when its app was last installed before (0: not
     * installed), to tell the outcome when the user comes back.
     */
    private var pending: Pair<ApkInfo, Long>? = null

    private val systemInstaller = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        refresh()
        val (apk, before) = pending ?: return@registerForActivityResult
        pending = null
        val now = installedApps.find(TargetApp.of(apk.packageName) ?: return@registerForActivityResult)
        state = state.copy(
            busy = null,
            message = when {
                now == null || now.updated == before -> "${label(apk)} wasn't installed."
                now.record.visibleInCar ->
                    "${label(apk)} is installed. It shows in Android Auto from the next time the phone connects to the car."
                else -> "${label(apk)} is installed, but Android didn't record the Play Store as installer, so " +
                    "Android Auto may still hide it."
            },
        )
    }

    private val filePicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) work("Copying the APK file…") { installFile(downloads.copy(contentResolver, uri)) }
    }

    private val actions = object : InstallerActions {
        override fun install(release: AppRelease) = installRelease(release)

        override fun makeVisible(app: InstalledApp) {
            if (app.app == TargetApp.DEV) {
                state = state.copy(
                    message = "CapiCharge Dev is your own build and isn't on GitHub: install it again with " +
                        "scripts/install-as-play.sh, which hands it to this installer.",
                )
                return
            }
            val release = (state.releases as? ReleaseList.Loaded)?.releases?.firstOrNull { it.version == app.version }
            if (release == null) {
                state = state.copy(message = "CapiCharge ${app.version} isn't on GitHub. Install a version from the list.")
            } else {
                installRelease(release)
            }
        }

        override fun pickFile() = filePicker.launch(arrayOf("application/vnd.android.package-archive"))

        override fun allowInstalling() = startActivity(installer.permissionIntent())

        override fun reload() = loadReleases()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { CapiTheme { InstallerScreen(state, actions) } }
        // Also here: an install from the intent below may open Android's installer before onResume.
        refresh()
        loadReleases()
        if (savedInstanceState == null) handle(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    /** Back from Android's settings or installer: the permission and install record may have changed. */
    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        state = state.copy(installed = installedApps.all(), mayInstall = installer.mayInstall())
    }

    private fun loadReleases() {
        state = state.copy(releases = ReleaseList.Loading)
        lifecycleScope.launch {
            state = state.copy(
                releases = try {
                    ReleaseList.Loaded(Releases.fetch())
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    ReleaseList.Failed(e.message ?: "no connection")
                },
            )
        }
    }

    /** The APK that scripts/install-as-play.sh pushed into this app's files folder. */
    private fun handle(intent: Intent?) {
        if (intent?.action != ACTION_INSTALL_FILE) return
        val name = intent.getStringExtra(EXTRA_FILE)
        val folder = getExternalFilesDir(null)
        // Only a plain file name inside our own folder: nothing else can be installed this way.
        if (name == null || folder == null || name.contains('/') || name.startsWith(".")) {
            state = state.copy(message = "No APK file given.")
            return
        }
        val file = File(folder, name)
        if (!file.isFile) {
            state = state.copy(message = "$name isn't in the installer's folder.")
            return
        }
        work("Checking $name…") { installFile(file) }
    }

    private fun installRelease(release: AppRelease) {
        if (!installer.mayInstall()) {
            askPermission()
            return
        }
        work("Downloading CapiCharge ${release.version}…") {
            val file = downloads.download(release) { progress ->
                state = state.copy(busy = "Downloading CapiCharge ${release.version}…" to progress)
            }
            installFile(file)
        }
    }

    /** Checks [file] and hands it to Android's installer; the outcome arrives in [systemInstaller]. */
    private fun installFile(file: File) {
        if (!installer.mayInstall()) {
            askPermission()
            return
        }
        val apk = installer.inspect(file)
        if (apk == null) {
            state = state.copy(busy = null, message = "This file isn't an APK.")
            return
        }
        val app = TargetApp.of(apk.packageName)
        val installed = app?.let(installedApps::find)
        val problem = ApkCheck.problem(
            apk,
            installed,
            app?.let { installer.installedCertificates(it.packageName) },
        )
        if (problem != null) {
            state = state.copy(busy = null, message = problem)
            return
        }
        pending = apk to (installed?.updated ?: 0L)
        state = state.copy(busy = "Android's installer asks you to confirm ${label(apk)}." to null)
        systemInstaller.launch(installer.installIntent(file))
    }

    private fun askPermission() {
        state = state.copy(
            busy = null,
            mayInstall = false,
            message = "First allow this installer to install apps, then try again.",
        )
        startActivity(installer.permissionIntent())
    }

    /** Runs [block] with a busy message; failures end up in the result card. */
    private fun work(text: String, block: suspend () -> Unit) {
        state = state.copy(busy = text to null, message = null)
        lifecycleScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                state = state.copy(busy = null, message = "That didn't work: ${e.message ?: e.javaClass.simpleName}")
            }
        }
    }

    private fun label(apk: ApkInfo) = "${TargetApp.of(apk.packageName)?.label ?: apk.packageName} ${apk.version}"

    companion object {
        const val ACTION_INSTALL_FILE = "be.capicharge.installer.INSTALL_FILE"
        const val EXTRA_FILE = "file"
    }
}
