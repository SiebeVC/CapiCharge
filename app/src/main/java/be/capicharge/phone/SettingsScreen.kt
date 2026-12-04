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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import be.capicharge.ui.Body
import be.capicharge.ui.PhoneButton
import be.capicharge.R
import be.capicharge.browser.SpeedSource
import be.capicharge.browser.durationLabel
import be.capicharge.session.SettingsRepository
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlin.math.roundToInt
import be.capicharge.session.SearchEngines
import be.capicharge.ui.theme.Capi
import be.capicharge.ui.theme.CapiShape
import be.capicharge.ui.theme.CapiSize
import be.capicharge.ui.theme.CapiTheme
import be.capicharge.ui.theme.CapiType
import java.text.DateFormat
import java.util.Date

/**
 * The phone's Settings page: search engine, desktop site (X.1), ad blocking (X.2), browsing data, updates and the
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
    SettingsCard("WEBSITES") {
        SwitchRow(
            "Desktop site",
            "Sites show their computer version in the car. Turn this on for sites that won't play " +
                "video in a phone browser, such as Netflix. Open pages reload.",
            on,
            onChange,
        )
    }
}

/**
 * Ad and tracker blocking (X.2): the switch, the date of the filter lists, and the sites where
 * ads are allowed because blocking broke them. [carSite] is the site open in the car, if any.
 */
