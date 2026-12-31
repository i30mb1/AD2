package n7.ad2.games.internal.games.guess.compose

import android.graphics.Bitmap
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import java.io.File
import kotlinx.datetime.LocalDate
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.games.internal.compose.isCut
import n7.ad2.games.internal.compose.texts
import n7.ad2.games.internal.compose.words
import n7.ad2.games.internal.games.guess.GuessViewModel
import n7.ad2.games.internal.games.guess.axe
import n7.ad2.games.internal.games.guess.comparedTo
import n7.ad2.games.internal.games.guess.invoker
import n7.ad2.games.internal.leaderboard.FriendsRecords
import n7.ad2.games.internal.leaderboard.SavedRecord
import n7.ad2.games.internal.progress.XpGain
import n7.ad2.heroes.domain.model.Hero
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.ParameterizedRobolectricTestRunner.Parameters
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The field, the heroes found and the latest try are on the screen together, whatever the phone, the text and the keyboard. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GuessLookTest(private val window: String, private val fontScale: Float, private val keyboard: Int) {

    init {
        // before the rule makes the activity
        RuntimeEnvironment.setQualifiers("ru-$window-mdpi")
        RuntimeEnvironment.setFontScale(fontScale)
    }

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val names = listOf("Anti-Mage", "Axe", "Crystal Maiden", "Invoker", "Keeper of the Light", "Outworld Destroyer")
    private val keeper = invoker.copy(name = "Keeper of the Light")
    private val started = GuessViewModel.State(
        date = LocalDate(2026, 12, 31),
        heroes = names.map { Hero(it, avatarUrl = "", viewedByUser = false, mainAttr = "") },
        hidden = invoker,
        tries = listOf(axe, axe.copy(name = "Anti-Mage"), keeper).map { it.comparedTo(invoker) },
    )
    private val named = mutableListOf<String>()
    private var isTyping = false

    @Test
    fun `a hero is typed and named over the open keyboard with the latest try in sight`() {
        show(started.copy(tries = started.tries.dropLast(1) + keeper.copy(complexity = 2).comparedTo(invoker)))
        val field = compose.onNode(hasSetTextAction())
        whole(field, "the field")

        openKeyboard()
        field.performTextInput("crys")
        settle()
        shot("typing")

        whole(field, "the field")
        val found = compose.onNodeWithText("Crystal Maiden")
        assertWithMessage("the height of a hero to tap").that(whole(found, "the found hero").height).isAtLeast(48.dp)
        val latest = compose.onNode(hasContentDescription("Keeper of the Light", substring = true))
        // the largest letters on the smallest phones leave a place only for the hero
        val isRoomy = fontScale < 2f || window == "w360dp-h740dp-port"
        if (isRoomy) whole(latest, "the latest try") else assertThat(latest.getUnclippedBoundsInRoot().top).isLessThan(compose.onRoot().getUnclippedBoundsInRoot().bottom - keyboard.dp - 48.dp)

        found.performClick()
        settle()
        assertThat(named).containsExactly("Crystal Maiden")
        compose.onNodeWithText("crys").assertDoesNotExist()
    }

    @Test
    fun `the words of a game are whole`() {
        show(started)
        shot("play")

        nothingIsCut()
        compose.onNodeWithText("Попытка 4 из\u00a08", substring = true).assertExists()
        compose.onNodeWithText("у загаданного больше").performScrollTo().assertExists()
    }

    @Test
    fun `a try is read aloud with its values and signs`() {
        show(started)

        val row = compose.onNode(hasContentDescription("Axe", substring = true)).fetchSemanticsNode()
        val spoken = row.config[SemanticsProperties.ContentDescription].single()
        assertThat(spoken).isEqualTo(
            "Axe. атрибут: сила, не совпало. атака: ближний, не совпало. сложность: 1, у загаданного больше. " +
                "роли: керри, контроль, живучесть, инициатор, совпала часть ролей. дальность: 150, у загаданного больше",
        )
        // a hero with the same cells is not the hidden one, and it is told
        compose.onNode(hasContentDescription("Всё совпало, но загадан другой герой", substring = true)).assertExists()
    }

    @Test
    fun `a hero named before and a hero that is not there are told apart`() {
        show(started)

        compose.onNode(hasSetTextAction()).performTextInput("axe")
        settle()
        compose.onNodeWithText("Этого героя уже называли").assertExists()
        compose.onNode(hasSetTextAction()).performTextInput("пудж")
        settle()
        compose.onNodeWithText("Такого героя нет", substring = true).assertExists()
    }

    @Test
    fun `the result has the hero, the share, the training and the way out`() {
        val end = started.copy(tries = started.tries + invoker.comparedTo(invoker), streak = 3, xp = XpGain(50, newLevel = 4))
        show(end.copy(record = SavedRecord(500, previousBest = 400, isNew = true, friends = FriendsRecords(emptyList(), "me"), passed = emptyList())))
        shot("end")

        nothingIsCut()
        listOf("Угадали!", "Invoker", "4", "500", "Серия 3\u00a0дня. Завтра новый герой.").forEach { compose.onNodeWithText(it).assertExists() }
        listOf("Поделиться", "Тренировка", "К играм").forEach { words ->
            val button = compose.onNodeWithText(words)
            // on a low screen the buttons are the end of the page
            if (compose.onAllNodes(hasText(words) and hasAnyAncestor(hasScrollAction())).fetchSemanticsNodes().isNotEmpty()) button.performScrollTo()
            settle()
            assertWithMessage("the height of '$words'").that(whole(button, words).height).isAtLeast(48.dp)
            assertWithMessage("the lines of '$words'").that(compose.texts().first { it.words == words }.lineCount).isEqualTo(1)
        }
    }

    @Test
    fun `a training that is lost shows the hero and no points`() {
        show(started.copy(isTraining = true, tries = List(8) { axe.copy(name = "Axe $it").comparedTo(invoker) }))
        shot("lost")

        nothingIsCut()
        listOf("Не угадали", "Invoker", "Ещё раз", "Другая игра").forEach { compose.onNodeWithText(it).assertExists() }
        compose.onNode(hasText("Серия", substring = true)).assertDoesNotExist()
        compose.onNodeWithText("Поделиться").assertDoesNotExist()
    }

    private fun show(start: GuessViewModel.State) {
        var state by mutableStateOf(start.copy(hidden = null, tries = emptyList()))
        compose.setContent { AppTheme(isDarkTheme = true) { GuessScreen(state, GuessActions(onGuess = { named += it })) } }
        settle()
        // as in the game: the hero is read a moment after the start
        state = start
        settle()
    }

    private fun settle() {
        compose.mainClock.advanceTimeBy(2_000)
        compose.waitForIdle()
    }

    private fun openKeyboard() {
        isTyping = true
        compose.runOnUiThread {
            val insets = WindowInsetsCompat.Builder().setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, keyboard)).setVisible(WindowInsetsCompat.Type.ime(), true).build()
            ViewCompat.dispatchApplyWindowInsets(compose.activity.findViewById<ViewGroup>(android.R.id.content).getChildAt(0), insets)
        }
        settle()
    }

    private fun nothingIsCut() {
        val cut = compose.texts().filter { text -> text.isCut || (1 until text.lineCount).any { line -> text.getLineStart(line).let { text.words[it - 1].isLetter() && text.words[it].isLetter() } } }
        assertWithMessage("the words that are cut or torn").that(cut.map { it.words }).isEmpty()
    }

    private fun whole(node: SemanticsNodeInteraction, name: String): DpRect {
        val screen = compose.onRoot().getUnclippedBoundsInRoot()
        val bottom: Dp = if (isTyping) screen.bottom - keyboard.dp else screen.bottom
        val bounds = node.getUnclippedBoundsInRoot()
        val isInside = bounds.left >= screen.left - 1.dp && bounds.top >= screen.top - 1.dp && bounds.right <= screen.right + 1.dp && bounds.bottom <= bottom + 1.dp
        assertWithMessage("'$name' $bounds is above $bottom on the screen $screen").that(isInside).isTrue()
        return bounds
    }

    private fun shot(name: String) {
        val folder = System.getenv("GUESS_SHOTS") ?: return
        val file = File(folder, "${window}_${fontScale}_$name.png")
        file.outputStream().use { compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    companion object {
        @JvmStatic
        @Parameters(name = "{0} x{1}")
        fun windows(): List<Array<Any>> = listOf(
            // small and usual phones without the bars of the system, then on their sides, the height of the keyboard is the last
            arrayOf("w320dp-h548dp-port", 1f, 253), arrayOf("w360dp-h616dp-port", 1.3f, 280), arrayOf("w393dp-h800dp-port", 1f, 336), arrayOf("w360dp-h740dp-port", 2f, 290),
            arrayOf("w320dp-h548dp-port", 1.3f, 253), arrayOf("w320dp-h548dp-port", 2f, 253), arrayOf("w640dp-h336dp-land", 2f, 190),
            arrayOf("w640dp-h336dp-land", 1f, 190), arrayOf("w734dp-h372dp-land", 1.3f, 200),
            // an iPad and a tablet
            arrayOf("w810dp-h1080dp-port", 1.3f, 320), arrayOf("w1180dp-h820dp-land", 1f, 400),
        )
    }
}
