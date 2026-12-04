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
