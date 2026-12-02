package be.capicharge.browser

/**
 * Input from the car screen, already translated out of Car App Library types (§5.1): only the
 * `car` package knows about `androidx.car.app`. Coordinates are in surface pixels.
 */
sealed interface BrowserInput {
    data class Tap(val x: Float, val y: Float) : BrowserInput
    data class Scroll(val distanceX: Float, val distanceY: Float) : BrowserInput
    data class Fling(val velocityX: Float, val velocityY: Float) : BrowserInput
    data class Scale(val focusX: Float, val focusY: Float, val factor: Float) : BrowserInput
}
