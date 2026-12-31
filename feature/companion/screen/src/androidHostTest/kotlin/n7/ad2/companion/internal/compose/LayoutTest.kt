package n7.ad2.companion.internal.compose

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.WindowInsets
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.then
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.sp
import androidx.core.graphics.Insets
import androidx.core.view.WindowInsetsCompat
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import kotlin.math.abs
import kotlinx.coroutines.runBlocking
import n7.ad2.companion.engine.Enemy
import n7.ad2.companion.engine.Hero
import n7.ad2.companion.engine.LiveMatch
import n7.ad2.companion.engine.Phase
import n7.ad2.companion.internal.CompanionState
import n7.ad2.companion.resources.Res
import n7.ad2.companion.resources.companion_against
import n7.ad2.companion.resources.companion_connect
import n7.ad2.companion.resources.companion_danger
import n7.ad2.companion.resources.companion_demo
import n7.ad2.companion.resources.companion_enemy_buyback
import n7.ad2.companion.resources.companion_home_update
import n7.ad2.companion.resources.companion_intro_demo
import n7.ad2.companion.resources.companion_intro_title
import n7.ad2.companion.resources.companion_page_text
import n7.ad2.companion.resources.companion_settings
import n7.ad2.companion.resources.companion_title
import n7.ad2.companion.resources.companion_ultimate
import n7.ad2.companion.resources.companion_ultimate_count
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** How the pages stand on screens of other sizes; a dp is a pixel here. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-w390dp-h844dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LayoutTest {

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun show(statusBar: Int = 0, fontScale: Float = 1f, content: @Composable () -> Unit) {
        val insets = WindowInsetsCompat.Builder().setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, statusBar, 0, 0)).build()
        val device = DeviceConfigurationOverride.WindowInsets(insets) then DeviceConfigurationOverride.FontScale(fontScale)
        compose.setContent { DeviceConfigurationOverride(device, content) }
    }

    private fun text(id: StringResource) = runBlocking { getString(id) }
    private fun node(id: StringResource) = compose.onNodeWithText(text(id), useUnmergedTree = true)
    private fun place(id: StringResource) = node(id).fetchSemanticsNode().boundsInRoot
    private fun layout(id: StringResource): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        node(id).fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
        return results.single()
    }

    /** Of the letters: the place of a text may be wider. */
    private fun textEnd(id: StringResource) = place(id).left + layout(id).multiParagraph.maxIntrinsicWidth
    private fun pixels() = compose.onRoot().captureToImage().toPixelMap()

    // ---- no matches yet

    @Test
    fun `the head of the hero starts under the button of an old address`() {
        show { CompanionScreen(home(isAddressOld = true), RecordedActions(), catalog) }

        val y = place(Res.string.companion_home_update).bottom.toInt() + 20
        val pixels = pixels()
        val brightest = (0 until pixels.width).maxOf { pixels[it, y].luminance() }
        assertThat(brightest).isLessThan(pixels[1, y].luminance() + .004f)
    }

    @Test
    @Config(qualifiers = "ru-w820dp-h1180dp-mdpi")
    fun `on a wide screen the hero is not cut at the edge of the page`() {
        show { CompanionScreen(home(), RecordedActions(), catalog) }

        val pixels = pixels()
        val edge = (820 - pageWidth.value.toInt()) / 2
        // the hand with the sword is beside the page, the light of the page is above it
        val hand = (0 until edge).count { x -> (300..500).any { y -> pixels[x, y].luminance() > .03f } }
        assertThat(hand).isGreaterThan(edge / 2)
    }

    // ---- the first page

    /** Of the drawn phone, by its black frame. */
    private fun PixelMap.drawnPhone(until: Int = width): Pair<IntRange, IntRange> {
        fun isFrame(x: Int, y: Int) = this[x, y].run { listOf(red * 255 - 11, green * 255 - 10, blue * 255 - 10).all { abs(it) < 1.5f } }
        val rows = (0 until height).filter { y -> (0 until until).count { isFrame(it, y) } > 20 }
        val columns = (0 until until).filter { x -> (0 until height).count { isFrame(x, it) } > 60 }
        return columns.first()..columns.last() to rows.first()..rows.last()
    }

    @Test
    @Config(qualifiers = "ru-w820dp-h1180dp-mdpi")
    fun `on a tablet the picture stands beside the words`() {
        show(statusBar = 24) { CompanionScreen(CompanionState.Intro, RecordedActions(), catalog) }

        val (_, rows) = pixels().drawnPhone(until = 410)
        val words = (place(Res.string.companion_intro_title).top + place(Res.string.companion_intro_demo).bottom) / 2
        assertThat((rows.first + rows.last) / 2f).isWithin(40f).of(words)
    }

    @Test
    @Config(qualifiers = "ru-w390dp-h700dp-mdpi")
    fun `with large letters the picture is in the middle and under the clock`() {
        show(statusBar = 47, fontScale = 1.5f) { CompanionScreen(CompanionState.Intro, RecordedActions(), catalog) }

        val (columns, rows) = pixels().drawnPhone()
        assertThat(rows.first).isAtLeast(47)
        // the monitor is to the left of it
        assertThat(columns.last).isGreaterThan(390 * 2 / 3)
    }

    @Test
    @Config(qualifiers = "ru-w375dp-h667dp-mdpi")
    fun `on a low phone the picture is as far from the left edge as from the right one`() {
        show(statusBar = 20) { CompanionScreen(CompanionState.Intro, RecordedActions(), catalog) }

        val (columns, _) = pixels().drawnPhone()
        assertThat(columns.first).isIn(375 - columns.last - 4..375 - columns.last + 4)
    }

    @Test
    @Config(qualifiers = "ru-w844dp-h390dp-mdpi")
    fun `on a phone that lies the picture is in the middle of its half`() {
        show { CompanionScreen(CompanionState.Intro, RecordedActions(), catalog) }

        val (columns, _) = pixels().drawnPhone(until = 422)
        assertThat(columns.first).isIn(422 - columns.last - 4..422 - columns.last + 4)
    }

    // ---- the example

    private var isHeroThere by mutableStateOf(true)

    /** The first and the last column the hero is seen in between [rows]. */
    private fun heroColumns(rows: IntRange): IntRange {
        val columns = heroRows().slice(rows).flatten()
        return columns.min()..columns.max()
    }

    /** The columns the hero is seen in, for every row of the screen. */
    private fun heroRows(): List<List<Int>> {
        val with = pixels()
        isHeroThere = false
        compose.waitForIdle()
        val without = pixels()
        return List(with.height) { y -> (0 until with.width).filter { x -> abs(with[x, y].luminance() - without[x, y].luminance()) > .01f } }
    }

    @Test
    @Config(qualifiers = "ru-w402dp-h874dp-mdpi")
    fun `under a high status bar the button of the header does not cover the horns of the helmet`() {
        show(statusBar = 62) { LiveContent(demoMatch(catalog), legionFigure().takeIf { isHeroThere }, actions = null) {} }

        // the button is 48 dp high and starts 8 dp under the status bar
        val helmet = heroRows().indexOfFirst { columns -> columns.any { it > 402 / 2 } }
        assertThat(helmet).isAtLeast(62 + 8 + 48)
    }

    @Test
    @Config(qualifiers = "ru-w844dp-h390dp-mdpi")
    fun `beside the camera of a phone that lies the hero fades out before the plate`() {
        val insets = WindowInsets(left = 47, top = 20, right = 47, bottom = 24)
        show { LiveContent(demoMatch(catalog), legionFigure().takeIf { isHeroThere }, actions = null, insets = insets) {} }

        val plateStart = 844 - 47 - 16 - 384
        assertThat(heroColumns(100..300).last).isLessThan(plateStart - 3)
    }

    @Test
    @Config(qualifiers = "ru-w640dp-h360dp-mdpi")
    fun `on a small phone that lies the hero does not touch the title of the example`() {
        var isDemo by mutableStateOf(true)
        show {
            if (isDemo) IntroScreen(RecordedActions(), catalog) else LiveContent(demoMatch(catalog), legionFigure().takeIf { isHeroThere }, actions = null) {}
        }
        node(Res.string.companion_intro_demo).performClick()
        val title = place(Res.string.companion_demo)
        val titleEnd = textEnd(Res.string.companion_demo)
        isDemo = false
        compose.waitForIdle()

        assertThat(heroColumns(title.top.toInt()..title.bottom.toInt()).first.toFloat()).isGreaterThan(titleEnd)
    }

    @Test
    @Config(qualifiers = "ru-w360dp-h780dp-mdpi")
    fun `with large letters the title of the example is one line beside the button`() {
        show(fontScale = 1.5f) { IntroScreen(RecordedActions(), catalog) }
        node(Res.string.companion_intro_demo).performClick()

        assertThat(layout(Res.string.companion_demo).lineCount).isEqualTo(1)
        // the edge of the button is 20 dp before its word
        assertThat(textEnd(Res.string.companion_demo)).isLessThan(place(Res.string.companion_connect).left - 20)
    }

    @Test
    @Config(qualifiers = "ru-w360dp-h780dp-mdpi")
    fun `the largest letters do not push the titles out of their headers`() {
        var isHome by mutableStateOf(true)
        show(fontScale = 2f) { if (isHome) CompanionScreen(home(), RecordedActions(), catalog) else IntroScreen(RecordedActions(), catalog) }
        // the icon of the button, its edges and the gap are before its word
        assertThat(textEnd(Res.string.companion_title)).isLessThan(place(Res.string.companion_settings).left - 58)

        isHome = false
        node(Res.string.companion_intro_demo).performClick()
        assertThat(textEnd(Res.string.companion_demo)).isLessThan(place(Res.string.companion_connect).left - 33)
    }

    // ---- the enemies of a match

    /**
     * Everything that can stand under the faces, in all of them at once.
     *
     * @param end where the plate starts on a phone that lies, the edge of the screen on the one that stands
     */
    private fun checkEnemies(fontScale: Float, end: Int) {
        val heroes = listOf("zuus", "lion", "lina", "tidehunter", "enigma").map { checkNotNull(catalog.hero("npc_dota_hero_$it")) }
        val enemies = heroes.mapIndexed { index, hero -> Enemy(hero, unseen = 120, ultimate = if (index % 2 == 0) 0 else 155, buyback = 480 - index) }
        show(fontScale = fontScale) { CompanionScreen(live(playing.copy(enemies = enemies)), RecordedActions(), catalog) }

        val faces = compose.onAllNodes(hasClickLabel(text(Res.string.companion_ultimate_count))).fetchSemanticsNodes().map { it.boundsInRoot }
        assertThat(faces).hasSize(5)
        assertThat(faces.map { it.top }.distinct()).hasSize(1)
        assertThat(faces.map { it.bottom }.distinct()).hasSize(1)
        assertThat(faces.last().right).isAtMost(end.toFloat())
        assertThat(faces.first().bottom).isAtMost(compose.activity.resources.displayMetrics.heightPixels.toFloat())
        faces.zipWithNext { left, right -> assertThat(left.right).isAtMost(right.left) }

        val words = listOf(text(Res.string.companion_ultimate), text(Res.string.companion_enemy_buyback), "2:35", "8:00", "7:56")
        words.forEach { word ->
            compose.onAllNodesWithText(word, useUnmergedTree = true).fetchSemanticsNodes().also { assertThat(it).isNotEmpty() }.forEach { node ->
                val results = mutableListOf<TextLayoutResult>()
                node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
                val result = results.single()
                assertWithMessage("$word is cut").that(result.multiParagraph.maxIntrinsicWidth).isAtMost(result.size.width + .5f)
                assertWithMessage("$word is cut").that(result.isLineEllipsized(0)).isFalse()
            }
        }
    }

    private fun hasClickLabel(label: String) = SemanticsMatcher("the click is \"$label\"") { it.config.getOrNull(SemanticsActions.OnClick)?.label == label }

    @Test
    @Config(qualifiers = "ru-w320dp-h640dp-mdpi")
    fun `ultimates and buybacks of five enemies fit a narrow phone`() = checkEnemies(fontScale = 1f, end = 320)

    @Test
    @Config(qualifiers = "en-w320dp-h640dp-mdpi")
    fun `ultimates and buybacks fit a narrow phone in English`() = checkEnemies(fontScale = 1f, end = 320)

    @Test
    @Config(qualifiers = "ru-w320dp-h640dp-mdpi")
    fun `ultimates and buybacks fit a narrow phone with the largest letters`() = checkEnemies(fontScale = 2f, end = 320)

    @Test
    @Config(qualifiers = "ru-w640dp-h320dp-land-mdpi")
    fun `on a phone that lies the enemies do not go under the plate`() = checkEnemies(fontScale = 2f, end = 640 - 16 - 336)

    @Test
    @Config(qualifiers = "en-w640dp-h320dp-land-mdpi")
    fun `on a phone that lies the enemies do not go under the plate in English`() = checkEnemies(fontScale = 1f, end = 640 - 16 - 336)

    /** The words take the place of "against you": nothing goes down because of them. */
    private fun checkDanger() {
        val heroes = listOf("zuus", "lion", "obsidian_destroyer", "tidehunter", "enigma").map { checkNotNull(catalog.hero("npc_dota_hero_$it")) }
        val match = LiveMatch(Phase.START, catalog.hero(LEGION), clock = -45, enemies = heroes.map { Enemy(it, unseen = null) })
        var danger: Hero? by mutableStateOf(null)
        show(fontScale = 2f) { LiveContent(match, figure = null, actions = null, danger = danger) {} }
        fun face() = compose.onNodeWithContentDescription("Zeus").fetchSemanticsNode().boundsInRoot
        val before = face()
        compose.onNodeWithText(text(Res.string.companion_against)).assertExists()

        danger = heroes[1]
        compose.waitForIdle()
        compose.onNodeWithText(runBlocking { getString(Res.string.companion_danger, "Lion") }).assertExists()
        compose.onNodeWithText(text(Res.string.companion_against)).assertDoesNotExist()
        assertThat(face()).isEqualTo(before)

        // the longest name is whole too
        danger = heroes[2]
        compose.waitForIdle()
        val results = mutableListOf<TextLayoutResult>()
        val words = runBlocking { getString(Res.string.companion_danger, "Outworld Destroyer") }
        compose.onNodeWithText(words).fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
        val line = results.single()
        assertThat(line.didOverflowHeight || line.isLineEllipsized(line.lineCount - 1)).isFalse()
        assertThat((1 until line.lineCount).filter { words[line.getLineStart(it) - 1].isLetter() && words[line.getLineStart(it)].isLetter() }).isEmpty()
    }

    @Test
    @Config(qualifiers = "ru-w320dp-h640dp-mdpi")
    fun `the most dangerous enemy is named over the faces on a narrow phone`() = checkDanger()

    @Test
    @Config(qualifiers = "ru-w640dp-h320dp-land-mdpi")
    fun `the most dangerous enemy is named over the faces on a phone that lies`() = checkDanger()

    // ---- connecting

    @Test
    @Config(qualifiers = "ru-w360dp-h780dp-mdpi")
    fun `with large letters the names of the steps stand apart`() {
        show(fontScale = 1.5f) { CompanionScreen(CompanionState.Setup(CompanionState.Setup.Step.PAGE, "192.168.1.15:3000"), RecordedActions(), catalog) }

        val pixels = pixels()
        // the second name starts after two thirds of the page
        val second = 24 + (360 - 48 + 6) / 3
        val rows = 114..138
        val blank = (1..60).takeWhile { back -> rows.none { y -> pixels[second - back, y].luminance() > .1f } }.size
        assertThat(blank).isAtLeast(16)
    }

    @Test
    fun `no word of the advice is left alone on a line`() {
        lateinit var measurer: TextMeasurer
        show { measurer = rememberTextMeasurer() }
        compose.waitForIdle()

        val text = text(Res.string.companion_page_text)
        val style = TextStyle(fontSize = 18.sp)
        val alone = (240..560 step 2).filter { width ->
            val result = measurer.measure(text, style, constraints = Constraints(maxWidth = width))
            (0 until result.lineCount).any { text.substring(result.getLineStart(it), result.getLineEnd(it)).trim().split(' ', '\u00a0').size == 1 }
        }
        assertThat(alone).isEmpty()
    }
}
