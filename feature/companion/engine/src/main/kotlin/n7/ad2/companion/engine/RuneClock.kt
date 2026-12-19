package n7.ad2.companion.engine

private const val EVERY = 120
private const val LAST_WATER = 240

/** The zero stays for a while, a jump to two minutes looks as if there was no rune. */
private const val ZERO_STAYS = 10
private const val FAR_KNOWN_FROM = 40
private const val HERO_SPEED = 350f
private const val MAX_WAY = 3500f

/** Closer than this the hero is at the rune. */
internal const val AT_RUNE = 1500f

/** The time of the next rune, or of the last one while its zero still stays. */
internal fun runeTime(clock: Int): Int = maxOf(EVERY, (clock - ZERO_STAYS) / EVERY * EVERY + EVERY)

internal fun isPowerRune(time: Int): Boolean = time > LAST_WATER

internal fun canReachRune(distance: Float, seconds: Int): Boolean = distance <= (HERO_SPEED * seconds).coerceIn(AT_RUNE, MAX_WAY)

/** @param hero place of the hero, null when it is not known */
internal fun runeTimer(clock: Int, hero: Point?, places: MapPlaces): RuneTimer? {
    if (clock < 0) return null
    val time = runeTime(clock)
    val seconds = maxOf(0, time - clock)
    if (!isPowerRune(time)) return RuneTimer(RuneTimer.Kind.WATER, seconds)
    val isFar = hero != null && seconds <= FAR_KNOWN_FROM && !canReachRune(places.distanceToRune(hero), seconds)
    return RuneTimer(RuneTimer.Kind.POWER, seconds, isFar)
}
