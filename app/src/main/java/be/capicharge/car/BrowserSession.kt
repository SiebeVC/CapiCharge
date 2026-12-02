package be.capicharge.car

import android.content.Intent
import androidx.car.app.Screen
import androidx.car.app.Session

/** One connection to the car screen. Restoring tabs is added in P5.5. */
class BrowserSession : Session() {
    override fun onCreateScreen(intent: Intent): Screen = BrowserScreen(carContext)
}
