package n7.ad2.heroes.domain.internal.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import n7.ad2.heroes.domain.model.Matchup
import n7.ad2.heroes.domain.model.Matchups

/** `matchups.json`, made by feature/companion/tools/build_matchups.py. The heroes go by the names of the app. */
@Serializable
internal class MatchupsFile(private val day: String, private val heroes: Map<String, HeroRow>) {

    @Serializable
    class HeroRow(val winrate: Double, val strong: List<EnemyRow>, val weak: List<EnemyRow>)

    @Serializable
    class EnemyRow(val hero: String, val advantage: Double, val winrate: Double) {
        fun toMatchup() = Matchup(hero, heroArtUrl(hero), advantage, winrate)
    }

    fun of(heroName: String): Matchups? = heroes[heroName]?.let { row ->
        Matchups(day, row.winrate, row.strong.map(EnemyRow::toMatchup), row.weak.map(EnemyRow::toMatchup))
    }
}

internal fun parseMatchups(text: String): MatchupsFile = Json.decodeFromString(text)

/** The folder of a hero in the assets, "Anti-Mage" -> "anti-mage". */
internal fun assetKey(heroName: String): String = heroName.lowercase().replace(" ", "_")

/** The wide picture of a hero among the files of the app. */
fun heroArtUrl(heroName: String): String = "file:///android_asset/heroes/${assetKey(heroName)}/full.webp"
