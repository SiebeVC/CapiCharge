package be.capicharge.installer

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import be.capicharge.ui.Body
import be.capicharge.ui.LogoTile
import be.capicharge.ui.PhoneButton
import be.capicharge.ui.PhoneCard
import be.capicharge.ui.Wordmark
import be.capicharge.ui.theme.Capi
import be.capicharge.ui.theme.CapiTheme
import be.capicharge.ui.theme.CapiType

/** The release list from GitHub. */
sealed interface ReleaseList {
    data object Loading : ReleaseList
    data class Failed(val reason: String) : ReleaseList
    data class Loaded(val releases: List<AppRelease>) : ReleaseList
}

/** Everything the screen shows. */
data class InstallerState(
    val installed: List<InstalledApp> = emptyList(),
    val releases: ReleaseList = ReleaseList.Loading,
    val mayInstall: Boolean = true,
    /** Download or install in progress: what's happening, and 0..1 when known. */
    val busy: Pair<String, Float?>? = null,
    /** The outcome of the last action. */
    val message: String? = null,
)

/** What the buttons do. */
interface InstallerActions {
    fun install(release: AppRelease)
    fun makeVisible(app: InstalledApp)
    fun pickFile()
    fun allowInstalling()
    fun reload()
}

/** What installing [release] would do, for its button; null when it can't (an older version, X.10). */
fun installLabel(release: AppRelease, installed: InstalledApp?): String? {
    if (installed == null) return "Install ${release.version}"
    val order = Versions.compare(release.version, installed.version)
    return when {
        order > 0 -> "Update to ${release.version}"
        order == 0 -> "Reinstall ${release.version}"
        else -> null
    }
}

@Composable
fun InstallerScreen(state: InstallerState, actions: InstallerActions) {
    val c = Capi.colors
    val idle = state.busy == null
    val release = state.installed.firstOrNull { it.app == TargetApp.RELEASE }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bg)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(28.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LogoTile(painterResource(R.drawable.ic_capicharge_logo))
            Spacer(Modifier.width(14.dp))
            Wordmark()
        }
        Text("Installer", style = CapiType.screenTitle, color = c.text)
        Text(
            "Installs CapiCharge so Android Auto shows it: through Android's own installer, as if it came " +
                "from the Play Store.",
            style = CapiType.body,
            color = c.textSecondary,
        )

        state.busy?.let { (text, progress) ->
            PhoneCard("WORKING") {
                Body(text)
                if (progress != null) {
                    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth(), color = c.accent, trackColor = c.track)
                } else {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = c.accent, trackColor = c.track)
                }
            }
        }
        state.message?.let { message -> PhoneCard("RESULT") { Body(message) } }

        if (!state.mayInstall) {
            PhoneCard("PERMISSION") {
                Body("Android asks once whether this installer may install apps. Turn on \"Allow from this source\" and come back.")
                PhoneButton("Allow installing apps", filled = true, onClick = actions::allowInstalling)
            }
        }

        PhoneCard("ON THIS PHONE") {
            if (state.installed.isEmpty()) Body("CapiCharge isn't installed yet. Pick a version below.")
            state.installed.forEach { app ->
                Text("${app.app.label} ${app.version}", style = CapiType.button, color = c.text)
                if (app.record.visibleInCar) {
                    Text("Shows in Android Auto", style = CapiType.caption, color = c.accent)
                } else {
                    Text(
                        if (app.record.initiating == InstallRecord.ADB_SHELL) "Hidden in Android Auto: installed with adb"
                        else "Hidden in Android Auto: not installed as a Play Store app",
                        style = CapiType.caption,
                        color = c.warning,
                    )
                    PhoneButton("Make visible in Android Auto", filled = true, enabled = idle) { actions.makeVisible(app) }
                }
            }
        }

        PhoneCard("VERSIONS") {
            when (val list = state.releases) {
                ReleaseList.Loading -> Body("Loading the releases from GitHub…")
                is ReleaseList.Failed -> {
                    Body("Couldn't load the releases: ${list.reason}")
                    PhoneButton("Try again", filled = false, enabled = idle, onClick = actions::reload)
                }
                is ReleaseList.Loaded -> {
                    val latest = list.releases.firstOrNull()
                    if (latest == null) Body("There's no release on GitHub yet.")
                    latest?.let { LatestRelease(it, installLabel(it, release), idle) { actions.install(it) } }
                    val older = list.releases.drop(1)
                    if (older.isNotEmpty()) OlderReleases(older, release, idle, actions::install)
                }
            }
        }

        PhoneCard("APK FILE") {
            Body("Install a CapiCharge APK that's already on this phone, such as your own build.")
            PhoneButton("Choose an APK file", filled = false, enabled = idle, onClick = actions::pickFile)
        }
    }
}

