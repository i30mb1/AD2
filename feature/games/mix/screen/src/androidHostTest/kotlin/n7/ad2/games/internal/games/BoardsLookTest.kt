package n7.ad2.games.internal.games

import android.graphics.Bitmap
import android.graphics.drawable.ColorDrawable
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.test.ext.junit.runners.AndroidJUnit4
import coil.Coil
import coil.ImageLoader
import coil.decode.DataSource
import coil.intercept.Interceptor
import coil.request.SuccessResult
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import n7.ad2.core.ui.compose.AppTheme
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
import n7.ad2.games.internal.games.show.BuildQuestion
import n7.ad2.games.internal.games.show.BuildTile
import n7.ad2.games.internal.games.show.RecipeItem
import n7.ad2.games.internal.games.show.ShowKind
import n7.ad2.games.internal.games.show.ShowOption
import n7.ad2.games.internal.games.show.ShowQuestion
import n7.ad2.games.internal.games.show.compose.ShowActions
import n7.ad2.games.internal.games.show.compose.ShowScreen
import n7.ad2.games.internal.games.show.showSample
import n7.ad2.games.internal.progress.XpGain
import n7.ad2.games.room.GameMode
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** How the invoker, the quiz and the pick of a hero use their place: with the largest text of a phone, on its side and on an iPad */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BoardsLookTest {

    @get:Rule val compose = createComposeRule()

    @After
    fun forgetPictures() = Coil.reset()

    @Test
    @Config(qualifiers = PHONE, fontScale = LARGEST)
    fun `both lines about the orbs stand over the middle of the orbs`() {
        showInvoker()

        val lines = layoutOf(ORBS)
        assertWithMessage("the text takes two lines").that(lines.lineCount).isEqualTo(2)
        repeat(lines.lineCount) { assertWithMessage("the middle of line $it").that((lines.getLineLeft(it) + lines.getLineRight(it)) / 2).isWithin(2f).of(lines.size.width / 2f) }
        assertWithMessage("the lines are close").that(lines.getLineBottom(0) - lines.getLineTop(0)).isAtMost(with(compose.density) { 25.dp.toPx() })
    }

    @Test
    @Config(qualifiers = PHONE, fontScale = LARGEST)
    fun `a key of the invoker has air around the picture and the letter`() {
        showInvoker()

        val key = compose.onNodeWithContentDescription("Quas").getUnclippedBoundsInRoot()
        val letter = compose.onNodeWithText("Q", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertWithMessage("the air under the letter").that(key.bottom - letter.bottom).isAtLeast(8.dp)
        assertThat(key.height).isAtMost(93.dp)
    }

    @Test
    @Config(qualifiers = "ru-w360dp-h616dp-xhdpi")
    fun `the keys of the invoker are whole on a small phone`() {
        showInvoker()

        val key = compose.onNodeWithContentDescription("Quas").getUnclippedBoundsInRoot()
        val letter = compose.onNodeWithText("Q", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertThat(key.bottom).isAtMost(616.dp)
        assertWithMessage("the air under the letter").that(key.bottom - letter.bottom).isAtLeast(8.dp)
    }

    @Test
    @Config(qualifiers = "ru-w800dp-h360dp-land-mdpi", fontScale = 2f)
    fun `the picture of the spell does not cover its name where it has no place`() {
        redPictures()
        showInvoker()

        val (name, hint) = bounds("Cold Snap") to bounds("подсказка · половина очков")
        assertWithMessage("the rows of the picture").that(redRows(x = 60).filter { it.dp in name.top..hint.bottom }).isEmpty()
        val lines = layoutOf("подсказка · половина очков")
        repeat(lines.lineCount) { assertWithMessage("the middle of line $it of the hint").that((lines.getLineLeft(it) + lines.getLineRight(it)) / 2).isWithin(2f).of(lines.size.width / 2f) }
    }

    @Test
    @Config(qualifiers = SMALL, fontScale = LARGEST)
    fun `the picture of the spell is still a picture on a small phone with large text`() {
        redPictures()
        showInvoker()

        assertWithMessage("the height of the picture").that(redRows(x = 180).count { it.dp in bounds("СОБЕРИ").bottom..bounds("Cold Snap").top }).isAtLeast(40)
    }

    @Test
    @Config(qualifiers = SMALL, fontScale = LARGEST)
    fun `the numbers of the quiz are seen on a small phone with large text`() {
        showNumbers()

        NUMBERS.forEach { number -> layoutOf(number).let { assertWithMessage(number).that(it.multiParagraph.height - it.size.height).isAtMost(1f) } }
    }

    @Test
    @Config(qualifiers = SMALL, fontScale = LARGEST)
    fun `an item can be built on a small phone with large text`() {
        showBuild()

        val button = compose.onNodeWithText("Собрать").getUnclippedBoundsInRoot()
        assertThat(button.height).isAtLeast(48.dp)
        val part = compose.onNodeWithText("108")
        compose.onNode(hasScrollAction()).performTouchInput { swipeUp() }
        compose.mainClock.advanceTimeBy(1_000)
        assertWithMessage("the last part over the button").that(part.getUnclippedBoundsInRoot().bottom).isAtMost(button.top)
        assertThat(part.getUnclippedBoundsInRoot().height).isAtLeast(40.dp)
    }

    @Test
    @Config(qualifiers = "ru-w411dp-h823dp-xhdpi", fontScale = 2f)
    fun `a long name of a hero is read whole with the largest text of Android`() = longNamesAreWhole()

    @Test
    @Config(qualifiers = PAD)
    fun `the invoker takes the whole iPad that stands`() {
        showInvoker()

        val card = bounds("СОБЕРИ").top..bounds("подсказка · половина очков").bottom
        assertWithMessage("the card of the spell").that(card.endInclusive - card.start).isAtLeast(300.dp)
        val keys = compose.onNodeWithContentDescription("Quas").getUnclippedBoundsInRoot()
        assertWithMessage("nothing between the orbs and the keys").that(keys.top - bounds(ORBS).bottom).isAtMost(300.dp)
    }

    @Test
    @Config(qualifiers = PAD)
    fun `the numbers of the quiz take the whole iPad that stands`() {
        showNumbers()

        val freeze = bounds("Заморозка · 1")
        assertWithMessage("nothing between the numbers and the fuse").that(freeze.top - bounds("125").bottom).isAtMost(200.dp)
    }

    @Test
    @Config(qualifiers = PHONE, fontScale = LARGEST)
    fun `the letter of a player is in the middle of the circle`() {
        showNumbers()

        assertWithMessage("the line of the letter in a circle of 26 dp").that(layoutOf("M").multiParagraph.height).isAtMost(with(compose.density) { 26.dp.toPx() })
    }

    @Test
    @Config(qualifiers = PHONE, fontScale = LARGEST)
    fun `all the numbers of the quiz are of one size`() {
        showNumbers()

        val sizes = NUMBERS.associateWith { layoutOf(it).getBoundingBox(0).width }
        assertWithMessage("$sizes").that(sizes.values.toSet()).hasSize(1)
    }

    @Test
    @Config(qualifiers = PHONE)
    fun `the quiz speaks to me and tells about the others`() {
        val sample = showSample()
        val nobody = sample.copy(match = sample.match.copy(answers = emptyMap()))
        show { ShowScreen(nobody, ShowActions(), online = true, clock = { 0 }) }

        compose.onAllNodesWithText("думаете").assertCountEquals(1)
        compose.onAllNodesWithText("думает").assertCountEquals(1)
    }

    @Test
    @Config(qualifiers = PHONE, fontScale = LARGEST)
    fun `a long name of a hero is read whole on an answer`() = longNamesAreWhole()

    @Test
    @Config(qualifiers = LYING, fontScale = LARGEST)
    fun `a long name of a hero is read whole on an answer of a phone on its side`() {
        longNamesAreWhole()

        assertWithMessage("the lines of the freeze").that(layoutOf("Заморозка · 1").lineCount).isEqualTo(1)
    }

    private fun longNamesAreWhole() {
        val names = listOf("Keeper of the Light", "Outworld Destroyer", "Axe", "Juggernaut")
        val question = ShowQuestion.Pick(ShowKind.HERO, spellImage = "", spellLevel = 0, voice = null, options = names.map { ShowOption(it, imageUrl = "", isRight = it == "Axe") })
        show { ShowScreen(showSample().copy(question = question), ShowActions(), online = true, clock = { 0 }) }

        names.map { layoutOf(it) }.forEach {
            assertWithMessage("the end of '${it.layoutInput.text}' is cut").that(it.isLineEllipsized(it.lineCount - 1)).isFalse()
            // a pixel may go to the rounding of the picture above
            assertWithMessage("the bottom of '${it.layoutInput.text}' is cut").that(it.multiParagraph.height - it.size.height).isAtMost(1f)
        }
    }

    @Test
    @Config(qualifiers = LYING)
    fun `the button that builds an item is a pair to the help beside it before it can be pressed`() {
        showBuild()

        val button = compose.onNodeWithText("Собрать")
        val help = bounds("Заморозка · 1")
        assertThat(button.getUnclippedBoundsInRoot().height).isEqualTo(help.height)
        assertWithMessage("the contrast of the word").that(button.contrast()).isAtLeast(4.0)
    }

    @Test
    @Config(qualifiers = "ru-w800dp-h360dp-land-mdpi", fontScale = 2f)
    fun `the bet is one word beside the round with the largest text of Android`() {
        showNumbers()

        assertThat(layoutOf("СТАВКА ×2").lineCount).isEqualTo(1)
    }

    @Test
    @Config(qualifiers = PHONE, fontScale = LARGEST)
    fun `the names of the heroes are of one size with the largest text`() {
        showHeroes()

        // the layout tells the size it was asked for, not the one it has shrunk to; every name has an "n"
        val sizes = listOf("Juggernaut", "Sniper", "Shadow Fiend", "Lina").associateWith { layoutOf(it).getBoundingBox(it.indexOf('n')).width }
        assertWithMessage("$sizes").that(sizes.values.max() - sizes.values.min()).isLessThan(0.01f)
    }

    @Test
    @Config(qualifiers = PHONE, fontScale = LARGEST)
    fun `the choice of the bot is seen under the heroes with the largest text`() {
        showHeroes()

        val go = bounds("На линию").top
        assertThat(bounds("Тренировка").bottom).isAtMost(go)
        // a half of the next row tells that there is more under the button
        assertWithMessage("how much of the levels is seen").that(go - bounds("средний").top).isAtLeast(30.dp)
    }

    @Test
    @Config(qualifiers = PHONE)
    fun `the rules of the lane are seen over the button`() {
        showHeroes()

        assertThat(bounds("5 волн", substring = true).bottom).isAtMost(bounds("На линию").top)
    }

    @Test
    @Config(qualifiers = LYING)
    fun `the bot and its level are picked without scrolling on a phone on its side`() {
        showHeroes()

        val go = bounds("На линию")
        listOf("Против бота", "Тренировка", "лёгкий", "средний", "про").forEach { assertWithMessage(it).that(bounds(it).bottom).isAtMost(go.top) }
        assertThat(go.bottom).isAtMost(compose.onRoot().getUnclippedBoundsInRoot().bottom)
    }

    private fun showInvoker() = show { InvokerScreen(InvokerViewModel.State.start(GameMode.SOLO, InvokerRun(spellQueue(3)), rivals = emptyList()), elapsedMs = { 0 }, countdown = { 0 }, actions = InvokerActions()) }

    private fun showBuild() {
        fun item(cost: Int) = RecipeItem("item_$cost", "Item $cost", cost, emptyList())
        val build = BuildQuestion(item(3_000), slots = 4, tiles = (101..108).map { BuildTile(item(it), isCorrect = it < 105) })
        show { ShowScreen(showSample().copy(question = ShowQuestion.Build(build)), ShowActions(), online = true, clock = { 0 }) }
    }

    // the lower half of the score was behind «Ещё раз» on an iPhone 16 Pro
    @Test
    @Config(qualifiers = "ru-w750dp-h360dp-land-mdpi")
    fun `the score of the lane is whole over the buttons of a lying phone`() {
        show { MidScreen(midSample(MidViewModel.State.Phase.END).copy(xp = XpGain(points = 30, newLevel = null)), LaneSim(seed = 4), elapsedMs = { 0 }, countdown = { 0 }, actions = MidActions()) }

        val denies = compose.onAllNodesWithText(" / ", substring = true, useUnmergedTree = true)
        denies.assertCountEquals(2)
        val again = compose.onNodeWithText("Ещё раз", substring = true).getUnclippedBoundsInRoot()
        repeat(2) { assertThat(denies[it].getUnclippedBoundsInRoot().bottom).isAtMost(again.top) }
        val other = compose.onNodeWithText("Другая игра").getUnclippedBoundsInRoot()
        assertThat(other.left).isAtLeast(again.right)
        assertWithMessage("the buttons are of one height").that(other.top to other.bottom).isEqualTo(again.top to again.bottom)
    }

    private fun showHeroes() = show { MidScreen(midSample(MidViewModel.State.Phase.PICK), LaneSim(seed = 4), elapsedMs = { 0 }, countdown = { 0 }, actions = MidActions()) }

    private fun showNumbers() {
        val options = NUMBERS.map { ShowOption(it, imageUrl = null, isRight = it == "90") }
        val question = ShowQuestion.Pick(ShowKind.MANA, spellImage = "", spellLevel = 2, voice = null, options = options)
        show { ShowScreen(showSample().copy(question = question), ShowActions(), online = true, clock = { 0 }) }
    }

    /** The clocks of the games never stop. */
    private fun show(screen: @Composable () -> Unit) {
        compose.mainClock.autoAdvance = false
        compose.setContent { AppTheme(isDarkTheme = true) { screen() } }
        compose.mainClock.advanceTimeBy(2_000)
    }

    private fun bounds(text: String, substring: Boolean = false): DpRect = compose.onNodeWithText(text, substring).getUnclippedBoundsInRoot()

    private fun layoutOf(text: String): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
        return results.first()
    }

    /** Every picture of the game comes at once and is red all over */
    private fun redPictures() {
        val red = object : Interceptor {
            override suspend fun intercept(chain: Interceptor.Chain) = SuccessResult(ColorDrawable(android.graphics.Color.RED), chain.request, DataSource.MEMORY_CACHE)
        }
        Coil.setImageLoader(ImageLoader.Builder(RuntimeEnvironment.getApplication()).components { add(red) }.build())
    }

    /** The rows of the screen with a red pixel at [x] */
    private fun redRows(x: Int): List<Int> {
        val picture = compose.onRoot().captureToImage().asAndroidBitmap().copy(Bitmap.Config.ARGB_8888, false)
        return (0 until picture.height).filter { picture.getPixel(x, it) == android.graphics.Color.RED }
    }

    /** Between the word and the paper it is written on, as in WCAG */
    private fun SemanticsNodeInteraction.contrast(): Double {
        val picture = captureToImage().asAndroidBitmap().copy(Bitmap.Config.ARGB_8888, false)
        // the middle part: without the edges and the corners
        val lights = (picture.width / 5 until picture.width * 4 / 5).flatMap { x -> (picture.height / 5 until picture.height * 4 / 5).map { y -> Color(picture.getPixel(x, y)).luminance() } }
        return (lights.max() + 0.05) / (lights.min() + 0.05)
    }

    private companion object {
        val NUMBERS = listOf("85", "90", "110", "125")
        const val PHONE = "ru-w390dp-h763dp-xhdpi"
        const val SMALL = "ru-w360dp-h616dp-mdpi"
        const val LYING = "ru-w734dp-h372dp-land-xhdpi"
        const val PAD = "ru-w768dp-h1024dp-xhdpi"
        const val LARGEST = 1.35f
        const val ORBS = "сферы сейчас · новая вытесняет самую старую"
    }
}
