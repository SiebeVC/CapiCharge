package be.capicharge.adblock

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Ad and tracker blocking for every tab (X.2). Tabs ask it from WebView's network thread whether
 * to block a request, and from the page script what CSS hides ad boxes. Off for sites the user
 * allowed on the phone, and for pages the lists themselves leave alone.
 */
class AdBlocker {
    @Volatile var filters: FilterSet? = null
        set(value) {
            field = value
            _listsDate.value = value?.lastModified
        }

    /** The phone's "Block ads and trackers" switch. */
    @Volatile var enabled = true

    /** Sites (see [Domains.siteOf]) where the user allowed ads. */
    @Volatile var allowedSites: Set<String> = emptySet()

    private val _listsDate = MutableStateFlow<Long?>(null)

    /** When the loaded lists were last changed by their authors; null until they're loaded. */
    val listsDate: StateFlow<Long?> = _listsDate.asStateFlow()

    /** True when blocking applies to pages on [pageHost]. */
    fun activeOn(pageHost: String): Boolean {
        if (!enabled || pageHost.isEmpty()) return false
        if (Domains.siteOf(pageHost) in allowedSites) return false
        val f = filters ?: return false
        return !f.pageAllowed(pageHost)
    }

    fun shouldBlock(url: String, pageHost: String, type: ResourceType?): Boolean {
        if (!url.startsWith("http")) return false
        val f = filters ?: return false
        return activeOn(pageHost) && f.shouldBlock(url, pageHost, type)
    }

    /** CSS hiding ad boxes in a frame from [frameHost], on a page from [pageHost]. */
    fun cosmeticCss(frameHost: String, pageHost: String): String {
        val f = filters ?: return ""
        return if (activeOn(pageHost) && frameHost.isNotEmpty()) f.cosmeticCss(frameHost) else ""
    }
}
