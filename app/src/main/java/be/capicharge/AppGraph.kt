package be.capicharge

import android.content.Context
import androidx.datastore.preferences.preferencesDataStore
import be.capicharge.adblock.AdBlocker
import be.capicharge.adblock.FilterLists
import be.capicharge.browser.BrowserInput
import be.capicharge.browser.DrivingState
import be.capicharge.browser.TabController
import be.capicharge.browser.TextInputBroker
import be.capicharge.phone.PhoneKeyboardNotifier
import be.capicharge.session.BrowserDatabase
import be.capicharge.session.FaviconStore
import be.capicharge.session.SettingsRepository
import be.capicharge.session.ShortcutRepository
import be.capicharge.session.TabDatabase
import be.capicharge.session.TabRepository
import be.capicharge.update.UpdateChecker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

private val Context.settingsDataStore by preferencesDataStore(name = "settings")

/**
 * Manual dependency container (§5.1). The phone activity and the car session share these
 * instances because they run in the same process.
 */
class AppGraph(context: Context) {
    private val appContext = context.applicationContext
    /** For work that must finish even when the screen that started it goes away. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val database: BrowserDatabase by lazy { BrowserDatabase.create(appContext) }
    val settings: SettingsRepository by lazy { SettingsRepository(appContext.settingsDataStore) }
    val shortcuts: ShortcutRepository by lazy {
        ShortcutRepository(database.shortcutDao(), FaviconStore(appContext.filesDir))
    }

    /** Open tabs (P5). Created at app start, so the saved tabs are loaded before the car asks. */
    val tabs = TabController(TabRepository(TabDatabase.create(appContext).tabDao()), scope)

    /** The installed version, e.g. `0.1.0`. */
    val versionName: String =
        appContext.packageManager.getPackageInfo(appContext.packageName, 0).versionName.orEmpty()

    /** Daily check for a newer GitHub release (P6.5). */
    val updates: UpdateChecker by lazy { UpdateChecker(appContext.settingsDataStore, versionName) }

    /** Ad and tracker blocking (X.2), with its lists loaded and kept up to date in the background. */
    val adBlocker = AdBlocker()

    /** Text from the car keyboard and the phone (P4.1). */
    val textInput = TextInputBroker()

    /** The optional driving lock's live state (X.11). */
    val driving = DrivingState()

    init {
        scope.launch { settings.searchEngine.collect { textInput.searchTemplate = it } }
        scope.launch { settings.desktopSite.collect { tabs.desktopSite = it } }
        tabs.adBlocker = adBlocker
        FilterLists(appContext, adBlocker).start(scope)
        // Pages reload when blocking changes for their site, so the change shows at once.
        scope.launch {
            settings.adBlocking.collect { on ->
                val changed = adBlocker.enabled != on
                adBlocker.enabled = on
                if (changed) tabs.reloadPages { true }
            }
        }
        scope.launch {
            settings.adsAllowedOn.collect { sites ->
                val before = adBlocker.allowedSites
                adBlocker.allowedSites = sites
                if (before != sites) tabs.reloadPages { (it in before) != (it in sites) }
            }
        }
        PhoneKeyboardNotifier(appContext, textInput).start(scope)
    }

    /** Feeds car input into the browser; the debug build uses it to replay scroll gestures. */
    var carInput: ((BrowserInput) -> Unit)? = null
}
