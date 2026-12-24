package n7.ad2.hero.page.internal.matchups

import n7.ad2.heroes.domain.model.Matchup
import n7.ad2.heroes.domain.model.Matchups
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

/** Whom the hero is strong and weak against. [winrate] is how often it wins at all, [day] when the numbers were collected. */
data class VOMatchups(val day: LocalDate, val winrate: String, val strong: List<VOMatchup>, val weak: List<VOMatchup>)

/** [advantage] is how much more or less often than expected the hero wins against [heroName], [winrate] is how often in all. */
data class VOMatchup(val heroName: String, val imageUrl: String, val advantage: String, val winrate: String)

fun Matchups.toVOMatchups() = VOMatchups(day, percent(winrate), strong.map(Matchup::toVOMatchup), weak.map(Matchup::toVOMatchup))

private fun Matchup.toVOMatchup() = VOMatchup(heroName, avatarUrl, (if (advantage > 0) "+" else "\u2212") + percent(abs(advantage)), percent(winrate))

private fun percent(value: Double) = "${value.roundToInt()}%"
