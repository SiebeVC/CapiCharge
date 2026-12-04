package be.capicharge.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import be.capicharge.ui.theme.Capi
import be.capicharge.ui.theme.CapiType
import be.capicharge.ui.theme.CapiWordmark

/** The wordmark: "capi" in the text colour and "charge" in the brand gradient (design §6). */
@Composable
fun Wordmark() {
    val brush = CapiWordmark.brush
    Text(
        buildAnnotatedString {
            withStyle(SpanStyle(color = Capi.colors.text)) { append("capi") }
            withStyle(SpanStyle(brush = brush)) { append("charge") }
        },
        style = CapiType.wordmark,
        maxLines = 1,
    )
}
