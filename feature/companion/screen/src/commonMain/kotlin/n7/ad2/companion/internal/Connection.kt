package n7.ad2.companion.internal

import n7.ad2.companion.engine.Link
import n7.ad2.companion.engine.LiveState

/** In the menu Dota writes every 15 seconds, after a minute without a word it is closed. */
private const val AROUND = 60_000L

/** For so long the player is told that Dota went silent in a match, then the match is over for the phone. */
private const val LOST_SHOWN = 300_000L

/**
 * Where the link with the computer stands.
 *
 * @property address where the phone listens now, "192.168.1.15:3000", null without a local network
 * @property isAddressKnown the phone has looked for its address, so null means that there is none
 * @property sentAddress the address that went into the file for Dota
 * @property setupStep the open step of connecting, null when nothing is being connected
 * @property isFileOld the player has taken the file, but Dota writes with another one
 * @property isReadyShown the first packet of this setup came and the player has not closed the "Ready" screen
 * @property silence milliseconds since the last packet, null when there was none
 * @property justPlayed number of the match that has just ended, null when its page was open already
 * @property untold numbers of the matches whose recordings are still being read
 * @property replay of the match whose page is open
 */
internal data class Connection(
    val hasPermission: Boolean = true,
    val isPermissionBlocked: Boolean = false,
    val address: String? = null,
    val isAddressKnown: Boolean = false,
    val sentAddress: String? = null,
    val isConnectedBefore: Boolean = false,
    val setupStep: CompanionState.Setup.Step? = null,
    val isFileOld: Boolean = false,
    val isReadyShown: Boolean = false,
    val silence: Long? = null,
    val justPlayed: String? = null,
    val untold: Set<String> = emptySet(),
    val replay: OpenReplay? = null,
)

internal fun companionState(connection: Connection, live: LiveState, matches: List<PlayedMatch>, reminders: Reminders, profile: ProfileState): CompanionState {
    val isInMatch = live.match != null && (live.link == Link.LIVE || live.link == Link.FADING)
    val isSettingUp = connection.setupStep != null
    val isDotaAround = connection.silence != null && connection.silence < AROUND
    val isLost = live.link == Link.LOST && connection.silence != null && connection.silence < LOST_SHOWN
    val isOffline = connection.address == null
    return when {
        connection.isReadyShown -> CompanionState.Ready(isDotaAround)
        isInMatch && !isSettingUp -> CompanionState.Live(live, reminders, matches.firstOrNull())
        !isSettingUp && !connection.isConnectedBefore -> CompanionState.Intro
        !connection.hasPermission -> CompanionState.Allow(connection.isPermissionBlocked)
        isOffline && !connection.isAddressKnown -> CompanionState.Loading
        // the played matches do not need a network, only connecting and a match that may come back do
        isOffline && (isSettingUp || isLost) -> CompanionState.NoNetwork
        connection.setupStep != null && connection.address != null -> CompanionState.Setup(connection.setupStep, connection.address, connection.isFileOld)
        isLost -> CompanionState.Lost
        else -> CompanionState.Home(
            matches,
            isAddressOld = !isOffline && !isDotaAround && connection.sentAddress != connection.address,
            isDotaAround,
            reminders,
            connection.justPlayed,
            connection.untold,
            connection.replay,
            isOffline,
            profile,
        )
    }
}
