package be.capicharge.browser

import be.capicharge.session.SearchEngines
import be.capicharge.session.SettingsRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AddressInputTest {
    private val google = SettingsRepository.DEFAULT_SEARCH_ENGINE

    @Test
    fun addressesOpenDirectly() {
        assertEquals("https://example.com", AddressInput.resolve("example.com", google))
        assertEquals("https://vrt.be/vrtmax", AddressInput.resolve(" vrt.be/vrtmax ", google))
        assertEquals("http://example.com/page", AddressInput.resolve("http://example.com/page", google))
        assertEquals("https://localhost:8080", AddressInput.resolve("localhost:8080", google))
        assertTrue(AddressInput.looksLikeAddress("192.168.1.1"))
        assertTrue(AddressInput.looksLikeAddress("about:blank"))
    }

    @Test
    fun everythingElseIsSearched() {
        assertEquals("https://www.google.com/search?q=weather+ghent", AddressInput.resolve("weather ghent", google))
        assertEquals("https://www.google.com/search?q=capybara", AddressInput.resolve("capybara", google))
        assertFalse(AddressInput.looksLikeAddress("v1.2"))
        assertFalse(AddressInput.looksLikeAddress("what is example.com"))
        assertNull(AddressInput.resolve("   ", google))
    }

    @Test
    fun searchEnginesAllHaveAPlaceholder() {
        assertEquals(google, SearchEngines.all.first().template)
        assertTrue(SearchEngines.all.all { "%s" in it.template && it.template.startsWith("https://") })
    }
}

class TextInputBrokerTest {
    private class RecordingSink : TextSink {
        val loaded = mutableListOf<String>()
        val filled = mutableListOf<String>()
        override fun load(url: String) { loaded += url }
        override fun fillField(text: String) { filled += text }
    }

    private val broker = TextInputBroker()
    private val sink = RecordingSink()
    private val email = TextTarget.WebField("Email", "", password = false)

    @Test
    fun withoutCarNothingIsSent() {
        assertEquals(TextTarget.None, broker.target.value)
        assertFalse(broker.send("example.com"))
        broker.onFieldTapped(email)
        assertNull(broker.request.value)
    }

    @Test
    fun addressTextLoadsOrSearches() {
        broker.attach(sink)
        assertTrue(broker.send("example.com"))
        assertTrue(broker.send("weather ghent"))
        assertEquals(listOf("https://example.com", "https://www.google.com/search?q=weather+ghent"), sink.loaded)
        assertFalse(broker.send("  "))
    }

    @Test
    fun focusedFieldGetsTheTextButOnlyATapOpensTheKeyboard() {
        broker.attach(sink)
        broker.onFieldFocused(email)
        assertNull(broker.request.value)
        assertEquals(email, broker.target.value)
        broker.send("me@example.com")
        assertEquals(listOf("me@example.com"), sink.filled)

        broker.onFieldTapped(email)
        assertEquals(email, broker.request.value)
    }

    @Test
    fun openRequestKeepsItsFieldWhenThePageBlurs() {
        broker.attach(sink)
        broker.onFieldTapped(email)
        broker.onFieldBlurred()
        assertEquals(TextTarget.Address, broker.target.value)
        broker.send("me@example.com")
        assertEquals(listOf("me@example.com"), sink.filled)
        assertNull(broker.request.value)
    }

    @Test
    fun addressKeyboardOverridesAFocusedField() {
        broker.attach(sink)
        broker.onFieldFocused(email)
        broker.openAddressKeyboard()
        broker.send("example.com")
        assertEquals(listOf("https://example.com"), sink.loaded)
        assertTrue(sink.filled.isEmpty())
    }

    @Test
    fun detachClosesEverything() {
        broker.attach(sink)
        broker.onFieldTapped(email)
        broker.detach()
        assertEquals(TextTarget.None, broker.target.value)
        assertNull(broker.request.value)
    }

    @Test
    fun dismissClosesTheRequest() {
        broker.attach(sink)
        broker.openAddressKeyboard()
        broker.dismiss()
        assertNull(broker.request.value)
    }
}
