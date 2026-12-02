package be.capicharge

import android.app.Activity
import android.os.Bundle

/** Phone-side screen. The real UI lives on the car screen, see [be.capicharge.car]. */
class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
    }
}
