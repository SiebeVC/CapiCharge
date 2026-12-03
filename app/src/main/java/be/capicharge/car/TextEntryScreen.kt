package be.capicharge.car

import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.ItemList
import androidx.car.app.model.Row
import androidx.car.app.model.SearchTemplate
import androidx.car.app.model.Template
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import be.capicharge.browser.BrowserTab
import be.capicharge.browser.TabController
import be.capicharge.browser.TextInputBroker
import be.capicharge.browser.TextTarget
import be.capicharge.session.PinnedSite
import be.capicharge.session.Sites
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/** Most suggestions shown under the keyboard; hosts limit list length anyway. */
private const val MAX_SUGGESTIONS = 6

/**
 * The car keyboard (P4.2, P4.4): a [SearchTemplate] for the address bar or a page's text field.
 * For the address bar it suggests matching open tabs (switch to them) and pinned sites. Submitting hands the text to the
 * [broker]; text sent from the phone meanwhile closes this screen too.
 */
class TextEntryScreen(
    carContext: CarContext,
    private val target: TextTarget,
    private val broker: TextInputBroker,
    private val initialText: String,
    pins: Flow<List<PinnedSite>>,
    private val tabs: TabController,
    private val onOpenSite: (PinnedSite) -> Unit,
) : Screen(carContext) {

    private var query = initialText
    private var pinList = emptyList<PinnedSite>()
    private var done = false

    init {
        lifecycleScope.launch { pins.collect { pinList = it; invalidate() } }
        // The phone sent the text (or the car disconnected): nothing left to type here.
        lifecycleScope.launch {
            broker.request.collect { if (it == null && !done) close(dismiss = false) }
        }
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onDestroy(owner: LifecycleOwner) {
                if (!done) broker.dismiss()
            }
        })
    }

    override fun onGetTemplate(): Template {
        val callback = object : SearchTemplate.SearchCallback {
            override fun onSearchTextChanged(searchText: String) {
                query = searchText
                if (target == TextTarget.Address) invalidate()
            }

            override fun onSearchSubmitted(searchText: String) {
                done = true
                broker.send(searchText)
                screenManager.pop()
            }
        }
        return SearchTemplate.Builder(callback)
            .setHeaderAction(Action.BACK)
            .setSearchHint(hint())
            .setInitialSearchText(initialText)
            .setShowKeyboardByDefault(true)
            .setItemList(suggestions())
            .build()
    }

    private fun hint(): String = when (target) {
        is TextTarget.WebField -> when {
            target.password -> "Password (visible while typing)"
            target.label.isNotBlank() -> target.label
            else -> "Text for the page"
        }
        else -> "Search or enter a website"
    }

    private fun suggestions(): ItemList {
        val list = ItemList.Builder()
        if (target != TextTarget.Address) {
            return list.setNoItemsMessage("Type, then press Search to fill in the field").build()
        }
        val q = query.trim()
        // Other open tabs first: switching beats loading the page a second time.
        val openTabs = if (q.isEmpty()) emptyList() else tabs.tabs.filter { tab ->
            tab !== tabs.active && tab.url.isNotEmpty() &&
                (tab.title.contains(q, ignoreCase = true) || Sites.host(tab.url).contains(q, ignoreCase = true))
        }
        openTabs.take(MAX_SUGGESTIONS).forEach { tab -> list.addItem(tabRow(tab)) }
        val matches = pinList.filter {
            q.isEmpty() || it.label.contains(q, ignoreCase = true) || it.host.contains(q, ignoreCase = true)
        }
        matches.take(MAX_SUGGESTIONS - openTabs.size.coerceAtMost(MAX_SUGGESTIONS)).forEach { site ->
            list.addItem(
                Row.Builder()
                    .setTitle(site.label)
                    .addText(site.host)
                    .setOnClickListener {
                        done = true
                        broker.dismiss()
                        onOpenSite(site)
                        screenManager.pop()
                    }
                    .build(),
            )
        }
        if (matches.isEmpty() && openTabs.isEmpty()) list.setNoItemsMessage("Press Search to open or search")
        return list.build()
    }

    private fun tabRow(tab: BrowserTab): Row =
        Row.Builder()
            .setTitle(tab.title.ifBlank { Sites.displayHost(tab.url) })
            .addText("Open tab · ${Sites.displayHost(tab.url)}")
            .setOnClickListener {
                done = true
                broker.dismiss()
                tabs.select(tab)
                screenManager.pop()
            }
            .build()

    private fun close(dismiss: Boolean) {
        done = true
        if (dismiss) broker.dismiss()
        if (screenManager.top === this) screenManager.pop() else screenManager.remove(this)
    }
}
