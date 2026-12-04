package be.capicharge.car

/**
 * Cleans the phone's GPS speed before [DrivingDetector] sees it (X.11). A parked phone's GPS
 * wanders: it reports a few km/h now and then, or a single spike. The car's own speed (wheel
 * sensors) doesn't, so this is only used for the GPS fallback.
 *
 * - A speed within its own reported error (`speedAccuracy`) counts as 0, as does any sample with a
 *   poor position fix (worse than [MAX_POSITION_ERROR_M]).
 * - The result is the median of the last [WINDOW] samples (about 5 s at one per second), so one
 *   glitch up or down doesn't count; a real drive keeps reporting speed and locks after about 3 s.
 *   The window starts as standing still, so a spike as the very first sample doesn't count either.
 */
class GpsSpeedFilter {
    private val recent = ArrayDeque<Float>()

    init {
        reset()
    }

    /**
     * A GPS sample: speed and its error in m/s, position error in m (null when the phone doesn't
     * say). Returns the speed to use, in km/h.
     */
    fun onSample(speedMs: Float, speedErrorMs: Float?, positionErrorM: Float?): Float {
        val trusted = when {
            positionErrorM != null && positionErrorM > MAX_POSITION_ERROR_M -> 0f
            speedErrorMs != null && speedMs <= speedErrorMs -> 0f
            else -> speedMs * 3.6f
        }
        recent.addLast(trusted)
        while (recent.size > WINDOW) recent.removeFirst()
        return recent.sorted()[recent.size / 2]
    }

    fun reset() {
        recent.clear()
        repeat(WINDOW) { recent.addLast(0f) }
    }

    companion object {
        const val WINDOW = 5
        const val MAX_POSITION_ERROR_M = 25f
    }
}
