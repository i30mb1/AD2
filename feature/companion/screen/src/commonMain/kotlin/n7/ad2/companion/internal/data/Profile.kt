package n7.ad2.companion.internal.data

import kotlinx.serialization.Serializable

/**
 * How the player plays, without turbo and events. Neither the name nor the number of the player is here: it stays on the disk.
 *
 * @property rank the medal and its stars, "53" is three stars of the fifth one; null - the player has none
 * @property place among the best of the region, only the last medal has it
 * @property matches the newest first
 * @property heroes the most played first
 */
@Serializable
internal data class Profile(
    val rank: Int?,
    val place: Int?,
    val wins: Int,
    val losses: Int,
    val matches: List<ProfileMatch>,
    val heroes: List<ProfileHero>,
) {
    val games: Int get() = wins + losses

    companion object {
        /** What is known of somebody who hides the matches. */
        val EMPTY = Profile(rank = null, place = null, wins = 0, losses = 0, matches = emptyList(), heroes = emptyList())
    }
}

/**
 * @property hero its number in the game
 * @property startedAt milliseconds
 */
@Serializable
internal data class ProfileMatch(
    val id: Long,
    val hero: Int,
    val isWin: Boolean,
    val kills: Int,
    val deaths: Int,
    val assists: Int,
    val seconds: Int,
    val startedAt: Long,
)

@Serializable
internal data class ProfileHero(val id: Int, val games: Int, val wins: Int)

/** The number of a Dota account as the game shows it to friends, null when [text] is something else. */
internal fun accountNumber(text: String?): String? = text?.trim()?.toUIntOrNull()?.takeIf { it > 0u }?.toString()
