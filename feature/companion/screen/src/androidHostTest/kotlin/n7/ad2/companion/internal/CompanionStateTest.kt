package n7.ad2.companion.internal

import com.google.common.truth.Truth
import n7.ad2.companion.engine.Link
import n7.ad2.companion.engine.LiveMatch
import n7.ad2.companion.engine.LiveState
import n7.ad2.companion.engine.MatchSummary
import n7.ad2.companion.engine.Phase
import n7.ad2.companion.internal.CompanionState.Setup.Step
import org.junit.Test

internal class CompanionStateTest {

    private val match = LiveState(link = Link.LIVE, match = LiveMatch(Phase.PLAY, hero = null, clock = 60))
    private val idle = LiveState(link = Link.IDLE)
    private val connected = Connection(address = "192.168.1.15:3000", sentAddress = "192.168.1.15:3000", isConnectedBefore = true)

    private fun state(connection: Connection, live: LiveState = LiveState()) = companionState(connection, live, matches = emptyList(), reminders = Reminders(), profile = ProfileState.Asked(null))

    private fun home(isAddressOld: Boolean, isDotaAround: Boolean) = CompanionState.Home(emptyList(), isAddressOld, isDotaAround, Reminders())

    @Test
    fun `a newcomer sees what it is, even without permission or network`() {
        Truth.assertThat(state(Connection(hasPermission = false))).isEqualTo(CompanionState.Intro)
    }

    @Test
    fun `permission comes first, then the network, then the address`() {
        val setup = Connection(setupStep = Step.PAGE)
        Truth.assertThat(state(setup.copy(hasPermission = false))).isEqualTo(CompanionState.Allow(isBlocked = false))
        Truth.assertThat(state(setup.copy(hasPermission = false, isPermissionBlocked = true))).isEqualTo(CompanionState.Allow(isBlocked = true))
        Truth.assertThat(state(setup)).isEqualTo(CompanionState.Loading)
        Truth.assertThat(state(setup.copy(isAddressKnown = true))).isEqualTo(CompanionState.NoNetwork)
        Truth.assertThat(state(setup.copy(address = "192.168.1.15:3000"))).isEqualTo(CompanionState.Setup(Step.PAGE, "192.168.1.15:3000"))
    }

    @Test
    fun `the first packet of a setup is celebrated before the match takes over`() {
        val ready = connected.copy(setupStep = Step.DOTA, isReadyShown = true)
        Truth.assertThat(state(ready, idle)).isEqualTo(CompanionState.Ready(isDotaAround = false))
        Truth.assertThat(state(ready.copy(silence = 14_000), idle)).isEqualTo(CompanionState.Ready(isDotaAround = true))
        Truth.assertThat(state(ready, match)).isEqualTo(CompanionState.Ready(isDotaAround = false))
        Truth.assertThat(state(connected, match)).isEqualTo(CompanionState.Live(match, Reminders()))
    }

    @Test
    fun `a match knows the one before it`() {
        val matches = listOf("2", "1").map { PlayedMatch(MatchSummary(it, "npc_dota_hero_axe", isFinished = true, isWin = true, 1, 2, 3, 2400, 500, 200, emptyList(), isComplete = true), it.toLong()) }
        val state = companionState(connected, match, matches, Reminders(), ProfileState.Asked(null)) as CompanionState.Live
        Truth.assertThat(state.lastMatch?.summary?.matchId).isEqualTo("2")
    }

    @Test
    fun `a match that is on wins over everything else`() {
        Truth.assertThat(state(connected.copy(address = null), match)).isInstanceOf(CompanionState.Live::class.java)
        Truth.assertThat(state(connected, match.copy(link = Link.FADING))).isInstanceOf(CompanionState.Live::class.java)
    }

    @Test
    fun `silence in a match is told, but connecting again leaves that screen`() {
        val lost = match.copy(link = Link.LOST)
        val connected = connected.copy(silence = 20_000)
        Truth.assertThat(state(connected, lost)).isEqualTo(CompanionState.Lost)
        Truth.assertThat(state(connected.copy(setupStep = Step.PAGE), lost)).isInstanceOf(CompanionState.Setup::class.java)
        Truth.assertThat(state(connected.copy(address = null, isAddressKnown = true), lost)).isEqualTo(CompanionState.NoNetwork)
        Truth.assertThat(state(connected.copy(silence = 300_000), lost)).isInstanceOf(CompanionState.Home::class.java)
    }

    @Test
    fun `without a network the played matches stay, only a new setup or a lost match needs it`() {
        val offline = connected.copy(address = null, isAddressKnown = true)
        Truth.assertThat(state(offline, idle)).isEqualTo(CompanionState.Home(emptyList(), isAddressOld = false, isDotaAround = false, Reminders(), isOffline = true))
        Truth.assertThat(state(offline.copy(setupStep = Step.PAGE), idle)).isEqualTo(CompanionState.NoNetwork)
        Truth.assertThat(state(offline.copy(silence = 20_000), match.copy(link = Link.LOST))).isEqualTo(CompanionState.NoNetwork)
        // the address is being looked for: a moment of nothing rather than a flash of the warning
        Truth.assertThat(state(connected.copy(address = null), idle)).isEqualTo(CompanionState.Loading)
    }

    @Test
    fun `home knows when Dota sends to the old address`() {
        Truth.assertThat(state(connected.copy(silence = 15_000), idle)).isEqualTo(home(isAddressOld = false, isDotaAround = true))
        Truth.assertThat(state(connected.copy(address = "192.168.1.16:3000"))).isEqualTo(home(isAddressOld = true, isDotaAround = false))
    }

    @Test
    fun `packets that come prove the address is fine`() {
        Truth.assertThat(state(connected.copy(address = "10.0.0.5:3000", silence = 59_999), idle)).isEqualTo(home(isAddressOld = false, isDotaAround = true))
        Truth.assertThat(state(connected.copy(address = "10.0.0.5:3000", silence = 60_000), idle)).isEqualTo(home(isAddressOld = true, isDotaAround = false))
    }
}
