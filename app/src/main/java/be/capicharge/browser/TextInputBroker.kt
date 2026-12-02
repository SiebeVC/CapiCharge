package be.capicharge.browser

import be.capicharge.session.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Where typed text goes (§8.3, ADR-6). */
sealed interface TextTarget {
    /** No car connected: there is nothing to type into. */
    data object None : TextTarget

    /** The address bar: an address is opened, anything else is searched. */
    data object Address : TextTarget

    /** A text field on the page. [value] is empty for password fields. */
    data class WebField(val label: String, val value: String, val password: Boolean) : TextTarget
}

/** What the broker delivers text to; implemented by the car session around the active tab. */
interface TextSink {
    fun load(url: String)

    /** Writes [text] into the page's focused field, then moves to the form's next field or presses Enter. */
    fun fillField(text: String)
}

/**
 * The single entry point for text from the car keyboard and the phone (P4.1). It knows the
 * current [target] and whether someone asked for a keyboard ([request]): the car shows its
 * keyboard screen and the phone its "Type for the car" notification while a request is open.
 */
class TextInputBroker {

    private val _target = MutableStateFlow<TextTarget>(TextTarget.None)
    val target: StateFlow<TextTarget> = _target.asStateFlow()

    private val _request = MutableStateFlow<TextTarget?>(null)
    val request: StateFlow<TextTarget?> = _request.asStateFlow()

    /** Search URL template with `%s`, kept up to date from the settings. */
    @Volatile var searchTemplate: String = SettingsRepository.DEFAULT_SEARCH_ENGINE

    private var sink: TextSink? = null

    fun attach(sink: TextSink) {
        this.sink = sink
        _target.value = TextTarget.Address
    }

    fun detach() {
        sink = null
        _target.value = TextTarget.None
        _request.value = null
    }

    /** A page field got focus, possibly on its own (autofocus): no keyboard is opened. */
    fun onFieldFocused(field: TextTarget.WebField) {
        if (sink != null) _target.value = field
    }

    /** The user tapped a page field: open the keyboard for it. */
    fun onFieldTapped(field: TextTarget.WebField) {
        if (sink == null) return
        _target.value = field
        _request.value = field
    }

    /** The page field lost focus. An open keyboard request keeps its field. */
    fun onFieldBlurred() {
        if (sink != null) _target.value = TextTarget.Address
    }

    /** The address pill or Home search bar was tapped. */
    fun openAddressKeyboard() {
        if (sink != null) _request.value = TextTarget.Address
    }

    /** The keyboard was closed without sending. */
    fun dismiss() {
        _request.value = null
    }

    /**
     * Delivers [text] to the open request's target, or else to the current target.
     * Returns false when there is nowhere to send it (no car, or blank text for the address).
     */
    fun send(text: String): Boolean {
        val sink = sink ?: return false
        when (_request.value ?: _target.value) {
            is TextTarget.WebField -> sink.fillField(text)
            TextTarget.Address -> sink.load(AddressInput.resolve(text, searchTemplate) ?: return false)
            TextTarget.None -> return false
        }
        _request.value = null
        return true
    }
}
