package n7.ad2.companion.engine

import kotlinx.serialization.Serializable

/** Everything the phone shows at this moment. No texts here, only facts: the screens have the words. */
data class LiveState(
    val link: Link = Link.SILENT,
    val match: LiveMatch? = null,
    val signal: Signal? = null,
    val summary: MatchSummary? = null,
)

enum class Link {
    /** Nothing came yet. */
    SILENT,

    /** Dota is here: the menu, somebody else's game, a custom game, a finished match. */
    IDLE,

    /** A match of the player is on and the packets are fresh. */
    LIVE,

    /** No packet for 5 s in a match, the numbers are shown dim. */
    FADING,

    /** No packet for 20 s in a match. */
    LOST,
}

/** A match that is on, null in [LiveState] when there is none. */
data class LiveMatch(
    val phase: Phase,
    val hero: Hero?,
    /** Seconds on the clock of the game, negative before the horn; null while heroes are picked, the clock jumps there. */
    val clock: Int?,
    val isPaused: Boolean = false,
    val rune: RuneTimer? = null,
    val death: Death? = null,
    val plate: Plate? = null,
    /** What is worth building now, the best is the first; the goal of the plate may be among them. */
    val options: List<Item> = emptyList(),
    /** Valve names of everything the player has, in the stash and on the way too, and how many. */
    val owned: Map<String, Int> = emptyMap(),
    /** There is a free point and this is the place for it. */
    val skill: Skill? = null,
    /** Who plays against, empty while it is not known. */
    val enemies: List<Enemy> = emptyList(),
    /** Valve name of an item -> the enemy it is bought against more often than usual. */
    val against: Map<String, Hero> = emptyMap(),
    val craft: Craft? = null,
    val forgotten: Forgotten? = null,
)

/**
 * Something that is bought and lies at the base, or in the backpack while there is a free place.
 *
 * @property isRecipe it is the recipe of [item]
 */
data class Forgotten(val item: Item, val isInBackpack: Boolean, val isRecipe: Boolean = false)

/** The free item of the jungle: there is none, or a better tier is open for a long time. */
enum class Craft { FIRST, BETTER }

/**
 * @property unseen seconds since the enemy was on the map, 0 - is there now, null - has not been there yet
 * @property place only while the enemy is seen
 * @property ultimate seconds until it is there again, 0 - it has just come back, null - the player has not said that it was used
 * @property buyback seconds of its cooldown, null - it is not known to be on it: the gold of an enemy is never known
 */
data class Enemy(
    val hero: Hero,
    val unseen: Int?,
    val place: MapShare? = null,
    val isDead: Boolean = false,
    val ultimate: Int? = null,
    val buyback: Int? = null,
)

/** A place on the map, 0..1 from the left top corner. */
@Serializable
data class MapShare(val x: Float, val y: Float)

enum class Phase { PICK, START, PLAY }

/** @property isFar the hero will not make it in time, the timer is shown dim; always false for water runes */
data class RuneTimer(val kind: Kind, val seconds: Int, val isFar: Boolean = false) {
    enum class Kind { WATER, POWER }
}

/** @property isShort less than 40 s from the start: only the time and what to buy */
data class Death(val seconds: Int, val isShort: Boolean, val buyback: Buyback? = null)

enum class Buyback {
    /** The part on the plate can be bought and the buyback is still there. */
    STAYS,

    /** Buying the part on the plate eats the buyback. */
    SPENT,
}

/** The one plate at the bottom of the screen. */
sealed interface Plate {

    /** What to build next: the next part, or the whole item when the gold covers everything that is left. */
    data class Goal(
        val item: Item,
        val parts: List<Part>,
        /** The part the number and the name are about, an index in [parts]. */
        val next: Int,
        /** What is bought: [item] itself, a part of [parts], a smaller part inside it, or the recipe (null). */
        val buy: Item?,
        /** 0 - the gold is enough. */
        val missingGold: Int,
        /** Share of the price of [buy] that is already there, 0..1. */
        val progress: Float,
        /** Sold only in the secret shop and the hero is not at it: the plate is not golden. */
        val isSecretShop: Boolean = false,
        /** The gold is enough and there is nothing against buying right now: the golden plate. */
        val isReady: Boolean = false,
        /** One fight decides the match: [missingGold] and [isReady] count only the gold above the buyback. */
        val late: LateBuyback? = null,
    ) : Plate {
        /** Everything is paid for, the last things are on their way. */
        val isBought: Boolean get() = parts.isNotEmpty() && parts.all(Part::isOwned)
    }

    /** "What are you building?": the options to tap (none when there is no advice for the hero), [bought] is the part that made it unclear, null at the start of a match. */
    data class Question(val options: List<Item>, val bought: Item?) : Plate

    /** What to buy before the horn. */
    data class Start(val items: List<StartItem>, val cost: Int) : Plate

    /** All the places are taken by finished items: only the buyback is worth saving for. 0 - there is enough. */
    data class SaveForBuyback(val missingGold: Int) : Plate
}

/** Why one fight decides the match from now on. */
enum class LateGame { CLOCK, OWN_BARRACKS, ENEMY_BARRACKS }

/**
 * @property saving gold to put aside before anything is bought, 0 - the buyback is kept
 * @property cooldown seconds until the buyback is there again; while it is long, nothing is kept and the gold goes to items
 */
data class LateBuyback(val why: LateGame, val saving: Int, val cooldown: Int? = null)

data class StartItem(val item: Item, val count: Int, val isOwned: Boolean)

/** @property item null for the recipe; [isOwned] is the green tick */
data class Part(val item: Item?, val cost: Int, val isOwned: Boolean)

/** Takes the whole screen and shakes the phone once; [id] grows with every new one. */
sealed interface Signal {
    val id: Int

    /** @property heroX place of the hero on the map, 0..1 from the left; [heroY] 0..1 from the top */
    data class Rune(override val id: Int, val spot: RuneSpot, val seconds: Int, val heroX: Float, val heroY: Float) : Signal

    /** The hero left the base without a teleport scroll: a line on the main screen, not the whole screen. */
    data class NoTeleport(override val id: Int) : Signal
}

enum class RuneSpot { TOP, BOTTOM }

/**
 * An item the player picked by hand, to go on with it when the phone comes back to the same match.
 *
 * @property had how many of them there were at the moment of the pick
 */
data class PickedGoal(val matchId: String, val valve: String, val had: Int)

/** The match for the list. Grows while the match is on; [isFinished] when the game said who won. */
@Serializable
data class MatchSummary(
    val matchId: String,
    val heroValve: String,
    val isFinished: Boolean,
    /** null - the winner was not seen. */
    val isWin: Boolean?,
    val kills: Int,
    val deaths: Int,
    val assists: Int,
    val durationSeconds: Int,
    val goldPerMinute: Int,
    val lastHits: Int,
    /** Valve names of the six items of the hero. */
    val items: List<String>,
    /** The phone was there from the first minute and without long gaps. */
    val isComplete: Boolean,
)
