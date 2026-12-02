package be.capicharge.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import be.capicharge.appGraph

/**
 * Debug builds only: open a URL in the car tab from adb, for testing before the car keyboard
 * exists (P4), e.g. the renderer-crash recovery of P2.6:
 *
 *     adb shell am broadcast -n be.capicharge/.debug.DebugLoadReceiver --es url chrome://crash
 */
class DebugLoadReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val url = intent.getStringExtra("url") ?: return
        context.appGraph.activeTab?.load(url)
    }
}
