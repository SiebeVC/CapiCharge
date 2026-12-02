package be.capicharge.car

import android.content.Intent
import android.content.res.Configuration
import androidx.car.app.Screen
import androidx.car.app.Session
import be.capicharge.appGraph
import be.capicharge.browser.BrowserHost
import be.capicharge.browser.BrowserTab

/**
 * One connection to the car screen. It owns the tab, so the page survives surface changes.
 * Restoring tabs from Room is added in P5.5.
 */
class BrowserSession : Session() {
    private var screen: BrowserScreen? = null

    override fun onCreateScreen(intent: Intent): Screen {
        val graph = carContext.appGraph
        val tab = BrowserTab()
        graph.activeTab = tab
        val host = BrowserHost(carContext, tab, graph.shortcuts.pins)
        graph.carInput = host::onInput
        return BrowserScreen(carContext, host).also { screen = it }
    }

    override fun onCarConfigurationChanged(newConfiguration: Configuration) {
        screen?.onDarkModeChanged()
    }
}
