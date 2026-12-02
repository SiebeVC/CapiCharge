package be.capicharge.car

import android.os.Handler
import android.os.Looper
import androidx.annotation.DrawableRes
import androidx.car.app.AppManager
import androidx.car.app.CarContext
import androidx.car.app.CarToast
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.CarIcon
import androidx.car.app.model.Template
import androidx.car.app.navigation.model.NavigationTemplate
import androidx.core.graphics.drawable.IconCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import be.capicharge.R
import be.capicharge.appGraph
import be.capicharge.browser.BrowserActions
import be.capicharge.browser.BrowserHost
import be.capicharge.session.PinnedSite
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** How long to wait for a surface before explaining the developer settings (P2.8). */
private const val SURFACE_TIMEOUT_MS = 5_000L

/**
 * The car screen (P2.2): a [NavigationTemplate] whose surface shows the browser. The Home and
 * Browsing screens are drawn on the surface; Reload is the one action the template requires.
 * Pan is a fallback for hosts that only send scroll events in pan mode (§8.3).
 */
class BrowserScreen(carContext: CarContext, private val host: BrowserHost) : Screen(carContext), BrowserActions {

    private val graph = carContext.appGraph
    private val main = Handler(Looper.getMainLooper())
    private var noSurfaceScreen: NoSurfaceScreen? = null
    private val checkSurface = Runnable {
        if (!host.isAttached && noSurfaceScreen == null) {
            noSurfaceScreen = NoSurfaceScreen(carContext).also { screenManager.push(it) }
        }
    }

    init {
        host.actions = this
        host.setDarkMode(carContext.isDarkMode)
        host.tab.onIcon = { pageUrl, icon -> lifecycleScope.launch { graph.shortcuts.onIconReceived(pageUrl, icon) } }
        carContext.getCarService(AppManager::class.java).setSurfaceCallback(
            SurfaceBridge(host, onSurfaceReady = ::surfaceReady),
        )
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onCreate(owner: LifecycleOwner) {
                main.postDelayed(checkSurface, SURFACE_TIMEOUT_MS)
                lifecycleScope.launch { graph.shortcuts.fetchMissingIcons() }
            }

            override fun onDestroy(owner: LifecycleOwner) {
                main.removeCallbacks(checkSurface)
                host.detach()
            }
        })
    }

    private fun surfaceReady() {
        noSurfaceScreen?.let { screenManager.remove(it) }
        noSurfaceScreen = null
    }

    fun onDarkModeChanged() = host.setDarkMode(carContext.isDarkMode)

    override fun onGetTemplate(): Template {
        // The template needs at least one action; everything else is drawn on the surface, so the
        // page can use the full height.
        val actions = ActionStrip.Builder()
            .addAction(iconAction(R.drawable.ic_reload) { host.tab.reload() })
            .build()

        return NavigationTemplate.Builder()
            .setActionStrip(actions)
            .setMapActionStrip(ActionStrip.Builder().addAction(Action.PAN).build())
            .build()
    }

    // --- BrowserActions, called from the surface UI ---

    override fun home() {
        lifecycleScope.launch {
            val homePage = graph.settings.homePage.first()
            if (homePage != null) host.tab.load(homePage) else host.tab.showHome()
        }
    }

    override fun open(site: PinnedSite) = host.tab.load(site.url)

    override fun togglePin() {
        val tab = host.tab
        if (tab.url.isEmpty()) return
        lifecycleScope.launch { graph.shortcuts.toggle(tab.url, tab.title) }
    }

    override fun unpin(site: PinnedSite) {
        lifecycleScope.launch { graph.shortcuts.unpin(site.id) }
    }

    override fun search() {
        CarToast.makeText(carContext, "Typing arrives in a later update", CarToast.LENGTH_SHORT).show()
    }

    private fun iconAction(@DrawableRes icon: Int, onClick: () -> Unit) =
        Action.Builder()
            .setIcon(CarIcon.Builder(IconCompat.createWithResource(carContext, icon)).build())
            .setOnClickListener(onClick)
            .build()
}
