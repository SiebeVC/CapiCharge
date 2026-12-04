package be.capicharge.car

/**
 * Decides from speed samples whether the car is driving (X.11, ADR-7). Plain Kotlin, so the JVM
 * tests cover it.
 *
 * - At [MOVING_KMH] or faster: driving, at once.
 * - At [STILL_KMH] or slower for [stopAfterMs] in a row (the user's choice, 10 s to 2 min): parked.
 *   With the default 15 s, a red light or a short queue doesn't unlock; parking or charging does.
 * - In between (crawling in traffic, GPS jitter while parked): the state stays as it is.
 *
 * No samples (a tunnel without the car's speed) keeps the state too: the lock never lifts because
 * the speed went missing.
 */
class DrivingDetector(var stopAfterMs: Long = STOP_AFTER_MS) {
    var driving = false
        private set

    /** Since when the car has been standing still, while [driving]. */
    private var stillSince: Long? = null

    /** A speed sample at [at] (ms). Returns true when [driving] changed. */
    fun onSpeed(kmh: Float, at: Long): Boolean {
        when {
            kmh >= MOVING_KMH -> {
                stillSince = null
                return change(true)
            }
            kmh <= STILL_KMH -> if (stillSince == null) stillSince = at
            else -> stillSince = null
        }
        return tick(at)
    }

    /** Lets time pass without a new sample (the car may only report changes). Returns true when [driving] changed. */
    fun tick(now: Long): Boolean {
        val since = stillSince ?: return false
        return if (driving && now - since >= stopAfterMs) change(false) else false
    }

    fun reset() {
        driving = false
        stillSince = null
    }

    private fun change(to: Boolean): Boolean {
        if (driving == to) return false
        driving = to
        if (!to) stillSince = null
        return true
    }

    companion object {
        const val MOVING_KMH = 10f
        const val STILL_KMH = 3f
        const val STOP_AFTER_MS = 15_000L
    }
}
