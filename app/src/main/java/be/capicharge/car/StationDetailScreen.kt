package be.capicharge.car

import android.content.Intent
import android.net.Uri
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.Header
import androidx.car.app.model.Pane
import androidx.car.app.model.PaneTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import be.capicharge.data.ChargingStation

/** Details for one station, with a button that hands off to the car's navigation app. */
class StationDetailScreen(
    carContext: CarContext,
    private val station: ChargingStation,
) : Screen(carContext) {

    override fun onGetTemplate(): Template {
        val navigate = Action.Builder()
            .setTitle("Navigate")
            .setOnClickListener {
                val uri = Uri.parse("geo:${station.latitude},${station.longitude}")
                carContext.startCarApp(Intent(CarContext.ACTION_NAVIGATE, uri))
            }
            .build()

        val pane = Pane.Builder()
            .addRow(Row.Builder().setTitle("Address").addText(station.address).build())
            .addRow(Row.Builder().setTitle("Max power").addText("${station.maxPowerKw} kW").build())
            .addRow(
                Row.Builder()
                    .setTitle("Available")
                    .addText("${station.availableConnectors} of ${station.totalConnectors} connectors")
                    .build()
            )
            .addAction(navigate)
            .build()

        val header = Header.Builder()
            .setTitle(station.name)
            .setStartHeaderAction(Action.BACK)
            .build()

        return PaneTemplate.Builder(pane)
            .setHeader(header)
            .build()
    }
}
