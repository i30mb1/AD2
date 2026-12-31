package n7.ad2.companion.internal.compose

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import kotlinx.coroutines.runBlocking
import n7.ad2.companion.engine.GamePart
import n7.ad2.companion.engine.wardMap
import n7.ad2.companion.internal.CompanionState
import n7.ad2.companion.resources.*
import org.jetbrains.compose.resources.PluralStringResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.getString
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Where the professionals put their wards: the row of the waiting screen and its page. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
internal class WardsPageTest {

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private var state: CompanionState by mutableStateOf(home())

    private fun open() {
        compose.setContent { CompanionScreen(state, RecordedActions(), catalog) }
        row().performScrollTo().performClick()
    }

    private fun text(id: StringResource, vararg args: Any) = runBlocking { getString(id, *args) }
    private fun plural(id: PluralStringResource, count: Int, vararg args: Any) = runBlocking { getPluralString(id, count, *args) }
    private fun node(id: StringResource) = compose.onNodeWithText(text(id))
    private fun row() = node(Res.string.companion_wards_title)
    private fun map() = compose.onNodeWithContentDescription(text(Res.string.companion_wards_title))
    private fun share(times: Int, of: Int) = plural(Res.plurals.companion_ward_share, of, times, of)
    private fun bottomOfHeader() = compose.onNodeWithContentDescription(text(Res.string.companion_back)).getUnclippedBoundsInRoot().bottom

    /** Things of the map that can be chosen, with their words. */
    private val isMark = SemanticsMatcher("a mark") { SemanticsActions.OnClick in it.config && SemanticsProperties.Selected in it.config && SemanticsProperties.Role !in it.config }
    private fun marks() = compose.onAllNodes(isMark).fetchSemanticsNodes()

    private fun tap(place: Offset) {
        map().performScrollTo().performTouchInput { click(place * width.toFloat()) }
    }

    @Test
    fun `the row opens the page, back leads to the waiting`() {
        state = home(listOf(played(LEGION, "1/2/3", true, 1)))
        open()
        compose.onNodeWithText(plural(Res.plurals.companion_wards_about, wardMap.matches, wardMap.patch, wardMap.matches)).assertIsDisplayed()

        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        row().assertIsDisplayed().performClick()
        compose.onNodeWithContentDescription(text(Res.string.companion_back)).performClick()
        node(Res.string.companion_home_matches).assertIsDisplayed()
    }

    @Test
    fun `a match takes the page away`() {
        open()
        map().assertIsDisplayed()
        state = live()
        compose.waitForIdle()
        map().assertDoesNotExist()
        state = home()
        compose.waitForIdle()
        map().assertDoesNotExist()
    }

    @Test
    fun `the places late in the game lie on the rocks that are drawn on the map`() {
        // the foot of every rock, pixels of companion_map.webp
        val rocks = listOf(Offset(510f, 260f), Offset(689f, 405f), Offset(222f, 500f), Offset(396f, 682f)).map { it / 904f }
        listOf(true, false).forEach { side ->
            val most = wardMap.of(side, GamePart.LATER).take(4).map { onPicture(it.place) }
            rocks.forEach { rock -> assertWithMessage("$side $rock $most").that(most.minOf { (it - rock).getDistance() }).isLessThan(.03f) }
        }
    }

    @Test
    fun `a tap on a mark says how often and for how long`() {
        open()
        node(Res.string.companion_wards_hint).assertIsDisplayed()
        node(Res.string.companion_wards_later).performScrollTo().performClick().assertIsSelected()

        val most = wardMap.of(isRadiant = true, GamePart.LATER).first()
        assertThat(most.share).isEqualTo(28)
        assertThat(most.seconds).isIn(151..209)
        tap(onPicture(most.place))
        compose.onNodeWithText("${share(3, 10)}, ${text(Res.string.companion_ward_minutes, 3)}").assertIsDisplayed()

        // another side, other places
        node(Res.string.companion_habit_dire).performScrollTo().performClick().assertIsSelected()
        node(Res.string.companion_wards_hint).assertIsDisplayed()
    }

