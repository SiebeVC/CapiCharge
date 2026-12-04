package be.capicharge.browser

import android.content.Context
import android.graphics.Bitmap
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import be.capicharge.adblock.AdBlocker
import be.capicharge.adblock.Domains
import be.capicharge.session.SavedTab
import be.capicharge.session.SavedTabs
import be.capicharge.session.TabOrder
import be.capicharge.session.TabRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/** Most tabs with a live WebView; the others are recreated from their URL when shown (P5.2). */
const val MAX_ALIVE_TABS = 3

/**
 * All open tabs (P5.2). One tab is active and shown; up to [MAX_ALIVE_TABS] keep their WebView
 * (the least recently shown ones lose it first). The tab list is saved to Room after page loads,
 * tab changes, surface loss and when the car session stops (P5.4), and restored at start (P5.5).
 *
 * Lives in `AppGraph`, so while the process runs, tabs survive a car disconnect untouched.
 */
class TabController(private val repository: TabRepository, private val scope: CoroutineScope) {

    val tabs = mutableStateListOf<BrowserTab>()

    var active by mutableStateOf<BrowserTab?>(null); private set

    /** False until the saved tabs are loaded; the car shows an empty screen meanwhile. */
    var ready by mutableStateOf(false); private set

    /** The tab overview covers the screen (P5.3). */
    var showingOverview by mutableStateOf(false); private set

    /** Text fields of the active tab report here (P4.3); background tabs stay quiet. */
    var fieldListener: FieldListener? = null
        set(value) {
            field = value
            active?.fieldListener = value
        }

    /** A page's upload button wants a photo or video (X.12); the car screen shows its picker. */
    var onPickFile: (FilePick) -> Boolean = { false }

    /** Icons of every tab's pages, to store favicons of pinned sites. */
    var onIcon: (pageUrl: String, icon: Bitmap) -> Unit = { _, _ -> }

    private var context: Context? = null
    private val alive = ArrayDeque<BrowserTab>()
    private var nextId = 1L

    /** Tab id → id of the tab whose page opened it as a new window (P5.9). */
    private val openers = mutableMapOf<Long, Long>()
    private val saves = Channel<Unit>(Channel.CONFLATED)

    init {
        scope.launch {
            restore(repository.load())
            for (request in saves) repository.save(snapshot())
        }
    }

    private fun restore(saved: SavedTabs) {
        nextId = (saved.tabs.maxOfOrNull { it.id } ?: 0) + 1
        saved.tabs.forEach { tabs += setUp(BrowserTab(it.id, it.url, it.title, it.scrollY)) }
        if (tabs.isEmpty()) tabs += setUp(BrowserTab(nextId++))
        ready = true
        activate(tabs.firstOrNull { it.id == saved.activeId } ?: tabs.first())
    }

    /** Desktop site (X.1) for every tab, from the phone's settings. */
    var desktopSite = false
        set(value) {
            field = value
            tabs.forEach { it.desktopSite = value }
        }

    /** Ad and tracker blocking (X.2), shared by every tab. */
    var adBlocker: AdBlocker? = null
        set(value) {
            field = value
            tabs.forEach { it.adBlocker = value }
        }

    /** Reloads the open pages on sites where [affected] says blocking changed (X.2). */
    /** Pauses audio and video on every open page (X.11). */
    fun pauseMedia() {
        tabs.forEach { it.webView?.evaluateJavascript(PAUSE_MEDIA_SCRIPT, null) }
    }

    fun reloadPages(affected: (site: String) -> Boolean) {
        tabs.forEach { tab ->
            val site = Domains.siteOfUrl(tab.url) ?: return@forEach
            if (tab.isAlive && !tab.showingHome && affected(site)) tab.reload()
        }
    }

    private fun setUp(tab: BrowserTab) = tab.apply {
        desktopSite = this@TabController.desktopSite
        adBlocker = this@TabController.adBlocker
        onIcon = { url, icon -> this@TabController.onIcon(url, icon) }
        onPageLoaded = {
            CookieManager.getInstance().flush()
            requestSave()
        }
        onNewWindow = { openWindow(opener = this) }
        onCloseWindow = { close(this) }
        onPickFile = { this@TabController.onPickFile(it) }
    }

    // --- Surface ---

    /** A car surface appeared: give the active tab a WebView in its [context]. */
    fun attach(context: Context) {
        this.context = context
        active?.let(::keepAlive)
    }