@Composable
fun AdBlockSection(
    on: Boolean,
    listsDate: Long?,
    carSite: String?,
    allowed: Set<String>,
    onChange: (Boolean) -> Unit,
    onAllow: (String) -> Unit,
    onBlockAgain: (String) -> Unit,
) {
    val c = Capi.colors
    val lists = listsDate?.let { " (lists of ${DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(it))})" }.orEmpty()
    SettingsCard("ADS AND TRACKERS") {
        SwitchRow(
            "Block ads and trackers",
            "Ads, trackers and the empty boxes they leave are removed from pages, with EasyList and " +
                "EasyPrivacy$lists. The lists update every week. Open pages reload.",
            on,
            onChange,
        )
        if (on) {
            if (carSite != null && carSite !in allowed) {
                Body("A site that doesn't work with blocking? Allow ads on the site open in the car:")
                PhoneButton("Allow ads on $carSite", filled = false) { onAllow(carSite) }
            }
            if (allowed.isNotEmpty()) {
                Text("Ads allowed on", style = CapiType.caption, color = c.textMuted)
                allowed.sorted().forEach { site ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(site, style = CapiType.body, color = c.text, modifier = Modifier.weight(1f))
                        Icon(
                            painterResource(R.drawable.ic_close),
                            contentDescription = "Block ads on $site again",
                            tint = c.textSecondary,
                            modifier = Modifier
                                .size(CapiSize.minTouch)
                                .clip(RoundedCornerShape(CapiShape.button))
                                .clickable { onBlockAgain(site) }
                                .padding(20.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * The optional driving lock (X.11, ADR-7), off by default: covers the car screen while the car
 * moves. [permissionsAllowed] is false while the car's speed or the location isn't allowed; [source] is where
 * the speed came from in the current or last car session.
 */
@Composable
fun DrivingLockSection(
    on: Boolean,
    pause: Boolean,
    unlockAfterSeconds: Int,
    permissionsAllowed: Boolean,
    source: SpeedSource?,
    onChange: (Boolean) -> Unit,
    onPauseChange: (Boolean) -> Unit,
    onUnlockAfterChange: (Int) -> Unit,
    onAllowLocation: () -> Unit,
) {
    val c = Capi.colors
    SettingsCard("DRIVING") {
        SwitchRow(
            "Lock while driving",
            "Covers the car screen while the car moves and comes back once the car has stood still for a while. " +
                "The speed comes from the car, or from the phone's location if the car doesn't send it. " +
                "CapiCharge can't tell a driver from a passenger, so this is your choice.",
            on,
            onChange,
        )
        if (on) {
            UnlockAfterSlider(unlockAfterSeconds, onUnlockAfterChange)
            SwitchRow(
                "Pause sound while locked",
                "Pauses video and audio on the pages when the lock starts. Off: the sound keeps playing.",
                pause,
                onPauseChange,
            )
            if (!permissionsAllowed) {
                Body("The lock needs access to the car's speed and, for cars that don't send it, the phone's location.")
                PhoneButton("Allow speed and location", filled = true, onClick = onAllowLocation)
            }
            Text(
                source?.let { "Speed comes from ${it.label}." } ?: "No speed received yet: connect to the car.",
                style = CapiType.caption,
                color = c.textMuted,
            )
        }
    }
}

/**
 * The phone's photos and videos in the car (X.12): Home's Photos button, off by default. Pages'
 * upload buttons use the same picker in the car whether the button is on or not; both need
 * [allowed].
 */
@Composable
fun PhoneMediaSection(on: Boolean, allowed: Boolean, onChange: (Boolean) -> Unit, onAllow: () -> Unit) {
    SettingsCard("PHOTOS AND VIDEOS") {
        SwitchRow(
            "Photos button in the car",
            "Adds a Photos button to Home in the car, to look at this phone's photos and play its videos on the car screen.",
            on,
            onChange,
        )
        Body(
            "When a website asks for a file (an upload button), the car shows the same photos and videos to choose from.",
        )
        if (!allowed) {
            Body("CapiCharge needs access to your photos and videos for both. It only reads them.")
            PhoneButton("Allow photos and videos", filled = true, onClick = onAllow)
        }
    }
}

/** How long the car stands still before the lock lifts: 10 s to 2 min in 5 s steps; saved when the finger lets go. */
@Composable
private fun UnlockAfterSlider(seconds: Int, onChange: (Int) -> Unit) {
    val c = Capi.colors
    val range = SettingsRepository.UNLOCK_AFTER_RANGE
    var value by remember(seconds) { mutableFloatStateOf(seconds.toFloat()) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Unlock after standing still", style = CapiType.button, color = c.text)
        Body(
            "${durationLabel(value.roundToInt())}. Short enough to browse once parked or charging, " +
                "long enough that a red light doesn't unlock it.",
        )
        Slider(
            value = value,
            onValueChange = { value = (it / STEP_SECONDS).roundToInt() * STEP_SECONDS.toFloat() },
            onValueChangeFinished = { onChange(value.roundToInt()) },
            valueRange = range.first.toFloat()..range.last.toFloat(),
            steps = (range.last - range.first) / STEP_SECONDS - 1,
            modifier = Modifier.heightIn(min = CapiSize.minTouch),
            colors = SliderDefaults.colors(
                thumbColor = c.accent,
                activeTrackColor = c.accent,
                inactiveTrackColor = c.control,
                // It snaps to 5 s steps; 22 tick dots would only clutter the track.
                activeTickColor = Color.Transparent,
                inactiveTickColor = Color.Transparent,
            ),
        )
        Row {
            Text(durationLabel(range.first), style = CapiType.caption, color = c.textMuted, modifier = Modifier.weight(1f))
            Text(durationLabel(range.last), style = CapiType.caption, color = c.textMuted)
        }
    }
}

private const val STEP_SECONDS = 5

/** A section label with a card under it, like the other phone sections. */
@Composable
private fun SettingsCard(label: String, content: @Composable () -> Unit) {
    val c = Capi.colors
    val shape = RoundedCornerShape(CapiShape.card)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, style = CapiType.sectionLabel, color = c.textMuted)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(c.surface)
                .border(1.dp, c.border, shape)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) { content() }
    }
}

/** A setting that is on or off: the whole row toggles it. */
@Composable
private fun SwitchRow(title: String, description: String, on: Boolean, onChange: (Boolean) -> Unit) {
    val c = Capi.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = CapiSize.minTouch)
            .clickable(role = Role.Switch) { onChange(!on) },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = CapiType.button, color = c.text)
            Body(description)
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

@Preview(widthDp = 400, heightDp = 900)
@Composable
private fun SettingsPreview() = CapiTheme(dark = true) {
    SettingsPage(onBack = {}) {
        SearchEngineSection(SearchEngines.all.first().template, onSelect = {})
        DesktopSiteSection(on = true, onChange = {})
        AdBlockSection(true, 1796297460000L, "nieuwsblad.be", setOf("vtmgo.be"), {}, {}, {})
        DrivingLockSection(true, false, 15, false, SpeedSource.CAR, {}, {}, {}, {})
        PhoneMediaSection(on = true, allowed = false, onChange = {}, onAllow = {})
        BrowsingDataSection(onClear = {})
    }
}
