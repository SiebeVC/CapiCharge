package be.capicharge.browser

import kotlinx.coroutines.flow.MutableStateFlow

/** Where the driving lock's speed comes from (X.11). */
enum class SpeedSource(val label: String) {
    CAR("the car"),
    PHONE("the phone's location"),
    TEST("adb (debug build)"),
}

/**
 * The optional driving lock's live state (X.11), shared by the car session that measures it, the
 * phone screen that shows where the speed comes from and the debug receiver. Not stored.
 */
class DrivingState {
    /** The car screen is covered because the car is moving. */
    val locked = MutableStateFlow(false)

    /** Where the last speed came from in this car session; null when none has arrived. */
    val source = MutableStateFlow<SpeedSource?>(null)

    /** Debug builds: a speed in km/h, as if from the car (`DebugLoadReceiver --ef speed`). */
    var testSpeed: ((Float) -> Unit)? = null
}

/** "15 seconds", "1 minute", "1 minute 30 seconds": the driving lock's unlock time in words (X.11). */
fun durationLabel(seconds: Int): String {
    val minutes = seconds / 60
    val rest = seconds % 60
    fun unit(n: Int, word: String) = "$n $word" + if (n == 1) "" else "s"
    return when {
        minutes == 0 -> unit(rest, "second")
        rest == 0 -> unit(minutes, "minute")
        else -> unit(minutes, "minute") + " " + unit(rest, "second")
    }
}
