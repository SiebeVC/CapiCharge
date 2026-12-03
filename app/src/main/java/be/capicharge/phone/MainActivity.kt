package be.capicharge.phone

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import be.capicharge.R
import be.capicharge.appGraph
import be.capicharge.browser.Urls
import be.capicharge.session.PinnedSite
import kotlinx.coroutines.launch
import be.capicharge.ui.theme.Capi
import be.capicharge.ui.theme.CapiShape
import be.capicharge.ui.theme.CapiTheme
import be.capicharge.ui.theme.CapiType

/** Phone-side companion screen: "Send to car", pinned sites, settings and clearing browsing data. Setup and updates follow in P6. */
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
                val scope = rememberCoroutineScope()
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
                PhoneHome {
                    SendToCarSection(target, request, onSend = graph.textInput::send)
                    PinnedSitesSection(pins, editor)
                    SearchEngineSection(searchEngine) { engine ->
                        scope.launch { graph.settings.setSearchEngine(engine.template) }
                    }
                    BrowsingDataSection(onClear = {
                        graph.scope.launch { graph.tabs.clearBrowsingData(applicationContext) }
                    })
                }
            }
        }
    }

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
        Column(
            modifier = Modifier
                .background(c.surface, RoundedCornerShape(CapiShape.card))
                .border(1.dp, c.border, RoundedCornerShape(CapiShape.card))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("FIRST TIME IN THE CAR", style = CapiType.sectionLabel, color = c.textMuted)
            Text(
                "In Android Auto settings, tap Version 10 times, then ⋮ → Developer settings → " +
                    "Unknown sources. It takes effect the next time the phone connects.",
                style = CapiType.caption,
                color = c.textSecondary,
            )
        }
        sections()
    }
}

/** Logo tile (56 dp, surfaceRaised, 2 dp accent border) and the wordmark "capi" + "charge". */
@Composable
private fun Header() {
    val c = Capi.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .background(c.surfaceRaised, RoundedCornerShape(CapiShape.logoTile))
                .border(2.dp, c.accent, RoundedCornerShape(CapiShape.logoTile)),
            contentAlignment = Alignment.Center,
        ) {
            Image(painterResource(R.drawable.ic_capicharge_logo), contentDescription = null, Modifier.size(40.dp))
        }
        Spacer(Modifier.width(14.dp))
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(color = c.text)) { append("capi") }
                withStyle(SpanStyle(color = c.accent)) { append("charge") }
            },
            style = CapiType.wordmark,
        )
    }
}

@Preview(name = "Dark", widthDp = 400, heightDp = 800)
@Composable
private fun PhoneHomeDarkPreview() = CapiTheme(dark = true) { PhoneHome() }

@Preview(name = "Light", widthDp = 400, heightDp = 800)
@Composable
private fun PhoneHomeLightPreview() = CapiTheme(dark = false) { PhoneHome() }
