package be.capicharge.car

import android.content.Intent
import android.content.res.Configuration
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import be.capicharge.appGraph
import be.capicharge.browser.BrowserHost
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * One connection to the car screen. The tabs live in `AppGraph`, so they outlive the session: a
 * reconnect shows them right away, and after a restart they come back from Room (P5.5).
 */
class BrowserSession : Session() {
    private var screen: BrowserScreen? = null

    init {
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            // The car disconnected or the app went to the background: save tabs and cookies now,
            // the process may be killed soon (P5.4, P5.6). On the app's scope: the session's own
            // is cancelled when the session is destroyed.
            override fun onStop(owner: LifecycleOwner) {
                val graph = carContext.appGraph
                graph.scope.launch { graph.tabs.saveNow() }
            }
        })
    }

    override fun onCreateScreen(intent: Intent): Screen {
        val graph = carContext.appGraph
        val host = BrowserHost(carContext, graph.tabs, graph.shortcuts.pins)
        graph.carInput = host::onInput
        watchDriving(host)
        lifecycleScope.launch { graph.settings.phoneMedia.collect { on -> host.mediaButton = on } }
        return BrowserScreen(carContext, host).also { screen = it }
    }

    /**
     * The optional driving lock (X.11): measures only while the setting is on, covers the car
     * screen while driving and, if the user chose so, pauses the pages' sound when it starts.
     */
    private fun watchDriving(host: BrowserHost) {
        val graph = carContext.appGraph
        val monitor = DrivingMonitor(carContext, graph.driving)
        lifecycleScope.launch {
            graph.settings.drivingLock.collect { on -> if (on) monitor.start() else monitor.stop() }
        }
        lifecycleScope.launch {
            graph.settings.unlockAfterSeconds.collect { seconds -> monitor.stopAfterMs = seconds * 1000L }
        }
        lifecycleScope.launch {
            combine(graph.driving.locked, graph.settings.pauseWhenLocked, graph.settings.unlockAfterSeconds, ::Triple)
                .collect { (locked, pause, seconds) ->
                    val wasLocked = host.drivingLocked
                    host.setDrivingLock(locked, soundPlays = !pause, unlockAfterSeconds = seconds)
                    if (locked && !wasLocked && pause) {
                        host.tabs.pauseMedia()
                        host.media.pause()
                    }
                }
        }
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onDestroy(owner: LifecycleOwner) = monitor.stop()
        })
    }

    override fun onCarConfigurationChanged(newConfiguration: Configuration) {
        screen?.onDarkModeChanged()
    }
}
