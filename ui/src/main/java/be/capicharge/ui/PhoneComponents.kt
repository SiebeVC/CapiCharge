package be.capicharge.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import be.capicharge.ui.theme.Capi
import be.capicharge.ui.theme.CapiShape
import be.capicharge.ui.theme.CapiSize
import be.capicharge.ui.theme.CapiType

/*
 * Building blocks of the phone screens, shared by the browser app's phone screen and
 * CapiCharge Installer so both look the same.
 */

/** The header's logo tile: 56 dp, surfaceRaised, 2 dp accent border, with the logo inside. */
@Composable
fun LogoTile(logo: Painter) {
    val c = Capi.colors
    Box(
        modifier = Modifier
            .size(56.dp)
            .background(c.surfaceRaised, RoundedCornerShape(CapiShape.logoTile))
            .border(2.dp, c.accent, RoundedCornerShape(CapiShape.logoTile)),
        contentAlignment = Alignment.Center,
    ) {
        Image(logo, contentDescription = null, Modifier.size(40.dp))
    }
}

/** A section: a small caps label above a bordered card. */
@Composable
fun PhoneCard(label: String, content: @Composable () -> Unit) {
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
fun Body(text: String) {
    Text(text, style = CapiType.caption, color = Capi.colors.textSecondary)
}

/** A full-width button, at least [CapiSize.minTouch] high; [filled] for the main action. */
@Composable
fun PhoneButton(label: String, filled: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    val c = Capi.colors
    val shape = RoundedCornerShape(CapiShape.button)
    val modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = CapiSize.minTouch)
        .clip(shape)
        .background(if (filled && enabled) c.accent else c.surface)
        .border(1.dp, if (filled && enabled) c.accent else c.borderStrong, shape)
    Box(
        modifier = (if (enabled) modifier.clickable(onClick = onClick) else modifier).padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = CapiType.button,
            color = when {
                !enabled -> c.textMuted
                filled -> c.onAccent
                else -> c.text
            },
            textAlign = TextAlign.Center,
        )
    }
}

/** A command to type on the PC, in a monospace box. */
@Composable
fun Command(text: String) {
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
