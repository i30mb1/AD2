package n7.ad2.games.internal.compose

import androidx.activity.ComponentActivity
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.games.api.GameIds
import n7.ad2.games.api.Lobby
import n7.ad2.games.api.Session
import n7.ad2.games.api.Via
import n7.ad2.games.internal.data.GameVO
import n7.ad2.games.room.GameMode
import n7.ad2.games.room.Player
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-w390dp-h1000dp-mdpi", fontScale = 1.35f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
internal class PartyRoomLookTest {

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `the large words of the room stand together`() {
        room()
        compose.linesStandTogether()

        compose.onAllNodesWithText("Позвать").onFirst().performSemanticsAction(SemanticsActions.OnClick)
        Snapshot.sendApplyNotifications()
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithText("Позвать друга").assertExists()
        compose.linesStandTogether()
    }

    @Test
    @Config(qualifiers = "ru-w360dp-h1000dp-mdpi")
    fun `the title of the room stands together on a narrow phone`() {
        room()

        assertThat(compose.texts().single { it.words == "одна Wi-Fi сеть · до\u00a06\u00a0игроков" }.lineCount).isEqualTo(2)
        compose.linesStandTogether()
    }

    @Test
    fun `a player with large words has a place for the name and the status`() {
        room()

        assertWithMessage("the words that are cut").that(compose.texts().filter { it.isCut }.map { it.words }).isEmpty()
        val avatar = compose.onNodeWithText("Z", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val status = compose.onNodeWithText("выбирает", useUnmergedTree = true).getUnclippedBoundsInRoot()
        // the tile is 118 dp high, its parts keep off its edges the same way above and under
        assertThat(status.bottom + 2.dp - (avatar.top + avatar.bottom) / 2).isAtMost((118 - 6 - 6 - 22).dp)
    }

    @Test
    @Config(qualifiers = "ru-w411dp-h1000dp-mdpi", fontScale = 2f)
    fun `the largest text of Android has a place in the tiles`() {
        room()

        val words = compose.texts().filter { it.words in listOf("хост", "выбирает", "свободно", "Позвать") }
        assertWithMessage("the words that are cut").that(words.filter { it.isCut || it.lineCount > 1 }.map { it.words }).isEmpty()
    }

    @Test
    @Config(qualifiers = "ru-w411dp-h1000dp-mdpi", fontScale = 2f)
    fun `the largest text of Android does not break the names of the other games`() {
        room()

        listOf("Инвокер", "Крестики 9×9").forEach { name ->
            val layout = compose.texts().single { it.words == name }
            assertWithMessage("the lines of '$name'").that(layout.lineCount).isEqualTo(1)
            assertWithMessage("'$name' is cut").that(layout.isCut).isFalse()
        }
    }

    @Test
    fun `the room does not offer a game that is played alone`() {
        room()

        val words = compose.texts().map { it.words }
        assertThat(words).contains("Инвокер")
        assertThat(words).doesNotContain("Кто этот герой?")
    }

    private fun room() {
        val session = Session(listOf(Player("me", "Me"), Player("z", "Zed")), meId = "me", lobby = Lobby(GameIds.SHOW, GameMode.VERSUS), via = Via.WIFI)
        compose.mainClock.autoAdvance = false
        compose.setContent { AppTheme(isDarkTheme = true) { PartyRoom(session, GameVO.all, myAddress = null, actions = RoomActions()) } }
        compose.mainClock.advanceTimeBy(1_000)
    }
}
