package be.capicharge.car

import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.Template
import androidx.car.app.model.MessageTemplate

/** Shown when Android Auto doesn't hand over a drawing surface (§8.6, P2.8). */
class NoSurfaceScreen(carContext: CarContext) : Screen(carContext) {
    override fun onGetTemplate(): Template =
        MessageTemplate.Builder(
            "Android Auto didn't give CapiCharge a screen to draw on. On your phone, open Android Auto " +
                "settings, tap Version 10 times, then turn on Developer settings → Unknown sources, and " +
                "reconnect.",
        )
            // setHeader needs Car API 7; we support 5.
            .apply { @Suppress("DEPRECATION") setTitle("Developer settings required") }
            .build()
}
