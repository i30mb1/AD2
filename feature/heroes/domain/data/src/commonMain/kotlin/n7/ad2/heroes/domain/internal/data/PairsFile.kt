package n7.ad2.heroes.domain.internal.data

import kotlin.math.abs
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import n7.ad2.heroes.domain.internal.usecase.toEnum
import n7.ad2.heroes.domain.model.Counterpick
import n7.ad2.heroes.domain.model.Counterpicks
import n7.ad2.heroes.domain.model.Role

/** `pairs.json`, made by feature/companion/tools/build_matchups.py together with `matchups.json`: everybody against everybody, a pair is there once. */
@Serializable
internal class PairsFile(private val day: String, private val heroes: Map<String, HeroRow>) {

    /**
     * @property advantages over the heroes that stand after this one in the file, in tenths of a percent, null where the games are too few
     * @property doubtful those of them against whom the wins do not agree with the advantage: it is counted, but nobody is called strong
     */
    @Serializable
    class HeroRow(val roles: List<String>, val advantages: List<Int?>, val doubtful: List<String> = emptyList())

    private class Meeting(val enemy: String, val advantage: Int, isDoubtful: Boolean) {
        val isStrong = advantage >= LEAST && !isDoubtful
        val isWeak = advantage <= -LEAST && !isDoubtful
    }

    fun against(enemies: List<String>): Counterpicks {
        val places = heroes.keys.withIndex().associate { (place, name) -> name to place }
        val advised = (heroes - enemies.toSet()).mapNotNull { (name, row) ->
            val meetings = enemies.mapNotNull { enemy -> meet(name, enemy, places) }.sortedByDescending { it.advantage }
            val sum = meetings.sumOf { it.advantage }
            val strong = meetings.filter { it.isStrong }.map { it.enemy }
            if (sum <= 0 || strong.isEmpty()) return@mapNotNull null
            sum to Counterpick(name, heroArtUrl(name), row.roles.mapNotNull { it.toEnum<Role>() }.toSet(), strong, meetings.filter { it.isWeak }.map { it.enemy }.reversed())
        }
        return Counterpicks(day, advised.sortedByDescending { (sum, _) -> sum }.map { (_, hero) -> hero })
    }

    private fun meet(hero: String, enemy: String, places: Map<String, Int>): Meeting? {
        val between = (places[enemy] ?: return null) - places.getValue(hero)
        val isFirst = between > 0
        val row = heroes.getValue(if (isFirst) hero else enemy)
        val advantage = row.advantages[abs(between) - 1] ?: return null
        return Meeting(enemy, if (isFirst) advantage else -advantage, isDoubtful = (if (isFirst) enemy else hero) in row.doubtful)
    }
}

/** An advantage worth a word, the page of a hero has the same one. */
private const val LEAST = 10

internal fun parsePairs(text: String): PairsFile = Json.decodeFromString(text)
