package be.capicharge.browser

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import be.capicharge.R
import be.capicharge.ui.theme.Capi
import be.capicharge.ui.theme.CapiTheme
import be.capicharge.ui.theme.CapiType

/**
 * The optional driving lock (X.11; design: *Driving lock · Listen mode*): the sleeping capybara,
 * the "Driving" chip and "Eyes on the road.". The design's read-aloud player belongs to read aloud
 * (X.5) and isn't built. Shown over everything while the car moves; the tabs stay as they were.
 */
@Composable
fun DrivingLockScreen(d: CarDimens, soundPlays: Boolean, unlockAfterSeconds: Int) {
    val c = Capi.colors
    BoxWithConstraints(Modifier.fillMaxSize().padding(d.screenPadding), contentAlignment = Alignment.Center) {
        val art = minOf(maxHeight * 0.75f, maxWidth * 0.35f)
        val narrow = maxWidth < 640.dp
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            if (!narrow) {
                Image(painterResource(R.drawable.ic_capicharge_sleeping), contentDescription = null, modifier = Modifier.size(art))
                Spacer(Modifier.size(d.sectionGap))
            }
            Column(verticalArrangement = Arrangement.spacedBy(d.groupGap)) {
                DrivingChip()
                Text(
                    "Eyes on the road.",
                    style = CapiType.display.copy(fontSize = d.headline),
                    color = c.text,
                )
                Text(
                    (if (soundPlays) "The sound keeps playing. " else "Sound is paused. ") +
                        "CapiCharge is back when you've stopped for ${durationLabel(unlockAfterSeconds)}.",
                    style = CapiType.body,
                    color = c.textSecondary,
                )
            }
        }
    }
}

/** The design's "Driving" chip, in the warning colour. */
@Composable
private fun DrivingChip() {
    val c = Capi.colors
    val shape = RoundedCornerShape(50)
    Row(
        modifier = Modifier
            .clip(shape)
            .border(1.5.dp, c.warning, shape)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Spacer(Modifier.size(10.dp).clip(CircleShape).background(c.warning))
        Text("Driving", style = CapiType.button, color = c.warning)
    }
}

@Preview(name = "Driving lock", widthDp = 1920, heightDp = 720)
@Composable
private fun DrivingLockPreview() = CapiTheme(dark = true) {
    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().background(Capi.colors.bg)) {
        DrivingLockScreen(CarLayout.choose(720, 1f, covered = false).dimens, soundPlays = true, unlockAfterSeconds = 15)
    }
}
