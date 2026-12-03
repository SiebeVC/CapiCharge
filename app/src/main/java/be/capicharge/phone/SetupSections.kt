package be.capicharge.phone

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import be.capicharge.update.Release
import be.capicharge.update.UpdateState
import be.capicharge.ui.theme.Capi
import be.capicharge.ui.theme.CapiShape
import be.capicharge.ui.theme.CapiTheme
import be.capicharge.ui.theme.CapiType

/** The adb command that installs a release over the current app, keeping its data (§7.3). */
fun installCommand(version: String) = "adb install -r -i com.android.vending capicharge-$version.apk"

/**
 * Updates (P6.5): the result of the daily GitHub check. CapiCharge installs nothing itself; a new
 * version is installed from a PC with adb, over the old one, so tabs and logins stay.
 */
@Composable
fun UpdateSection(state: UpdateState, installed: String, onOpenRelease: (String) -> Unit, onCheckNow: () -> Unit) {
    val c = Capi.colors
    PhoneCard("UPDATES") {
        when (state) {
            UpdateState.Unknown -> Body("Checking for updates… You have version $installed.")
            UpdateState.UpToDate -> Body("You have the latest version, $installed.")
            is UpdateState.Available -> {
                Text("CapiCharge ${state.release.version} is available", style = CapiType.button, color = c.text)
                Body(
                    "You have $installed. Download the APK from the release page on your PC and install it over " +
                        "this one; your tabs, pinned sites and logins stay:",
                )
                Command(installCommand(state.release.version))
            }
        }
        if (state is UpdateState.Available) {
            PhoneButton("Open the release page", filled = true) { onOpenRelease(state.release.pageUrl) }
        }
        PhoneButton("Check now", filled = false, onClick = onCheckNow)
    }
}

/** Setup guide (P6.6, §7.2): what a fresh phone needs, also for installing updates later. */
@Composable
fun SetupSection() {
    PhoneCard("SETUP") {
        Step(1, "Turn on USB debugging: Settings → About phone → Software information, tap Build number 7 times, then Developer options → USB debugging.")
        Step(2, "Connect the phone to a PC with adb and install CapiCharge as a Play Store app:")
        Command(installCommand("<version>"))
        Step(3, "In Android Auto settings, tap Version 10 times, then ⋮ → Developer settings → check Unknown sources.")
        Step(4, "Connect to the car again: CapiCharge appears in the app launcher (or add it in Customize launcher).")
    }
}

@Composable
internal fun PhoneCard(label: String, content: @Composable () -> Unit) {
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) { content() }
    }
}

@Composable
internal fun Body(text: String) {
    Text(text, style = CapiType.caption, color = Capi.colors.textSecondary)
}

@Composable
private fun Step(number: Int, text: String) {
    val c = Capi.colors
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("$number.", style = CapiType.caption, color = c.accent)
        Body(text)
    }
}

/** A command to type on the PC, in a monospace box. */
@Composable
private fun Command(text: String) {
    val c = Capi.colors
    Text(
        text,
        style = CapiType.caption.copy(fontFamily = FontFamily.Monospace),
        color = c.text,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(CapiShape.button))
            .background(c.surfaceRaised)
            .padding(12.dp),
    )
}

@Preview(widthDp = 400, heightDp = 900)
@Composable
private fun SetupPreview() = CapiTheme(dark = true) {
    Column(Modifier.background(Capi.colors.bg).padding(24.dp), verticalArrangement = Arrangement.spacedBy(28.dp)) {
        UpdateSection(UpdateState.Available(Release("0.2.0", "", null)), "0.1.0", onOpenRelease = {}, onCheckNow = {})
        SetupSection()
    }
}
