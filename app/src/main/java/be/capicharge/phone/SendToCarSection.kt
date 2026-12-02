package be.capicharge.phone

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import be.capicharge.browser.TextTarget
import be.capicharge.session.SearchEngine
import be.capicharge.session.SearchEngines
import be.capicharge.ui.theme.Capi
import be.capicharge.ui.theme.CapiShape
import be.capicharge.ui.theme.CapiTheme
import be.capicharge.ui.theme.CapiType

/**
 * "Send to car" (P4.5): text typed here goes to whatever the car is waiting for, a page's text
 * field or the address bar. When the car asks for text ([request] not null) the field takes
 * focus and the phone keyboard opens (P4.7).
 */
@Composable
fun SendToCarSection(target: TextTarget, request: TextTarget?, onSend: (String) -> Boolean) {
    val c = Capi.colors
    val goesTo = request ?: target
    val connected = goesTo != TextTarget.None
    val password = goesTo is TextTarget.WebField && goesTo.password
    val text = rememberTextFieldState()
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current

    LaunchedEffect(request) {
        if (request != null) {
            focus.requestFocus()
            keyboard?.show()
        }
    }

    fun send() {
        if (text.text.isNotBlank() && onSend(text.text.toString())) {
            text.clearText()
            keyboard?.hide()
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("SEND TO CAR", style = CapiType.sectionLabel, color = c.textMuted)
        Text(
            if (connected) "Goes to: ${goesTo.describe()}" else "Connect to the car to send text",
            style = CapiType.caption,
            color = if (request != null) c.accent else c.textSecondary,
        )
        val fieldModifier = Modifier.fillMaxWidth().focusRequester(focus)
        if (password) {
            OutlinedSecureTextField(
                state = text,
                enabled = connected,
                placeholder = { Text("Password") },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                onKeyboardAction = { send() },
                modifier = fieldModifier,
            )
        } else {
            OutlinedTextField(
                state = text,
                enabled = connected,
                lineLimits = TextFieldLineLimits.SingleLine,
                placeholder = { Text(if (goesTo is TextTarget.WebField) "Text for the field" else "Website or search") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Send),
                onKeyboardAction = { send() },
                modifier = fieldModifier,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clip(RoundedCornerShape(CapiShape.button))
                .background(if (connected) c.accent else c.surfaceRaised)
                .clickable(enabled = connected && text.text.isNotBlank(), onClick = ::send),
            contentAlignment = Alignment.Center,
        ) {
            Text("Send", style = CapiType.button, color = if (connected) c.onAccent else c.textMuted)
        }
    }
}

/** Search engine choice (P4.6). */
@Composable
fun SearchEngineSection(current: String, onSelect: (SearchEngine) -> Unit) {
    val c = Capi.colors
    val shape = RoundedCornerShape(CapiShape.card)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("SEARCH ENGINE", style = CapiType.sectionLabel, color = c.textMuted)
        Column(
            Modifier
                .clip(shape)
                .background(c.surface)
                .border(1.dp, c.border, shape),
        ) {
            SearchEngines.all.forEach { engine ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clickable { onSelect(engine) }
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(
                        selected = engine.template == current,
                        onClick = { onSelect(engine) },
                        colors = RadioButtonDefaults.colors(selectedColor = c.accent, unselectedColor = c.textMuted),
                    )
                    Text(engine.name, style = CapiType.body, color = c.text)
                }
            }
        }
    }
}

@Preview(widthDp = 400, heightDp = 560)
@Composable
private fun SendToCarPreview() = CapiTheme(dark = true) {
    Column(Modifier.background(Capi.colors.bg).padding(24.dp), verticalArrangement = Arrangement.spacedBy(28.dp)) {
        SendToCarSection(TextTarget.WebField("Email", "", password = false), request = null, onSend = { true })
        SearchEngineSection(SearchEngines.all.first().template, onSelect = {})
    }
}
