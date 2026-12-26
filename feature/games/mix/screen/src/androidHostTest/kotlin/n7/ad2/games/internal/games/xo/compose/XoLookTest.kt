package n7.ad2.games.internal.games.xo.compose

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.games.internal.compose.isCut
import n7.ad2.games.internal.compose.lettersAreInTheMiddle
import n7.ad2.games.internal.compose.linesStandTogether
import n7.ad2.games.internal.compose.texts
import n7.ad2.games.internal.compose.words
import n7.ad2.games.internal.games.xo.Mark
import n7.ad2.games.internal.games.xo.XoGame
import n7.ad2.games.internal.games.xo.XoMove
import n7.ad2.games.internal.games.xo.XoResult
import n7.ad2.games.internal.games.xo.XoViewModel
import n7.ad2.games.room.GameMode
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-w390dp-h763dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
internal class XoLookTest {

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val start = XoViewModel.State(GameMode.SOLO, XoGame(), Mark.X, peerName = null, peerReady = true)

    @Test
    @Config(fontScale = 1.35f)
    fun `large words say whose move it is`() = saysWhoseMove()

    @Test
    @Config(qualifiers = "ru-w360dp-h640dp-mdpi")
    fun `a narrow phone says whose move it is`() = saysWhoseMove()

    private fun saysWhoseMove() {
        show { XoScreen(start, XoActions()) }

        assertThat(compose.texts().single { it.words == "Вы · ходите" }.isCut).isFalse()
    }

    @Test
    @Config(fontScale = 1.35f)
    fun `the lines of the rule stand together and the marks are in the middle of their circles`() {
        show { XoScreen(start, XoActions()) }

        compose.linesStandTogether()
        compose.lettersAreInTheMiddle("X", "O")
    }

    @Test
    @Config(fontScale = 1.35f)
    fun `large words leave the field most of the width and are not covered by it`() {
        show { XoScreen(start, XoActions()) }

        val field = compose.onNodeWithContentDescription("справа").getUnclippedBoundsInRoot().right - compose.onNodeWithContentDescription("слева").getUnclippedBoundsInRoot().left
        assertThat(field).isAtLeast((390 - 24).dp * 0.85f)
        val hint = compose.onNodeWithText("тап по доске увеличит её").getUnclippedBoundsInRoot()
        assertThat(hint.top).isAtLeast(compose.onNodeWithContentDescription("внизу").getUnclippedBoundsInRoot().bottom)
        assertThat(compose.onNodeWithText("Сдаться").getUnclippedBoundsInRoot().top).isAtLeast(hint.bottom)
    }

    @Test
    @Config(fontScale = 1.35f)
    fun `the buttons that take two lines show both of them`() {
        show { XoScreen(start.copy(mode = GameMode.VERSUS, peerName = "Pixel 8", drawOffer = XoViewModel.DrawOffer.DECLINED, confirmResign = true), XoActions()) }

        compose.texts().filter { it.words == "Ничью не приняли" || it.words == "Точно? Нажми ещё раз" }.also { assertThat(it).hasSize(2) }.forEach {
            assertWithMessage(it.words).that(it.lineCount).isEqualTo(2)
            assertWithMessage(it.words).that(it.isCut).isFalse()
        }
    }

    @Test
    @Config(qualifiers = "ru-w411dp-h823dp-mdpi", fontScale = 2f)
    fun `the largest text of Android is read whole`() {
        show { XoScreen(start.copy(mode = GameMode.VERSUS, peerName = "Bob", drawOffer = XoViewModel.DrawOffer.DECLINED, confirmResign = true), XoActions()) }

        assertWithMessage("the words that are cut").that(compose.texts().filter { it.isCut }.map { it.words }).isEmpty()
        listOf("Крестики 9×9", "Вы · ходите", "X · Свет", "O · Тьма").forEach { words ->
            assertWithMessage("the lines of '$words'").that(compose.texts().single { it.words == words }.lineCount).isEqualTo(1)
        }
    }

    @Test
    @Config(qualifiers = "ru-w734dp-h372dp-land-mdpi", fontScale = 1.35f)
    fun `how the game ended is read on a phone on its side with large words`() {
        show { XoScreen(start.copy(result = XoResult(Mark.O, XoResult.Reason.RESIGN)), XoActions()) }

        assertThat(compose.onNodeWithText("вы сдались").getUnclippedBoundsInRoot().bottom).isAtMost(compose.onNodeWithText("Ещё раз").getUnclippedBoundsInRoot().top)
    }

