package n7.ad2.games.internal.compose

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import kotlinx.datetime.LocalDate
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.games.internal.GamesViewModel
import n7.ad2.games.internal.games.show.ShowViewModel
import n7.ad2.games.internal.games.show.compose.ShowActions
import n7.ad2.games.internal.games.show.compose.ShowScreen
import n7.ad2.games.internal.games.show.showSample
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The iPhone has no play over the network: the challenge of the day does not promise the players nearby. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DailyAloneTest {

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `the card speaks of the players nearby only with the network`() {
        card(online = true)
        nearby(1)
    }

    @Test
    fun `the card without the network does not`() {
        card(online = false)
        nearby(0)
    }

    @Test
    fun `the result speaks of the players nearby only with the network`() {
        result(online = true)
        nearby(1)
    }

    @Test
    fun `the result without the network does not`() {
        result(online = false)
        nearby(0)
    }

    private fun card(online: Boolean) = compose.setContent {
        AppTheme(isDarkTheme = true) { DailyCard(GamesViewModel.DailyCard(LocalDate(2026, 12, 25), result = null, streak = 0), online, onClick = {}) }
    }

    /** The clock of the show never stops. */
    private fun result(online: Boolean) {
        compose.mainClock.autoAdvance = false
        compose.setContent { AppTheme(isDarkTheme = true) { ShowScreen(showSample(ShowViewModel.State.Phase.END).copy(daily = true), ShowActions(), online, clock = { 0 }) } }
        compose.mainClock.advanceTimeBy(1_000)
    }

    private fun nearby(count: Int) = compose.onAllNodesWithText("nearby", substring = true, ignoreCase = true).assertCountEquals(count)
}
