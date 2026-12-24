package n7.ad2.games.internal.games.xo

import androidx.lifecycle.ViewModelStore
import com.google.common.truth.Truth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import n7.ad2.games.internal.data.MapSettings
import n7.ad2.games.internal.leaderboard.SettingsRecords
import n7.ad2.games.internal.progress.ProgressStore
import n7.ad2.games.leaderboard.LeaderboardSync
import n7.ad2.games.leaderboard.LocalPlayerProvider
import n7.ad2.games.room.GameMode
import n7.ad2.games.room.Player
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class, kotlinx.coroutines.DelicateCoroutinesApi::class)
internal class XoLeaveTest {

    private val settings = MapSettings("streak_SOLO" to 3)
    private val store = XoStore(settings)
    private val records = SettingsRecords(MapSettings())
    private val me = object : LocalPlayerProvider {
        override fun localPlayer() = Player("me", "Me")
    }

    // the bot never gets to its turn: the clock of the test stands
    @Before
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun solo() = XoViewModel(GameMode.SOLO, LeaderboardSync(records, GlobalScope), records, store, ProgressStore(MapSettings()), me)

    private fun XoViewModel.leave() = ViewModelStore().also { it.put("xo", this) }.clear()

    @Test
    fun `a started game left behind ends the streak against the bot`() {
        // who starts is random
        val game = generateSequence(::solo).first { it.state.value.myTurn }
        game.play(XoMove(board = 4, cell = 4))
        Truth.assertThat(store.streak(GameMode.SOLO).current).isEqualTo(3)

        game.leave()

        Truth.assertThat(store.streak(GameMode.SOLO).current).isEqualTo(0)
    }

    @Test
    fun `a game nobody has moved in may be left`() {
        solo().leave()

        Truth.assertThat(store.streak(GameMode.SOLO).current).isEqualTo(3)
    }
}
