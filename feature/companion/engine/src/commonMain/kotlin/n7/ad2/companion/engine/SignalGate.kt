package n7.ad2.companion.engine

/** Lets a signal out only when the player can look at the phone and not more than once in a minute. */
internal class SignalGate {

    private class Health(val at: Long, val percent: Int)

    private var health = emptyList<Health>()
    private var disabledAt: Long? = null
    private var gapAt: Long? = null
    private var pausedAt: Long? = null
    private var usedAt: Long? = null
    private var isAlive = false
    private var isSmoked = false
    private var isPaused = false

    /** @param isGap the packets came again after a silence, the first one is such too */
    fun update(hero: GsiHero, isGap: Boolean, isPaused: Boolean, now: Long) {
        if (isGap) gapAt = now
        if (isPaused || this.isPaused) pausedAt = now
        if (hero.isStunned || hero.isSilenced || hero.isHexed || hero.isDisarmed) disabledAt = now
        val old = health.lastOrNull { now - it.at > BUSY }
        health = listOfNotNull(old) + health.filter { now - it.at <= BUSY } + Health(now, hero.healthPercent)
        isAlive = hero.isAlive
        isSmoked = hero.isSmoked
        this.isPaused = isPaused
    }

    fun isOpen(now: Long): Boolean =
        isAlive && !isSmoked && !isPaused && !isHurt() && now.isPast(gapAt, AFTER_GAP) && now.isPast(pausedAt, AFTER_PAUSE) && now.isPast(usedAt, BETWEEN) &&
            disabledAt.let { it == null || now - it > BUSY }

    fun use(now: Long) {
        usedAt = now
    }

    private fun isHurt(): Boolean {
        var highest = 0
        return health.any {
            highest = maxOf(highest, it.percent)
            highest - it.percent >= HURT
        }
    }

    private fun Long.isPast(moment: Long?, wait: Long) = moment == null || this - moment >= wait

    private companion object {
        const val BUSY = 5_000L
        const val HURT = 10
        const val AFTER_GAP = 10_000L
        const val AFTER_PAUSE = 3_000L
        const val BETWEEN = 60_000L
    }
}
