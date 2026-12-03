package be.capicharge.phone

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import be.capicharge.R
import be.capicharge.session.SearchEngines
import be.capicharge.ui.theme.Capi
import be.capicharge.ui.theme.CapiShape
import be.capicharge.ui.theme.CapiSize
import be.capicharge.ui.theme.CapiTheme
import be.capicharge.ui.theme.CapiType

/**
 * The phone's Settings page: search engine, desktop site (X.1), browsing data, updates and the
 * setup guide. Opened from the main screen; the back gesture or the arrow goes back.
 */
@Composable
fun SettingsPage(onBack: () -> Unit, sections: @Composable () -> Unit) {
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
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(
                painterResource(R.drawable.ic_back),
                contentDescription = "Back",
                tint = c.text,
                modifier = Modifier
                    .size(CapiSize.minTouch)
                    .clip(RoundedCornerShape(CapiShape.button))
                    .clickable(onClick = onBack)
                    .padding(18.dp),
            )
            Text("Settings", style = CapiType.screenTitle, color = c.text)
        }
        sections()
    }
}

/** The main screen's way into [SettingsPage]. */
@Composable
fun SettingsButton(onClick: () -> Unit) {
    PhoneButton("Settings", filled = false, onClick = onClick)
}

/**
 * Desktop site (X.1): sites get desktop Chrome's user agent instead of the phone's. Some sites
 * only play video on desktop (Netflix blocks mobile browsers). Open pages reload at once.
 */
@Composable
fun DesktopSiteSection(on: Boolean, onChange: (Boolean) -> Unit) {
    val c = Capi.colors
    val shape = RoundedCornerShape(CapiShape.card)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("WEBSITES", style = CapiType.sectionLabel, color = c.textMuted)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = CapiSize.minTouch)
                .clip(shape)
                .background(c.surface)
                .border(1.dp, c.border, shape)
                .clickable(role = Role.Switch) { onChange(!on) }
                .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Desktop site", style = CapiType.button, color = c.text)
                Body(
                    "Sites show their computer version in the car. Turn this on for sites that won't play " +
                        "video in a phone browser, such as Netflix. Open pages reload.",
                )
            }
            Switch(
                checked = on,
                onCheckedChange = onChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = c.onAccent,
                    checkedTrackColor = c.accent,
                    uncheckedThumbColor = c.textMuted,
                    uncheckedTrackColor = c.control,
                    uncheckedBorderColor = c.borderStrong,
                ),
            )
        }
    }
}

@Preview(widthDp = 400, heightDp = 900)
@Composable
private fun SettingsPreview() = CapiTheme(dark = true) {
    SettingsPage(onBack = {}) {
        SearchEngineSection(SearchEngines.all.first().template, onSelect = {})
        DesktopSiteSection(on = true, onChange = {})
        BrowsingDataSection(onClear = {})
    }
}
