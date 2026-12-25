package n7.ad2.games.internal.party

import com.google.common.truth.Truth.assertThat
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import n7.ad2.games.api.Background
import n7.ad2.games.api.GamesParty
import n7.ad2.games.api.Lobby
import n7.ad2.games.api.NearbyPlayer
import n7.ad2.games.api.PartyState
import n7.ad2.games.api.Pick
import n7.ad2.games.api.Session
import n7.ad2.games.room.GameMode
import n7.ad2.games.room.Player
import n7.ad2.games.room.RoomState
import org.junit.Test

internal class HiddenPlayerTest {

    private val party = FakeParty()
    private val phone = FakePhone()

    private fun test(block: suspend TestScope.() -> Unit) = runTest {
        HiddenPlayer(party, phone, backgroundScope)
        runCurrent()
        block()
    }

    @Test
    fun `a glance at a message does not end the game`() = test {
        phone.isHidden.value = true
        advanceTimeBy(15.seconds)
        phone.isHidden.value = false
        advanceTimeBy(60.seconds)

        assertThat(party.left).isEqualTo(0)
        assertThat(phone.isWorking).isFalse()
    }

    @Test
    fun `a player who is gone for long says it to the others while the phone lets him`() = test {
        phone.isHidden.value = true
        runCurrent()
        assertThat(phone.isWorking).isTrue()

        advanceTimeBy(20.seconds)
        runCurrent()
        assertThat(party.left).isEqualTo(1)
        assertThat(phone.isWorking).isTrue()

        advanceTimeBy(5.seconds)
        assertThat(phone.isWorking).isFalse()
        assertThat(party.left).isEqualTo(1)
    }

    @Test
    fun `the second time is counted from the start`() = test {
        repeat(3) {
            phone.isHidden.value = true
            advanceTimeBy(15.seconds)
            phone.isHidden.value = false
            runCurrent()
        }
        assertThat(party.left).isEqualTo(0)

        phone.isHidden.value = true
        advanceTimeBy(25.seconds)
        assertThat(party.left).isEqualTo(1)
    }

    @Test
    fun `the phone that is in a hurry is obeyed at once`() = test {
        phone.isHidden.value = true
        runCurrent()
        phone.onTimeUp()
        assertThat(party.left).isEqualTo(1)
    }

    @Test
    fun `without the time to wait he leaves at once`() = test {
        phone.isKind = false
        phone.isHidden.value = true
        runCurrent()

        assertThat(party.left).isEqualTo(1)
    }

    @Test
    fun `alone there is nobody to tell`() = test {
        party.state.value = PartyState()
        phone.isHidden.value = true
        advanceTimeBy(60.seconds)

        assertThat(party.left).isEqualTo(0)
        assertThat(phone.asked).isEqualTo(0)
    }

    @Test
    fun `the work ends with the screen of the games too`() = runTest {
        val scope = CoroutineScope(coroutineContext + Job())
        HiddenPlayer(party, phone, scope)
        runCurrent()
        phone.isHidden.value = true
        runCurrent()

        scope.cancel()
        runCurrent()

        assertThat(phone.isWorking).isFalse()
    }

    @Test
    fun `the screen does not go dark while there are others in the room`() = runTest {
        party.state.value = PartyState()
        val scope = CoroutineScope(coroutineContext + Job())
        HiddenPlayer(party, phone, scope)
        runCurrent()
        assertThat(phone.isScreenKept).isFalse()

        party.state.value = PartyState(session = party.session)
        runCurrent()
        assertThat(phone.isScreenKept).isTrue()
        party.leave()
        runCurrent()
        assertThat(phone.isScreenKept).isFalse()

        party.state.value = PartyState(session = party.session)
        runCurrent()
        scope.cancel()
        runCurrent()
        assertThat(phone.isScreenKept).isFalse()
    }

    private class FakePhone : Background {
        override val isHidden = MutableStateFlow(false)
        var isKind = true
        var isWorking = false
        var asked = 0
        var onTimeUp = {}
        var isScreenKept = false

        override fun keepScreenOn(isOn: Boolean) {
            isScreenKept = isOn
        }

        override fun stay(onTimeUp: () -> Unit): (() -> Unit)? {
            asked++
            if (!isKind) return null
            this.onTimeUp = onTimeUp
            isWorking = true
            return { isWorking = false }
        }
    }

    private class FakeParty : GamesParty {
        private val players = listOf(Player("h", "Host"), Player("a", "Anna"))
        val session = Session(players, meId = "a", Lobby(), via = null)
        override val state = MutableStateFlow(PartyState(session = session))
        override val openGame: Flow<RoomState.Playing> = emptyFlow()
        var left = 0

        override fun leave() {
            left++
            state.value = PartyState()
        }

        override fun setVisible(visible: Boolean) = Unit
        override fun onPermissions(wifiDirect: Boolean, localNetwork: Boolean) = Unit
        override fun play(player: NearbyPlayer) = Unit
        override fun joinManual(address: String) = Unit
        override fun pick(gameId: String, mode: GameMode) = Unit
        override fun setReady(ready: Boolean) = Unit
        override fun start() = Unit
        override fun rematch(pick: Pick) = Unit
        override fun release() = Unit
    }
}
