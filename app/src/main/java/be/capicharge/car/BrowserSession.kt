package be.capicharge.car

import android.content.Intent
import android.content.res.Configuration
import androidx.car.app.Screen
import androidx.car.app.Session
import be.capicharge.appGraph
import be.capicharge.browser.BrowserHost
import be.capicharge.browser.BrowserTab
import be.capicharge.browser.Urls

/**
 * One connection to the car screen. It owns the tab, so the page survives surface changes.
 * Restoring tabs from Room is added in P5.5.
 */
class BrowserSession : Session() {
    private var screen: BrowserScreen? = null

    override fun onCreateScreen(intent: Intent): Screen {
        val tab = BrowserTab(Urls.DEFAULT_HOME)
        carContext.appGraph.activeTab = tab
        val host = BrowserHost(carContext, tab)
        return BrowserScreen(carContext, host).also { screen = it }
    }

    override fun onCarConfigurationChanged(newConfiguration: Configuration) {
        screen?.onDarkModeChanged()
    }
}
