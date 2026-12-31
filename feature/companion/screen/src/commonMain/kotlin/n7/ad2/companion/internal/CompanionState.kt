package n7.ad2.companion.internal

import kotlinx.serialization.Serializable
import n7.ad2.companion.engine.LiveState
import n7.ad2.companion.engine.MatchReplay
import n7.ad2.companion.engine.MatchStory
import n7.ad2.companion.engine.MatchSummary

/** Which screen of "My match" is open. Pages the player opens over it (settings, what to build) live in the screen itself. */
internal sealed interface CompanionState {

    /** Never connected: what it is and the button to connect. */
    data object Intro : CompanionState

    /** Android 17 asks for the local network; [isBlocked] - the system does not ask any more, only its settings help. */
    data class Allow(val isBlocked: Boolean) : CompanionState

    /** The phone is looking for its address, it takes a moment. */
    data object Loading : CompanionState

    /** The phone is in no local network while it is being connected or a match has gone silent. */
    data object NoNetwork : CompanionState

    /**
     * @property address what to open on the computer, "192.168.1.15:3000"
     * @property isFileOld Dota is running, but with another file
     */
    data class Setup(val step: Step, val address: String, val isFileOld: Boolean = false) : CompanionState {
        enum class Step { PAGE, FILE, DOTA }
    }

    /**
     * The first packet came.
     *
     * @property isDotaAround packets come from the menu of the game: the phone must not fall asleep however long the search lasts
     */
    data class Ready(val isDotaAround: Boolean) : CompanionState

    /**
     * The list of matches while there is no game.
     *
     * @property isAddressOld Dota sends to an address the phone does not have any more
     * @property isDotaAround the same as in [Ready]
     * @property justPlayed number of the match that has ended while the phone was watching: its page opens by itself, once
     * @property untold numbers of the matches whose recordings are still being read
     * @property replay of the match whose page is open
     * @property isOffline the phone is in no local network: the played matches can be read, nothing new will come
     * @property profile the statistics of the player from OpenDota, if the player wants them
     */
    data class Home(
        val matches: List<PlayedMatch>,
        val isAddressOld: Boolean,
        val isDotaAround: Boolean,
        val reminders: Reminders,
        val justPlayed: String? = null,
        val untold: Set<String> = emptySet(),
        val replay: OpenReplay? = null,
        val isOffline: Boolean = false,
        val profile: ProfileState = ProfileState.Asked(number = null),
    ) : CompanionState

    /** @property lastMatch the newest of the played matches: what it teaches is said again before the next one */
    data class Live(val live: LiveState, val reminders: Reminders, val lastMatch: PlayedMatch? = null) : CompanionState

    /** Dota went silent in the middle of a match. */
    data object Lost : CompanionState
}

/**
 * @property playedAt when the match was last seen, milliseconds
 * @property story what its recording says, null when there is none or nobody has read it yet
 */
@Serializable
internal data class PlayedMatch(val summary: MatchSummary, val playedAt: Long, val story: MatchStory? = null)

/** null [replay] - there is none, its recording is gone. */
internal data class OpenReplay(val matchId: String, val replay: MatchReplay?)

/**
 * What the player wants to be told.
 *
 * @property areKeysOn which buttons put a point into an ability: right only for the usual ones
 * @property isVoiceOn the signals are said aloud too: the microphone of the player may hear it, so only when it is asked for
 */
internal data class Reminders(
    val isRuneOn: Boolean = true,
    val isTeleportOn: Boolean = true,
    val areKeysOn: Boolean = true,
    val isVoiceOn: Boolean = false,
)
