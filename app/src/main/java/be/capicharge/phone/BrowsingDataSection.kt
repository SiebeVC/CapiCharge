package be.capicharge.phone

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import be.capicharge.ui.theme.Capi
import be.capicharge.ui.theme.CapiShape
import be.capicharge.ui.theme.CapiSize
import be.capicharge.ui.theme.CapiTheme
import be.capicharge.ui.theme.CapiType

/**
 * "Clear browsing data" (P5.7): closes every tab and deletes cookies (logins), site storage and
 * the cache. Pinned sites and settings stay. Asks once more before it clears.
 */
@Composable
fun BrowsingDataSection(onClear: () -> Unit) {
    val c = Capi.colors
    val shape = RoundedCornerShape(CapiShape.card)
    var confirming by remember { mutableStateOf(false) }
    var cleared by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("BROWSING DATA", style = CapiType.sectionLabel, color = c.textMuted)
        Column(
            modifier = Modifier
                .clip(shape)
                .background(c.surface)
                .border(1.dp, c.border, shape)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                when {
                    cleared -> "Cleared. The car starts again with one new tab, and you're signed out of every site."
                    confirming -> "This closes all tabs and signs you out of every site. Pinned sites and settings stay."
                    else -> "Open tabs and logins are kept on this phone, also after a reboot."
                },
                style = CapiType.caption,
                color = c.textSecondary,
            )
            // Stacked at full width: side by side they don't fit on narrow phones.
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (confirming) {
                    PhoneButton("Clear everything", filled = true) {
                        confirming = false
                        cleared = true
                        onClear()
                    }
                    PhoneButton("Cancel", filled = false) { confirming = false }
                } else {
                    PhoneButton("Clear browsing data", filled = false) {
                        cleared = false
                        confirming = true
                    }
                }
            }
        }
    }
}

@Composable
internal fun PhoneButton(label: String, filled: Boolean, onClick: () -> Unit) {
    val c = Capi.colors
    val shape = RoundedCornerShape(CapiShape.button)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = CapiSize.minTouch)
            .clip(shape)
            .background(if (filled) c.accent else c.surface)
            .border(1.dp, if (filled) c.accent else c.borderStrong, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = CapiType.button, color = if (filled) c.onAccent else c.text, textAlign = TextAlign.Center)
    }
}

@Preview(widthDp = 400, heightDp = 240)
@Composable
private fun BrowsingDataPreview() = CapiTheme(dark = true) {
    Column(Modifier.fillMaxWidth().background(Capi.colors.bg).padding(24.dp)) {
        BrowsingDataSection(onClear = {})
    }
}
