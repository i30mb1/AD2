package n7.ad2.companion.engine

/** Tells a real death from the few seconds of Aegis and Wraith King: it is on the score and lasts longer than one packet. */
internal class DeathWatch {

    private var deathsAlive: Int? = null
    private var packets = 0
    private var firstSeconds = 0

    fun update(hero: GsiHero, deaths: Int): Death? {
        if (hero.isAlive) {
            deathsAlive = deaths
            packets = 0
            firstSeconds = 0
            return null
        }
        packets++
        if (firstSeconds == 0) firstSeconds = hero.respawnSeconds
        if (packets < 2 || deaths <= (deathsAlive ?: 0)) return null
        return Death(hero.respawnSeconds, isShort = firstSeconds < LONG)
    }

    private companion object {
        const val LONG = 40
    }
}
