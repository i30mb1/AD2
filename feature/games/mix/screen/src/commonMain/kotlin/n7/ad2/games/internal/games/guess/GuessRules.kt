package n7.ad2.games.internal.games.guess

import androidx.compose.runtime.Immutable
import kotlinx.datetime.LocalDate
import n7.ad2.games.internal.compose.points
import n7.ad2.games.internal.games.show.DailyPlan
import n7.ad2.heroes.domain.model.AttackType
import n7.ad2.heroes.domain.model.HeroAttribute
import n7.ad2.heroes.domain.model.Role

/** What the game compares of a hero, from the data of the current patch. */
@Immutable
internal data class GuessHero(
    val name: String,
    val imageUrl: String,
    val attribute: HeroAttribute,
    val attackType: AttackType,
    val complexity: Int,
    val roles: Set<Role>,
    val attackRange: Int,
)

/** How a cell of a try is like the hidden hero: the hidden one has more - [HIGHER], or less - [LOWER]. [square] stands for it in a chat. */
internal enum class GuessMark(val square: String) {
    RIGHT("🟩"),
    PARTLY("🟨"),
    WRONG("🟥"),
    HIGHER("🔼"),
    LOWER("🔽"),
}

/**
 * The cells of a try in the order they stand in the table. Over the 128 heroes a player who remembers all of it names the
 * hero in 4.5 tries; without the range it takes 5.5, and with the speed and the armor only 2.7, but nobody knows them by heart.
 */
internal enum class GuessColumn(val mark: (named: GuessHero, hidden: GuessHero) -> GuessMark) {
    ATTRIBUTE({ named, hidden -> same(named.attribute == hidden.attribute) }),
    ATTACK({ named, hidden -> same(named.attackType == hidden.attackType) }),
    COMPLEXITY({ named, hidden -> arrow(named.complexity, hidden.complexity) }),
    ROLES({ named, hidden -> if (named.roles != hidden.roles && named.roles.any { it in hidden.roles }) GuessMark.PARTLY else same(named.roles == hidden.roles) }),
    RANGE({ named, hidden -> arrow(named.attackRange, hidden.attackRange) }),
}

private fun same(isSame: Boolean) = if (isSame) GuessMark.RIGHT else GuessMark.WRONG

private fun arrow(named: Int, hidden: Int) = when {
    hidden > named -> GuessMark.HIGHER
    hidden < named -> GuessMark.LOWER
    else -> GuessMark.RIGHT
}

/** A hero the player has named: a mark for every [GuessColumn]. */
@Immutable
internal data class GuessTry(val hero: GuessHero, val marks: List<GuessMark>)

internal fun GuessHero.comparedTo(hidden: GuessHero) = GuessTry(this, GuessColumn.entries.map { it.mark(this, hidden) })

/** The hero of the day: the same one for everybody. */
internal object GuessPlan {
    const val TRIES = 8
    private const val POINTS_A_TRY = 100

    /**
     * Frozen, shuffled once: a hero added, taken away or moved here changes the past days and makes them differ
     * from the ones of an older version. A new hero of the app can be named, but is not hidden.
     */
    val heroes: List<String> = listOf(
        "Outworld Destroyer", "Necrophos", "Crystal Maiden", "Leshrac", "Morphling", "Gyrocopter", "Earth Spirit", "Lion", "Dark Seer", "Meepo", "Keeper of the Light",
        "Invoker", "Juggernaut", "Puck", "Slardar", "Disruptor", "Shadow Fiend", "Phoenix", "Wraith King", "Pugna", "Pudge", "Beastmaster", "Elder Titan", "Bristleback",
        "Marci", "Spirit Breaker", "Phantom Assassin", "Skywrath Mage", "Nyx Assassin", "Broodmother", "Void Spirit", "Arc Warden", "Lich", "Brewmaster", "Abaddon",
        "Terrorblade", "Lone Druid", "Techies", "Axe", "Jakiro", "Luna", "Legion Commander", "Bloodseeker", "Phantom Lancer", "Rubick", "Sniper", "Chen", "Pangolier",
        "Silencer", "Riki", "Dark Willow", "Medusa", "Storm Spirit", "Night Stalker", "Bex & Bogg", "Largo", "Tinker", "Io", "Lina", "Queen of Pain", "Slark", "Viper",
        "Anti-Mage", "Drow Ranger", "Magnus", "Dragon Knight", "Shadow Demon", "Spectre", "Bounty Hunter", "Weaver", "Mars", "Ursa", "Primal Beast", "Omniknight",
        "Templar Assassin", "Undying", "Faceless Void", "Enigma", "Ringmaster", "Tusk", "Bane", "Death Prophet", "Sand King", "Grimstroke", "Ogre Magi",
        "Ancient Apparition", "Sven", "Timbersaw", "Kunkka", "Doom", "Dawnbreaker", "Lifestealer", "Underlord", "Zeus", "Clockwerk", "Troll Warlord", "Mirana",
        "Venomancer", "Clinkz", "Naga Siren", "Windranger", "Tidehunter", "Huskar", "Earthshaker", "Vengeful Spirit", "Monkey King", "Muerta", "Kez", "Visage",
        "Winter Wyvern", "Centaur Warrunner", "Chaos Knight", "Snapfire", "Tiny", "Dazzle", "Hoodwink", "Oracle", "Batrider", "Witch Doctor", "Ember Spirit", "Lycan",
        "Alchemist", "Razor", "Treant Protector", "Warlock", "Shadow Shaman", "Enchantress", "Nature's Prophet",
    )

    /** The step of the seed and the number of the heroes have no common divisor: all of them come before anyone comes again */
    fun hero(date: LocalDate): String = heroes[DailyPlan.seed(date).mod(heroes.size)]

    /** 800 for the first try, 100 for the last one */
    fun points(tries: Int, isSolved: Boolean): Int = if (isSolved) (TRIES + 1 - tries) * POINTS_A_TRY else 0
}

/** The heroes named on a day by their names, the last one is the latest. */
internal data class GuessDay(val date: LocalDate, val tries: List<String> = emptyList()) {
    val isSolved: Boolean get() = tries.lastOrNull() == GuessPlan.hero(date)
    val isOver: Boolean get() = isSolved || tries.size >= GuessPlan.TRIES
}

/** The result for a chat: how many tries, the points and a line of squares per try, without the names. */
internal fun guessShareText(title: String, tries: List<GuessTry>, isSolved: Boolean): String {
    val count = if (isSolved) "${tries.size}" else "X"
    val squares = tries.joinToString("\n") { row -> row.marks.joinToString("") { it.square } }
    return "$title\n$count/${GuessPlan.TRIES} · ${points(GuessPlan.points(tries.size, isSolved))}\n$squares"
}

/** The heroes with [query] in the name, the signs in it may be left out: "antimage". Those that start with it go first. */
internal fun <T> suggestions(query: String, heroes: List<T>, name: (T) -> String): List<T> {
    val typed = query.letters()
    if (typed.isEmpty()) return emptyList()
    return heroes.filter { typed in name(it).letters() }.sortedByDescending { name(it).letters().startsWith(typed) }
}

private fun String.letters() = lowercase().filter(Char::isLetterOrDigit)