    @Test
    fun `a place of every sixth match is not called two of ten`() {
        open()
        node(Res.string.companion_wards_to_20).performScrollTo().performClick()
        val ward = wardMap.of(isRadiant = true, GamePart.TO_20).single { it.share == 17 }
        tap(onPicture(ward.place))
        compose.onNodeWithText("${share(1, 6)}, ${text(Res.string.companion_ward_whole)}").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "ru-w320dp-h640dp-xhdpi", fontScale = 2f)
    fun `the map stays under the finger when the words over it change`() {
        open()
        map().performScrollTo()
        val before = map().getUnclippedBoundsInRoot()
        tap(onPicture(wardMap.of(isRadiant = true, GamePart.BEFORE).first().place))
        node(Res.string.companion_wards_hint).assertDoesNotExist()
        assertThat(map().getUnclippedBoundsInRoot()).isEqualTo(before)
    }

    @Test
    fun `after a turn of the phone the same mark is chosen`() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent { CompanionScreen(state, RecordedActions(), catalog) }
        row().performScrollTo().performClick()
        node(Res.string.companion_habit_dire).performScrollTo().performClick()
        node(Res.string.companion_wards_later).performScrollTo().performClick()
        compose.onAllNodes(isMark)[2].performSemanticsAction(SemanticsActions.OnClick)
        val before = marks().map { it.config[SemanticsProperties.Selected] }
        restoration.emulateSavedInstanceStateRestore()