    @Test
    @Config(qualifiers = "ru-w800dp-h360dp-land-mdpi", fontScale = 2f)
    fun `who has lost is read on a phone on its side with the largest text of Android`() {
        show { XoScreen(start.copy(result = XoResult(Mark.O, XoResult.Reason.RESIGN)), XoActions()) }

        assertThat(compose.onNodeWithText("Поражение").getUnclippedBoundsInRoot().bottom).isAtMost(compose.onNodeWithText("Ещё раз").getUnclippedBoundsInRoot().top)
    }

    @Test
    @Config(qualifiers = "ru-w800dp-h360dp-land-mdpi", fontScale = 2f)
    fun `the largest text of Android leaves the buttons whole on a phone on its side`() {
        var state by mutableStateOf(start.copy(mode = GameMode.VERSUS, peerName = "Bob", confirmResign = true))
        show { XoScreen(state, XoActions()) }
        assertWithMessage("the words that are cut").that(compose.texts().filter { it.isCut }.map { it.words }).isEmpty()

        state = state.copy(confirmResign = false, drawOffer = XoViewModel.DrawOffer.RECEIVED)
        Snapshot.sendApplyNotifications()
        compose.mainClock.advanceTimeBy(1_000)
        assertThat(compose.texts().map { it.words }).contains("Принять")
        assertWithMessage("the words that are cut").that(compose.texts().filter { it.isCut }.map { it.words }).isEmpty()
    }

    @Test
    @Config(fontScale = 1.35f)
    fun `the lines of an offered draw stand together`() {
        show { XoScreen(start.copy(mode = GameMode.VERSUS, peerName = "Samsung Galaxy", drawOffer = XoViewModel.DrawOffer.RECEIVED), XoActions()) }

        compose.linesStandTogether()
    }

    @Test
    @Config(qualifiers = "ru-w360dp-h616dp-mdpi", fontScale = 1.35f)
    fun `the marks are whole in the small cells of a small phone`() {
        show { XoScreen(start.copy(game = XoGame().playOrNull(XoMove(4, 4))!!.playOrNull(XoMove(4, 0))!!), XoActions()) }

        compose.lettersAreInTheMiddle("X", "O")
    }

    @Test
    fun `the lines between the cells are seen on the open boards and on the closed ones`() {
        // the middle cell of the middle board sends the opponent to the same board, the others are closed
        val game = XoGame().playOrNull(XoMove(4, 4))!!
        show { XoField(start.copy(game = game), zoom = null, onZoom = {}, onMove = {}, Modifier.size(FIELD.dp)) }

        val field = compose.onRoot().captureToImage().asAndroidBitmap().copy(Bitmap.Config.ARGB_8888, false)
        fun color(x: Int, y: Int) = Color(field.getPixel(x, y))
        // under the ring of the board there is its padding, the line is between two cells
        val middle = FIELD / 2
        val line = BOARD + GAP + 4 + CELL + 1
        val cell = color(middle, line - 10)
        assertWithMessage("an open board").that(contrast(color(middle, line), cell)).isAtLeast(1.7f)
        assertWithMessage("a closed board").that(contrast(color(middle, line - BOARD - GAP), cell)).isAtLeast(1.7f)
        assertWithMessage("the last move on its board").that(contrast(color(middle, line), color(middle - CELL / 2 + 6, middle))).isAtLeast(1.6f)
    }

    private fun contrast(one: Color, other: Color): Float {
        val (dark, light) = listOf(one.luminance(), other.luminance()).sorted()
        return (light + 0.05f) / (dark + 0.05f)
    }

    private fun show(screen: @Composable () -> Unit) {
        compose.mainClock.autoAdvance = false
        compose.setContent { AppTheme(isDarkTheme = true) { screen() } }
        compose.mainClock.advanceTimeBy(1_000)
    }

    private companion object {
        /** A field of three boards with the gaps between them; a cell of a board is a little over 33 dp */
        const val GAP = 6
        const val BOARD = 112
        const val CELL = 33
        const val FIELD = BOARD * 3 + GAP * 2
    }
}
