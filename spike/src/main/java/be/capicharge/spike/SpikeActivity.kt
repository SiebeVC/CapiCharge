package be.capicharge.spike

import android.app.Activity
import android.os.Bundle
import android.view.Gravity
import android.widget.TextView

/** Phone-side placeholder so the spike shows up in the app drawer. The real test runs on the car screen. */
class SpikeActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(
            TextView(this).apply {
                text = "CapiCharge Spike is installed.\n\nOpen it from Android Auto on the car screen."
                textSize = 20f
                gravity = Gravity.CENTER
                setPadding(48, 48, 48, 48)
            }
        )
    }
}
