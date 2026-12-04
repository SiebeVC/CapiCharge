package be.capicharge.phone

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import be.capicharge.R
import be.capicharge.adblock.Domains
import be.capicharge.appGraph
import be.capicharge.browser.Urls
import be.capicharge.media.MEDIA_PERMISSIONS
import be.capicharge.media.hasMediaAccess
import be.capicharge.session.PinnedSite
import be.capicharge.session.SettingsRepository
import be.capicharge.update.UpdateState
import kotlinx.coroutines.launch
import be.capicharge.ui.LogoTile
import be.capicharge.ui.Wordmark
import be.capicharge.ui.theme.Capi
import be.capicharge.ui.theme.CapiTheme
import be.capicharge.ui.theme.CapiType

/**
 * Phone-side companion screen: "Send to car" and pinned sites, with a Settings page for the search
 * engine, desktop site (X.1), ad blocking (X.2), clearing browsing data, updates and the setup guide.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        askForNotifications()
        val graph = appGraph
        val shortcuts = graph.shortcuts
        setContent {
            CapiTheme {
                val pins by shortcuts.pins.collectAsState(initial = emptyList())
                val target by graph.textInput.target.collectAsState()
                val request by graph.textInput.request.collectAsState()
                val searchEngine by graph.settings.searchEngine.collectAsState(initial = "")
                val update by graph.updates.state.collectAsState(initial = UpdateState.Unknown)
                val desktopSite by graph.settings.desktopSite.collectAsState(initial = false)
                val adBlocking by graph.settings.adBlocking.collectAsState(initial = true)
                val adsAllowedOn by graph.settings.adsAllowedOn.collectAsState(initial = emptySet())
                val listsDate by graph.adBlocker.listsDate.collectAsState()
                val drivingLock by graph.settings.drivingLock.collectAsState(initial = false)
                val pauseWhenLocked by graph.settings.pauseWhenLocked.collectAsState(initial = false)
                val unlockAfter by graph.settings.unlockAfterSeconds.collectAsState(initial = SettingsRepository.UNLOCK_AFTER_DEFAULT)
                val speedSource by graph.driving.source.collectAsState()
                var speedAllowed by remember { mutableStateOf(hasSpeedPermissions()) }
                val askSpeed = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
                    speedAllowed = hasSpeedPermissions()
                }
                val phoneMedia by graph.settings.phoneMedia.collectAsState(initial = false)
                var mediaAllowed by remember { mutableStateOf(hasMediaAccess(this)) }
                val askMedia = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
                    mediaAllowed = hasMediaAccess(this)
                }
                // The site open in the car, for "Allow ads on …" (X.2).
                val carSite = graph.tabs.active?.takeIf { !it.showingHome }?.url?.let(Domains::siteOfUrl)
                var showingSettings by rememberSaveable { mutableStateOf(false) }
                BackHandler(enabled = showingSettings) { showingSettings = false }
                val scope = rememberCoroutineScope()
                // At most once a day, while this screen is open (P6.5).
                LaunchedEffect(Unit) { graph.updates.check() }
                val editor = remember {
                    object : PinEditor {
                        override fun add(url: String, label: String) {
                            scope.launch { shortcuts.pin(Urls.normalize(url), label) }
                        }
                        override fun rename(site: PinnedSite, label: String) {
                            scope.launch { shortcuts.rename(site.id, label) }
                        }
                        override fun unpin(site: PinnedSite) {
                            scope.launch { shortcuts.unpin(site.id) }
                        }
                        override fun move(from: Int, to: Int) {
                            scope.launch { shortcuts.move(from, to) }
                        }
                    }
                }
                val updates: @Composable () -> Unit = {
                    UpdateSection(
                        update,
                        graph.versionName,
                        onOpenInstaller = installerIntent()?.let { intent -> { startActivity(intent) } },
                        onOpenRelease = { url -> startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) },
                        onCheckNow = { scope.launch { graph.updates.check(force = true) } },
                    )
                }
                if (showingSettings) {
                    SettingsPage(onBack = { showingSettings = false }) {
                        SearchEngineSection(searchEngine) { engine ->
                            scope.launch { graph.settings.setSearchEngine(engine.template) }
                        }
                        DesktopSiteSection(desktopSite) { on ->
                            scope.launch { graph.settings.setDesktopSite(on) }
                        }
                        AdBlockSection(
                            adBlocking, listsDate, carSite, adsAllowedOn,
                            onChange = { on -> scope.launch { graph.settings.setAdBlocking(on) } },
                            onAllow = { site -> scope.launch { graph.settings.allowAds(site) } },
                            onBlockAgain = { site -> scope.launch { graph.settings.blockAdsAgain(site) } },
                        )
                        DrivingLockSection(
                            drivingLock, pauseWhenLocked, unlockAfter, speedAllowed, speedSource,
                            onChange = { on ->
                                scope.launch { graph.settings.setDrivingLock(on) }
                                if (on && !speedAllowed) askSpeed.launch(SPEED_PERMISSIONS)
                            },
                            onPauseChange = { on -> scope.launch { graph.settings.setPauseWhenLocked(on) } },
                            onUnlockAfterChange = { seconds -> scope.launch { graph.settings.setUnlockAfterSeconds(seconds) } },
                            onAllowLocation = { askSpeed.launch(SPEED_PERMISSIONS) },
                        )
                        PhoneMediaSection(
                            phoneMedia, mediaAllowed,
                            onChange = { on ->
                                scope.launch { graph.settings.setPhoneMedia(on) }
                                if (on && !mediaAllowed) askMedia.launch(MEDIA_PERMISSIONS)
                            },
                            onAllow = { askMedia.launch(MEDIA_PERMISSIONS) },
                        )
                        BrowsingDataSection(onClear = {
                            graph.scope.launch { graph.tabs.clearBrowsingData(applicationContext) }
                        })
                        updates()
                        SetupSection()
                    }
                } else {
                    PhoneHome {
                        SendToCarSection(target, request, onSend = graph.textInput::send)
                        PinnedSitesSection(pins, editor)
                        // A new version is news: shown here too, not only under Settings.
                        if (update is UpdateState.Available) updates()
                        SettingsButton { showingSettings = true }
                    }
                }
            }
        }
    }

    /** CapiCharge Installer's start screen (P6.9), the released one first; null when it isn't on the phone. */
    private fun installerIntent(): Intent? =
        INSTALLER_PACKAGES.firstNotNullOfOrNull(packageManager::getLaunchIntentForPackage)

    /** The driving lock (X.11) reads the car's speed and, as fallback, the phone's location: both are asked at runtime. */
    private fun hasSpeedPermissions() =
        SPEED_PERMISSIONS.all { checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }

    /** The "Type for the car" notification needs this permission on Android 13+ (P4.7). */
    private fun askForNotifications() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) return
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {}
            .launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}

