package n7.ad2.companion.engine

/**
 * What the last matches have in common.
 *
 * @property matches how many of them were counted
 * @property deaths how many times the hero died in them
 * @property causes how many deaths had it, the most frequent is the first; one death may have several, or none
 * @property onRadiant where the hero died while playing for Radiant
 * @property onDire ... and for Dire: the same place means another thing there
 */
data class Habits(val matches: Int, val deaths: Int, val causes: List<Pair<DeathCause, Int>>, val onRadiant: List<MapShare>, val onDire: List<MapShare>)

/**
 * @param matches the newest is the first; Turbo and those the phone did not see to the end do not count
 * @return null when nothing is really repeated
 */
fun habits(matches: List<Pair<MatchSummary, MatchStory?>>): Habits? {
    val stories = matches.mapNotNull { (summary, story) -> story?.takeIf { it.isWholeIn(summary) && !it.isTurbo } }.take(MOST)
    if (stories.size < LEAST) return null
    val deaths = stories.flatMap(MatchStory::deaths)
    val causes = deaths.flatMap(StoryDeath::causes).groupingBy { it }.eachCount().toList().sortedWith(compareBy({ -it.second }, { it.first }))
    val (cause, times) = causes.firstOrNull() ?: return null
    // one bad match is not a habit, and neither is what comes once in a while
    val isRepeated = stories.count { story -> story.deaths.any { cause in it.causes } } >= LEAST && times * RARE >= deaths.size
    if (!isRepeated) return null
    val (radiant, dire) = stories.partition(MatchStory::isRadiant).toList().map { side -> side.flatMap(MatchStory::deaths).mapNotNull(StoryDeath::place) }
    return Habits(stories.size, deaths.size, causes, radiant, dire)
}

/** Matches to look at, and matches with the same cause. */
private const val LEAST = 3
private const val MOST = 10

/** Less than one death of so many. */
private const val RARE = 5
