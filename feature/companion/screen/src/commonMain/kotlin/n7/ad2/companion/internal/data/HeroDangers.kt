package n7.ad2.companion.internal.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import n7.ad2.companion.engine.Hero

/** Whom the heroes are weak against, the same as on their pages: `matchups.json` of the assets, the clearest enemy is the first. */
@Serializable
internal class HeroDangers(private val heroes: Map<String, Row>) {

    @Serializable
    class Row(val weak: List<EnemyRow>)

    @Serializable
    class EnemyRow(val hero: String)

    /** @return null when none of [enemies] is known to be good against [hero] */
    fun worst(hero: Hero, enemies: List<Hero>): Hero? = heroes[hero.name]?.weak?.firstNotNullOfOrNull { row -> enemies.firstOrNull { it.name == row.hero } }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun parse(matchups: String): HeroDangers = json.decodeFromString(matchups)
    }
}
