package be.capicharge.phone

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import be.capicharge.R
import be.capicharge.session.PinnedSite
import be.capicharge.ui.SiteIcon
import be.capicharge.ui.theme.Capi
import be.capicharge.ui.theme.CapiShape
import be.capicharge.ui.theme.CapiTheme
import be.capicharge.ui.theme.CapiType
import kotlin.math.roundToInt

private val ROW_HEIGHT = 72.dp
private val ROW_GAP = 8.dp

/** What the phone's pin list can do; implemented with `ShortcutRepository` (P3.6). */
interface PinEditor {
    fun add(url: String, label: String)
    fun rename(site: PinnedSite, label: String)
    fun unpin(site: PinnedSite)
    fun move(from: Int, to: Int)
}

/**
 * Pinned sites on the phone (P3.6): rename (tap a row), unpin, drag the handle to reorder, and
 * add by URL. Changes show in the car right away because both observe the same Room table.
 */
@Composable
fun PinnedSitesSection(pins: List<PinnedSite>, editor: PinEditor) {
    val c = Capi.colors
    var adding by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<PinnedSite?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("PINNED SITES", style = CapiType.sectionLabel, color = c.textMuted, modifier = Modifier.weight(1f))
            TextButton(onClick = { adding = true }) { Text("Add", style = CapiType.button, color = c.accent) }
        }
        if (pins.isEmpty()) {
            Text("No pinned sites. Add one here or pin a page in the car.", style = CapiType.caption, color = c.textSecondary)
        }
        ReorderableList(pins, editor, onRename = { renaming = it })
    }

    if (adding) {
        AddPinDialog(onDismiss = { adding = false }, onAdd = { url, label -> editor.add(url, label); adding = false })
    }
    renaming?.let { site ->
        RenameDialog(site, onDismiss = { renaming = null }, onRename = { editor.rename(site, it); renaming = null })
    }
}

@Composable
private fun ReorderableList(pins: List<PinnedSite>, editor: PinEditor, onRename: (PinnedSite) -> Unit) {
    val step = with(LocalDensity.current) { (ROW_HEIGHT + ROW_GAP).toPx() }
    var dragging by remember { mutableStateOf<Long?>(null) }
    var offset by remember { mutableFloatStateOf(0f) }

    Column(verticalArrangement = Arrangement.spacedBy(ROW_GAP)) {
        pins.forEachIndexed { index, site ->
            val isDragged = dragging == site.id
            PinRow(
                site = site,
                modifier = Modifier
                    .zIndex(if (isDragged) 1f else 0f)
                    .graphicsLayer { translationY = if (isDragged) offset else 0f },
                handle = Modifier.pointerInput(site.id, index, pins.size) {
                    detectDragGestures(
                        onDragStart = { dragging = site.id; offset = 0f },
                        onDrag = { change, amount -> change.consume(); offset += amount.y },
                        onDragEnd = {
                            val to = (index + (offset / step).roundToInt()).coerceIn(0, pins.lastIndex)
                            if (to != index) editor.move(index, to)
                            dragging = null; offset = 0f
                        },
                        onDragCancel = { dragging = null; offset = 0f },
                    )
                },
                onClick = { onRename(site) },
                onUnpin = { editor.unpin(site) },
            )
        }
    }
}

@Composable
private fun PinRow(site: PinnedSite, modifier: Modifier, handle: Modifier, onClick: () -> Unit, onUnpin: () -> Unit) {
    val c = Capi.colors
    val shape = RoundedCornerShape(CapiShape.button)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(ROW_HEIGHT)
            .clip(shape)
            .background(c.surface)
            .border(1.dp, c.border, shape)
            .clickable(onClickLabel = "Rename ${site.label}", onClick = onClick)
            .padding(start = 4.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(handle.size(48.dp), contentAlignment = Alignment.Center) {
            Text("⋮⋮", style = CapiType.button, color = c.textMuted)
        }
        SiteIcon(site, 44.dp, 14.dp)
        Column(Modifier.weight(1f)) {
            Text(site.label, style = CapiType.button, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(site.host, style = CapiType.caption, color = c.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Box(
            Modifier.size(48.dp).clip(RoundedCornerShape(CapiShape.button)).clickable(onClickLabel = "Unpin ${site.label}", onClick = onUnpin),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(R.drawable.ic_close), contentDescription = "Unpin", tint = c.textSecondary, modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
private fun AddPinDialog(onDismiss: () -> Unit, onAdd: (url: String, label: String) -> Unit) {
    var url by remember { mutableStateOf("") }
    var label by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pin a site") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("Address") },
                    placeholder = { Text("example.com") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                )
                OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text("Name (optional)") }, singleLine = true)
            }
        },
        confirmButton = { TextButton(enabled = url.isNotBlank(), onClick = { onAdd(url, label) }) { Text("Pin") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun RenameDialog(site: PinnedSite, onDismiss: () -> Unit, onRename: (String) -> Unit) {
    var label by remember { mutableStateOf(site.label) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rename pin") },
        text = { OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text("Name") }, singleLine = true) },
        confirmButton = { TextButton(enabled = label.isNotBlank(), onClick = { onRename(label) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Preview(widthDp = 400, heightDp = 500)
@Composable
private fun PinnedSitesPreview() = CapiTheme(dark = true) {
    Box(Modifier.background(Capi.colors.bg).padding(24.dp)) {
        PinnedSitesSection(
            listOf(
                PinnedSite(1, "YouTube", "https://www.youtube.com", null),
                PinnedSite(2, "VRT MAX", "https://www.vrt.be/vrtmax/", null),
            ),
            object : PinEditor {
                override fun add(url: String, label: String) = Unit
                override fun rename(site: PinnedSite, label: String) = Unit
                override fun unpin(site: PinnedSite) = Unit
                override fun move(from: Int, to: Int) = Unit
            },
        )
    }
}