    /** The surface is gone: every WebView goes, the tabs stay (with their history in memory). */
    fun detach() {
        requestSave()
        alive.forEach { it.detach() }
        alive.clear()
        context = null
    }

    // --- Tabs ---

    /** The tab overview's New tab: a new tab on the Home screen. */
    fun newTab() = open(null)

    /** Opens [url] (or Home when null) in a new active tab at the end. */
    fun open(url: String?) {
        val tab = setUp(BrowserTab(nextId++, url))
        tabs += tab
        activate(tab)
    }

    /** A page opened a window: a new tab right after the opener, whose WebView the page fills. */
    private fun openWindow(opener: BrowserTab): WebView? {
        val ctx = context ?: return null
        val tab = setUp(BrowserTab(nextId++, home = false))
        tabs.add(TabOrder.insertIndex(tabs.size, tabs.indexOf(opener).takeIf { it >= 0 }), tab)
        openers[tab.id] = opener.id
        tab.attach(ctx, load = false)
        activate(tab)
        return tab.webView
    }

    fun select(tab: BrowserTab) {
        if (tab in tabs) activate(tab)
        showingOverview = false
    }

    fun close(tab: BrowserTab) {
        val index = tabs.indexOf(tab)
        if (index < 0) return
        val activeIndex = tabs.indexOf(active)
        tabs.removeAt(index)
        alive.remove(tab)
        tab.fieldListener = null
        tab.detach()
        // A closing window (e.g. a sign-in popup) returns to the page that opened it.
        val opener = openers.remove(tab.id)?.let { id -> tabs.firstOrNull { it.id == id } }
        val next = TabOrder.activeAfterClose(index, activeIndex, tabs.size)
        if (tab === active && opener != null) {
            active = null
            activate(opener)
        } else if (next < 0) {
            // Never zero tabs: the last one closing leaves a fresh Home tab.
            open(null)
        } else if (tab === active) {
            active = null
            activate(tabs[next])
        } else {
            requestSave()
        }
    }

    /** Close all: one fresh tab on the Home screen. */
    fun closeAll() {
        tabs.forEach { it.fieldListener = null; it.detach() }
        tabs.clear()
        alive.clear()
        openers.clear()
        active = null
        open(null)
    }

    fun showOverview() {
        active?.capturePreview()
        showingOverview = true
    }

    fun hideOverview() {
        showingOverview = false
    }

    private fun activate(tab: BrowserTab) {
        val previous = active
        if (previous !== tab) {
            previous?.fieldListener?.onFieldBlurred()
            previous?.fieldListener = null
            previous?.setForeground(false)
        }
        active = tab
        tab.fieldListener = fieldListener
        keepAlive(tab)
        tab.setForeground(true)
        requestSave()
    }

    /** Gives [tab] a WebView if the surface is there, and drops the oldest others beyond the limit. */
    private fun keepAlive(tab: BrowserTab) {
        val ctx = context ?: return
        alive.remove(tab)
        alive.addLast(tab)
        if (!tab.isAlive) tab.attach(ctx)
        while (alive.size > MAX_ALIVE_TABS) {
            val oldest = alive.first { it !== active }
            alive.remove(oldest)
            oldest.detach()
        }
    }

    // --- Saving (P5.4) ---

    fun requestSave() {
        if (ready) saves.trySend(Unit)
    }

    /** Saves right away and writes cookies to disk; for when the car session stops. */
    suspend fun saveNow() {
        if (!ready) return
        CookieManager.getInstance().flush()
        repository.save(snapshot())
    }

    private fun snapshot() = SavedTabs(
        tabs.map { SavedTab(it.id, it.url, it.title, it.scrollY) },
        active?.id,
    )

    /**
     * "Clear browsing data" (P5.7): every tab closes, the stored tabs are deleted, and so are
     * cookies (logins), site storage and the cache. Pinned sites and settings stay.
     */
    suspend fun clearBrowsingData(appContext: Context) {
        closeAll()
        repository.clear()
        repository.save(snapshot())
        suspendCancellableCoroutine { done ->
            CookieManager.getInstance().removeAllCookies { done.resume(Unit) }
        }
        CookieManager.getInstance().flush()
        WebStorage.getInstance().deleteAllData()
        WebView(appContext).apply { clearCache(true); destroy() }
    }
}
