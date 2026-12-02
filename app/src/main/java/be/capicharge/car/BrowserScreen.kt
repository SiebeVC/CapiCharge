package be.capicharge.car

import androidx.car.app.CarContext
import androidx.car.app.CarToast
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.Template
import androidx.car.app.navigation.model.NavigationTemplate

/**
 * The car screen. For now an empty navigation template: P2 draws the browser on the surface
 * behind it (BrowserHost) and adds the real actions.
 */
class BrowserScreen(carContext: CarContext) : Screen(carContext) {

    override fun onGetTemplate(): Template {
        // NavigationTemplate needs at least one action in its strip.
        val about = Action.Builder()
            .setTitle("CapiCharge")
            .setOnClickListener {
                CarToast.makeText(carContext, "Browser arrives in the next build", CarToast.LENGTH_SHORT).show()
            }
            .build()

        return NavigationTemplate.Builder()
            .setActionStrip(ActionStrip.Builder().addAction(about).build())
            .build()
    }
}
