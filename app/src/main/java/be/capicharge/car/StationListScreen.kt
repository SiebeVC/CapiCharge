package be.capicharge.car

import android.text.SpannableString
import android.text.Spanned
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.CarLocation
import androidx.car.app.model.Distance
import androidx.car.app.model.DistanceSpan
import androidx.car.app.model.ItemList
import androidx.car.app.model.Metadata
import androidx.car.app.model.Place
import androidx.car.app.model.PlaceListMapTemplate
import androidx.car.app.model.PlaceMarker
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import be.capicharge.data.ChargingStation
import be.capicharge.data.StationRepository

/** Home screen: nearby charging stations on a map with a list beside it. */
class StationListScreen(
    carContext: CarContext,
    private val repository: StationRepository,
) : Screen(carContext) {

    override fun onGetTemplate(): Template {
        val list = ItemList.Builder()
            .setNoItemsMessage("No charging stations nearby")
        repository.nearbyStations().forEach { list.addItem(row(it)) }

        return PlaceListMapTemplate.Builder()
            .setTitle("Nearby chargers")
            .setHeaderAction(Action.APP_ICON)
            .setItemList(list.build())
            .build()
    }

    private fun row(station: ChargingStation): Row {
        // PlaceListMapTemplate requires a distance in each row.
        val details = SpannableString("  · ${station.maxPowerKw} kW · " +
            "${station.availableConnectors}/${station.totalConnectors} free")
        details.setSpan(
            DistanceSpan.create(Distance.create(station.distanceKm, Distance.UNIT_KILOMETERS)),
            0, 1, Spanned.SPAN_INCLUSIVE_INCLUSIVE,
        )

        val place = Place.Builder(CarLocation.create(station.latitude, station.longitude))
            .setMarker(PlaceMarker.Builder().build())
            .build()

        return Row.Builder()
            .setTitle(station.name)
            .addText(details)
            .setMetadata(Metadata.Builder().setPlace(place).build())
            .setOnClickListener {
                screenManager.push(StationDetailScreen(carContext, station))
            }
            .build()
    }
}
