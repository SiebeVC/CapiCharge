package be.capicharge

import android.content.Context
import androidx.datastore.preferences.preferencesDataStore
import be.capicharge.browser.BrowserTab
import be.capicharge.session.BrowserDatabase
import be.capicharge.session.SettingsRepository

private val Context.settingsDataStore by preferencesDataStore(name = "settings")

/**
 * Manual dependency container (§5.1). The phone activity and the car session share these
 * instances because they run in the same process.
 */
class AppGraph(context: Context) {
    private val appContext = context.applicationContext

    val database: BrowserDatabase by lazy { BrowserDatabase.create(appContext) }
    val settings: SettingsRepository by lazy { SettingsRepository(appContext.settingsDataStore) }

    /** The tab shown in the car, if connected. Replaced by `TabRepository` in P5.1. */
    var activeTab: BrowserTab? = null
}
