package be.capicharge.car

import android.content.Intent
import androidx.car.app.Screen
import androidx.car.app.Session
import be.capicharge.data.FakeStationRepository

/** One connection to the car's screen. */
class CapiChargeSession : Session() {
    override fun onCreateScreen(intent: Intent): Screen =
        StationListScreen(carContext, FakeStationRepository)
}