        node(Res.string.companion_habit_dire).assertIsSelected()
        node(Res.string.companion_wards_later).assertIsSelected()
        assertThat(before).contains(true)
        assertThat(marks().map { it.config[SemanticsProperties.Selected] }).isEqualTo(before)
    }

    @Test
    fun `a rare place is one of more matches`() {
        open()
        val wards = wardMap.of(isRadiant = true, GamePart.BEFORE)
        val index = wards.indexOfFirst { it.share == 4 && it.seconds == 360 }
        tap(onPicture(wards[index].place))
        compose.onNodeWithText("${share(1, 25)}, ${text(Res.string.companion_ward_whole)}").assertIsDisplayed()
    }

    @Test
    fun `the nearest mark is chosen, far from all of them is nothing`() {
        val marks = listOf(Offset(.5f, .5f), Offset(.54f, .5f), Offset(.9f, .9f))
        assertThat(nearest(marks, Offset(.519f, .52f), reach = .1f)).isEqualTo(0)
        assertThat(nearest(marks, Offset(.521f, .52f), reach = .1f)).isEqualTo(1)
        assertThat(nearest(marks, Offset(.2f, .2f), reach = .1f)).isNull()
    }

    @Test
    fun `every mark has words and can be chosen without seeing the map`() {
        open()
        val wards = wardMap.of(isRadiant = true, GamePart.BEFORE)
        val words = marks().map { it.config[SemanticsProperties.ContentDescription].single() }
        assertThat(words).hasSize(wards.size)
        words.forEach { assertThat(it).contains(text(Res.string.companion_ward_whole)) }
        assertThat(words.filter { it.startsWith(text(Res.string.companion_ward_top_rune)) }).isNotEmpty()

        compose.onAllNodes(isMark)[0].performSemanticsAction(SemanticsActions.OnClick)
        assertThat(marks().map { it.config.getOrNull(SemanticsProperties.Selected) }.count { it == true }).isEqualTo(1)
        node(Res.string.companion_wards_hint).assertDoesNotExist()
    }

    /** All the switches are whole and large enough, the marks are on the screen, the words are over the map and are seen with it. */
    private fun checkFits(width: Int, height: Int) {
        val switches = listOf(
            Res.string.companion_habit_radiant, Res.string.companion_habit_dire, Res.string.companion_wards_before, Res.string.companion_wards_to_10,
            Res.string.companion_wards_to_20, Res.string.companion_wards_to_35, Res.string.companion_wards_later,
        )
        switches.forEach { id ->
            val place = node(id).performScrollTo().assertIsDisplayed().getUnclippedBoundsInRoot()
            val letters = mutableListOf<TextLayoutResult>()
            node(id).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(letters) }
            assertWithMessage("${text(id)} is cut").that(letters.single().isLineEllipsized(0)).isFalse()
            assertWithMessage(text(id)).that(place.left).isAtLeast(0.dp)
            assertWithMessage(text(id)).that(place.right).isAtMost(width.dp)
            assertWithMessage(text(id)).that(place.bottom - place.top).isAtLeast(48.dp)
            assertWithMessage(text(id)).that(place.right - place.left).isAtLeast(48.dp)
        }
        val lines = listOf(Res.string.companion_wards_before, Res.string.companion_wards_to_10, Res.string.companion_wards_to_20, Res.string.companion_wards_to_35, Res.string.companion_wards_later)
            .groupBy({ node(it).getUnclippedBoundsInRoot().top }, { text(it) })
        assertWithMessage("$lines").that(lines.values.minOf { it.size }).isAtLeast(2)
        map().performScrollTo()
        val map: DpRect = map().getUnclippedBoundsInRoot()
        val words = node(Res.string.companion_wards_hint).getUnclippedBoundsInRoot()
        assertThat(map.right - map.left).isAtLeast(240.dp)
        assertThat(map.right).isAtMost(width.dp)
        assertThat(map.bottom).isAtMost(height.dp)
        assertThat(words.top).isAtLeast(bottomOfHeader())
        assertThat(words.bottom).isAtMost(height.dp)
        val density = compose.activity.resources.displayMetrics.density
        marks().forEach { mark ->
            assertThat(mark.boundsInRoot.left / density).isAtLeast(map.left.value - .5f)
            assertThat(mark.boundsInRoot.right / density).isAtMost(map.right.value + .5f)
        }
    }

    @Test
    @Config(qualifiers = "ru-w320dp-h640dp-xhdpi")
    fun `a narrow phone`() {
        open()
        checkFits(320, 640)
    }

    @Test
    @Config(qualifiers = "en-w320dp-h640dp-xhdpi")
    fun `a narrow phone in English`() {
        open()
        checkFits(320, 640)
    }

    @Test
    @Config(qualifiers = "ru-w320dp-h640dp-xhdpi", fontScale = 2f)
    fun `a narrow phone with the largest letters`() {
        open()
        checkFits(320, 640)
    }

    @Test
    @Config(qualifiers = "en-w320dp-h640dp-xhdpi", fontScale = 1.3f)
    fun `a narrow phone in English with large letters`() {
        open()
        checkFits(320, 640)
    }

    @Test
    @Config(qualifiers = "ru-w750dp-h360dp-land-xhdpi")
    fun `a phone that lies has the map beside the switches`() {
        open()
        checkFits(750, 360)
        assertThat(map().getUnclippedBoundsInRoot().left).isAtLeast(node(Res.string.companion_wards_later).getUnclippedBoundsInRoot().right)
    }

    @Test
    @Config(qualifiers = "ru-w640dp-h320dp-land-xhdpi", fontScale = 1.5f)
    fun `a small phone that lies`() {
        open()
        node(Res.string.companion_wards_later).performScrollTo().assertIsDisplayed()
        map().performScrollTo().assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "ru-w820dp-h1180dp-xhdpi")
    fun `a tablet shows everything at once`() {
        open()
        checkFits(820, 1180)
        val map = map().getUnclippedBoundsInRoot()
        assertThat(map.right - map.left).isAtLeast(460.dp)
        node(Res.string.companion_habit_radiant).assertIsDisplayed()
    }
}
