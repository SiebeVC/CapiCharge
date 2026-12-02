package be.capicharge

import android.content.Context
import androidx.datastore.preferences.preferencesDataStore
import be.capicharge.browser.BrowserInput
import be.capicharge.browser.BrowserTab
import be.capicharge.session.BrowserDatabase
import be.capicharge.session.FaviconStore
import be.capicharge.session.SettingsRepository
import be.capicharge.session.ShortcutRepository

private val Context.settingsDataStore by preferencesDataStore(name = "settings")

/**
 * Manual dependency container (§5.1). The phone activity and the car session share these
 * instances because they run in the same process.
 */
class AppGraph(context: Context) {
    private val appContext = context.applicationContext

    val database: BrowserDatabase by lazy { BrowserDatabase.create(appContext) }
    val settings: SettingsRepository by lazy { SettingsRepository(appContext.settingsDataStore) }
    val shortcuts: ShortcutRepository by lazy {
        ShortcutRepository(database.shortcutDao(), FaviconStore(appContext.filesDir))
    }

    /** The tab shown in the car, if connected. Replaced by `TabRepository` in P5.1. */
    var activeTab: BrowserTab? = null

    /** Feeds car input into the browser; the debug build uses it to replay scroll gestures. */
    var carInput: ((BrowserInput) -> Unit)? = null
}
