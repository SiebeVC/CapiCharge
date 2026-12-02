package be.capicharge

import android.app.Application
import android.content.Context

class CapiChargeApp : Application() {
    val graph: AppGraph by lazy { AppGraph(this) }
}

/** The shared [AppGraph], from any context in this app. */
val Context.appGraph: AppGraph
    get() = (applicationContext as CapiChargeApp).graph