/** The newest release, with a full-width button. */
@Composable
private fun LatestRelease(item: AppRelease, label: String?, idle: Boolean, onInstall: () -> Unit) {
    val c = Capi.colors
    Text(
        "CapiCharge ${item.version} · latest" + if (item.prerelease) " · pre-release" else "",
        style = CapiType.button,
        color = c.text,
    )
    Body("${item.date} · ${item.apkSize / 1_000_000} MB")
    if (label != null) PhoneButton(label, filled = true, enabled = idle, onClick = onInstall)
}

/** Older releases, folded away: one compact line each once opened. */
@Composable
private fun OlderReleases(items: List<AppRelease>, installed: InstalledApp?, idle: Boolean, onInstall: (AppRelease) -> Unit) {
    val c = Capi.colors
    var open by rememberSaveable { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable { open = !open },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Older versions (${items.size})", style = CapiType.caption, color = c.textSecondary, modifier = Modifier.weight(1f))
        Text(if (open) "▴" else "▾", style = CapiType.button, color = c.textSecondary)
    }
    if (!open) return
    items.forEach { item ->
        val label = installLabel(item, installed)
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "${item.version} · ${item.date}" + if (item.prerelease) " · pre-release" else "",
                style = CapiType.caption,
                color = c.textSecondary,
                modifier = Modifier.weight(1f),
            )
            if (label != null) {
                val modifier = Modifier.heightIn(min = 48.dp).padding(start = 12.dp)
                Box(
                    modifier = if (idle) modifier.clickable { onInstall(item) } else modifier,
                    contentAlignment = Alignment.Center,
                ) {
                    Text(label.substringBefore(' '), style = CapiType.caption, color = if (idle) c.accent else c.textMuted)
                }
            } else {
                Text("needs X.10", style = CapiType.caption, color = c.textMuted)
            }
        }
    }
}

private val previewActions = object : InstallerActions {
    override fun install(release: AppRelease) = Unit
    override fun makeVisible(app: InstalledApp) = Unit
    override fun pickFile() = Unit
    override fun allowInstalling() = Unit
    override fun reload() = Unit
}

private val previewState = InstallerState(
    installed = listOf(
        InstalledApp(TargetApp.RELEASE, "1.1.0", InstallRecord(InstallRecord.ADB_SHELL, InstallRecord.PLAY_STORE)),
    ),
    releases = ReleaseList.Loaded(
        listOf(
            AppRelease("1.2.0", "2026-12-04", "", 18_600_000, false),
            AppRelease("1.1.0", "2026-11-28", "", 18_500_000, false),
            AppRelease("1.0.0", "2026-11-20", "", 18_100_000, false),
        ),
    ),
)

@Preview(name = "Dark", widthDp = 400, heightDp = 1400)
@Composable
private fun InstallerDarkPreview() = CapiTheme(dark = true) { InstallerScreen(previewState, previewActions) }

@Preview(name = "Light", widthDp = 400, heightDp = 1400)
@Composable
private fun InstallerLightPreview() = CapiTheme(dark = false) { InstallerScreen(previewState, previewActions) }
