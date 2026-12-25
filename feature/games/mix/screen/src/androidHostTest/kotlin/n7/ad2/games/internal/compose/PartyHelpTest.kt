package n7.ad2.games.internal.compose

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import com.google.common.truth.Truth.assertThat
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.games.api.PartyState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h1400dp")
internal class PartyHelpTest {

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `a phone with Wi-Fi Direct is told about it`() {
        show(PartyState())

        assertThat(count("Wi-Fi Direct")).isEqualTo(1)
        assertThat(count("Local Network")).isEqualTo(0)
    }

    @Test
    fun `a phone without it hears of what it can do itself`() {
        show(PartyState(hasWifiDirect = false))

        assertThat(count("Wi-Fi Direct")).isEqualTo(0)
        assertThat(count("Local Network")).isEqualTo(1)
    }

    private fun show(party: PartyState) = compose.setContent { AppTheme { PartyHelp(party, onJoinManual = {}) } }

    private fun count(text: String) = compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().size
}
