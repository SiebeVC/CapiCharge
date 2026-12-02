package be.capicharge.car

import android.os.Handler
import android.os.Looper
import androidx.annotation.DrawableRes
import androidx.car.app.AppManager
import androidx.car.app.CarContext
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
import be.capicharge.browser.FieldListener
import be.capicharge.browser.TextSink
import be.capicharge.browser.TextTarget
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
                connectTextInput()
            }

            override fun onDestroy(owner: LifecycleOwner) {
                main.removeCallbacks(checkSurface)
                host.tab.fieldListener = null
                graph.textInput.detach()
                host.detach()
            }
        })
    }

    /** Text from the car keyboard and the phone goes to this tab; page fields report to the broker (P4). */
    private fun connectTextInput() {
        val broker = graph.textInput
        val tab = host.tab
        broker.attach(object : TextSink {
            override fun load(url: String) = tab.load(url)
            override fun fillField(text: String) = tab.fillField(text)
        })
        tab.fieldListener = object : FieldListener {
            override fun onFieldFocused(field: TextTarget.WebField) = broker.onFieldFocused(field)
            override fun onFieldTapped(field: TextTarget.WebField) = broker.onFieldTapped(field)
            override fun onFieldBlurred() = broker.onFieldBlurred()
        }
        lifecycleScope.launch {
            broker.request.collect { target -> if (target != null && keyboard == null) showKeyboard(target) }
        }
    }

    private var keyboard: TextEntryScreen? = null

    private fun showKeyboard(target: TextTarget) {
        // The address starts empty: deleting a long URL key by key on the car keyboard is tedious.
        val initial = (target as? TextTarget.WebField)?.value.orEmpty()
        val screen = TextEntryScreen(carContext, target, graph.textInput, initial, graph.shortcuts.pins, onOpenSite = ::open)
        screen.lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onDestroy(owner: LifecycleOwner) {
                if (keyboard === screen) keyboard = null
            }
        })
        keyboard = screen
        screenManager.push(screen)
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

    override fun typeAddress() = graph.textInput.openAddressKeyboard()

    private fun iconAction(@DrawableRes icon: Int, onClick: () -> Unit) =
        Action.Builder()
            .setIcon(CarIcon.Builder(IconCompat.createWithResource(carContext, icon)).build())
            .setOnClickListener(onClick)
            .build()
}
