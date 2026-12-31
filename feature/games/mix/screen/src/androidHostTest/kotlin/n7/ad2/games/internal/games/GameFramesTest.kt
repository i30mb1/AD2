package n7.ad2.games.internal.games

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Composer
import androidx.compose.runtime.CompositionTracer
import androidx.compose.runtime.InternalComposeTracingApi
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.games.api.Games
import n7.ad2.games.internal.GamesViewModel
import n7.ad2.games.internal.data.MapSettings
import n7.ad2.games.internal.games.guess.GuessStore
import n7.ad2.games.internal.games.invoker.InvokerRun
import n7.ad2.games.internal.games.invoker.InvokerViewModel
import n7.ad2.games.internal.games.invoker.compose.InvokerActions
import n7.ad2.games.internal.games.invoker.compose.InvokerScreen
import n7.ad2.games.internal.games.invoker.spellQueue
import n7.ad2.games.internal.games.mid.LaneSim
import n7.ad2.games.internal.games.mid.MidViewModel
import n7.ad2.games.internal.games.mid.compose.MidActions
import n7.ad2.games.internal.games.mid.compose.MidScreen
import n7.ad2.games.internal.games.mid.midSample
import n7.ad2.games.internal.games.show.DailyStore
import n7.ad2.games.internal.games.show.ShowViewModel
import n7.ad2.games.internal.games.show.compose.ShowActions
import n7.ad2.games.internal.games.show.compose.ShowScreen
import n7.ad2.games.internal.games.show.showSample
import n7.ad2.games.internal.leaderboard.SettingsRecords
import n7.ad2.games.internal.progress.ProgressStore
import n7.ad2.games.leaderboard.LocalPlayerProvider
import n7.ad2.games.room.GameMode
import n7.ad2.games.room.Player
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The time of a game goes every frame: it moves the picture, it does not build the screen anew. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GameFramesTest {

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private var time = 0L
    private val openPart = mutableFloatStateOf(0f)

    @Test
    fun `the fuse of the show burns without building the question anew`() = cheapFrames(from = 5_000) {
        ShowScreen(showSample(), ShowActions(), online = true, clock = { time })
    }

    @Test
    fun `the wait for the next question does not build the show anew`() = cheapFrames(from = 0) {
        ShowScreen(showSample(ShowViewModel.State.Phase.INTRO).copy(question = null, bet = false, introEndsAt = 1_600), ShowActions(), online = true, clock = { time })
    }

    @Test
    fun `the creeps walk without building the lane anew`() = cheapFrames(from = 2_100) {
        MidScreen(midSample(MidViewModel.State.Phase.PLAYING), LaneSim(seed = 4), elapsedMs = { time }, countdown = { 0 }, actions = MidActions())
    }

    @Test
    fun `a swing in the lane does not build the lane anew`() = cheapFrames(from = 11_700) {
        MidScreen(midSample(MidViewModel.State.Phase.PLAYING), LaneSim(seed = 4), elapsedMs = { time }, countdown = { 0 }, actions = MidActions())
    }

    @Test
    fun `the minute of the invoker goes without building the screen anew`() = cheapFrames(from = 22_000) {
        InvokerScreen(InvokerViewModel.State.start(GameMode.SOLO, InvokerRun(spellQueue(3)), rivals = emptyList()), elapsedMs = { time }, countdown = { 0 }, actions = InvokerActions())
    }

    @Test
    fun `the menu slides away without building the list of the games anew`() {
        val me = object : LocalPlayerProvider {
            override fun localPlayer() = Player("me", "Me")
        }
        // no play over the network
        val viewModel = GamesViewModel(SettingsRecords(MapSettings()), me, DailyStore(MapSettings()), GuessStore(MapSettings()), ProgressStore(MapSettings()), createParty = null)

        cheapFrames(from = 0) { Games(viewModel, openPart = { openPart.floatValue }, onGame = { _, _ -> }, onDaily = {}) }

        assertThat((viewModel.state.value as GamesViewModel.State.Data).party).isNull()
    }

    @OptIn(InternalComposeTracingApi::class)
    private fun cheapFrames(from: Long, screen: @Composable () -> Unit) {
        time = from
        compose.mainClock.autoAdvance = false
        compose.setContent { AppTheme(isDarkTheme = true) { screen() } }
        // the parts that come in by a fade are in their places
        compose.mainClock.advanceTimeBy(2_000)

        val composed = mutableListOf<String>()
        Composer.setTracer(object : CompositionTracer {
            override fun traceEventStart(key: Int, dirty1: Int, dirty2: Int, info: String) {
                if (info.startsWith("n7.")) composed += info.substringBefore(" (").substringAfterLast('.')
            }

            override fun traceEventEnd() = Unit
            override fun isTraceInProgress() = true
        })
        try {
            repeat(FRAMES) {
                time += FRAME_MS
                openPart.floatValue = (it + 1f) / FRAMES
                compose.mainClock.advanceTimeByFrame()
            }
        } finally {
            Composer.setTracer(null)
        }

        val often = composed.groupingBy { it }.eachCount().filterValues { it > FRAMES / 5 }
        assertWithMessage("$FRAMES frames, ${composed.size} parts, built too often").that(often).isEmpty()
    }
}

private const val FRAMES = 30
private const val FRAME_MS = 16L
