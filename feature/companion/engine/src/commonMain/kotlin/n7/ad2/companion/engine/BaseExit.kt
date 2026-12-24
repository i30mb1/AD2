package n7.ad2.companion.engine

/** Knows the moment the hero walks out of the base; a teleport out of it is not such a moment. */
internal class BaseExit {

    private var isArmed = false

    /** @param distance from the hero to the own fountain */
    fun isLeaving(distance: Float): Boolean {
        if (distance <= BASE) isArmed = true else if (distance > TOO_LATE) isArmed = false
        return isArmed && distance > BASE
    }

    fun onCalled() {
        isArmed = false
    }

    companion object {
        const val BASE = 1500f
        private const val TOO_LATE = 3500f
    }
}