@Composable
fun PhoneHome(sections: @Composable () -> Unit = {}) {
    val c = Capi.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bg)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(28.dp),
    ) {
        Header()
        Text("Where to, next?", style = CapiType.screenTitle, color = c.text)
        Text(
            "CapiCharge runs on your car's screen. Connect your phone to Android Auto and open " +
                "CapiCharge from the car's app launcher.",
            style = CapiType.body,
            color = c.textSecondary,
        )
        Text(
            "Not in the car's launcher yet? See Settings → Setup.",
            style = CapiType.caption,
            color = c.textMuted,
        )
        sections()
    }
}

/** Logo tile (56 dp, surfaceRaised, 2 dp accent border) and the wordmark "capi" + "charge". */
@Composable
private fun Header() {
    val c = Capi.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        LogoTile(painterResource(R.drawable.ic_capicharge_logo))
        Spacer(Modifier.width(14.dp))
        Wordmark()
    }
}

@Preview(name = "Dark", widthDp = 400, heightDp = 800)
@Composable
private fun PhoneHomeDarkPreview() = CapiTheme(dark = true) { PhoneHome() }

@Preview(name = "Light", widthDp = 400, heightDp = 800)
@Composable
private fun PhoneHomeLightPreview() = CapiTheme(dark = false) { PhoneHome() }

/** CapiCharge Installer (P6.9): the released app and own builds. */
private val INSTALLER_PACKAGES = listOf("be.capicharge.installer", "be.capicharge.installer.debug")

/** The driving lock's permissions (X.11): the car's speed (a runtime permission of Google Play services) and precise location. */
private val SPEED_PERMISSIONS = arrayOf(
    "com.google.android.gms.permission.CAR_SPEED",
    Manifest.permission.ACCESS_FINE_LOCATION,
    Manifest.permission.ACCESS_COARSE_LOCATION,
)
