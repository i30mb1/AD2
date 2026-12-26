package n7.ad2.hero.page.internal.guides

import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.hero.page.internal.cutTexts
import n7.ad2.hero.page.internal.guides.domain.vo.VOGuide
import n7.ad2.hero.page.internal.guides.domain.vo.VOGuideBar
import n7.ad2.hero.page.internal.guides.domain.vo.VOGuideItem
import n7.ad2.hero.page.internal.guides.domain.vo.VOGuidePhase
import n7.ad2.hero.page.internal.guides.domain.vo.VOSkillBuild
import n7.ad2.hero.page.internal.guides.domain.vo.VOSkillRow
import n7.ad2.hero.page.internal.text
import n7.ad2.hero.page.internal.texts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The numbers of a guide are read whole on a phone and take the whole width of an iPad. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-w390dp-h1600dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
internal class GuideWordsTest {

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun items(phase: String, count: Int) = List(count) { VOGuideItem("$phase $it", "") }

    private val guide = VOGuide(
        winrate = "47.4%",
        matches = "98.2K",
        proPicks = 6,
        proWinrate = "50%",
        proBans = 5,
        rankWinrates = listOf(43.3, 45.6, 46.5, 46.9, 48.2, 48.8, 50.3).mapIndexed { index, winrate -> VOGuideBar(VOGuideBar.Label.Rank(index + 1), winrate) },
        durationWinrates = listOf(VOGuideBar(VOGuideBar.Label.Minutes(0, 20), 57.9), VOGuideBar(VOGuideBar.Label.Minutes(20, 30), 55.1), VOGuideBar(VOGuideBar.Label.Minutes(30, null), 45.2)),
        skillBuild = VOSkillBuild(18, listOf(VOSkillRow("", VOSkillRow.Kind.ABILITY, (1..18).toSet() - setOf(10, 15)), VOSkillRow("", VOSkillRow.Kind.TALENT, setOf(10, 15)))),
        startingItems = items("start", 8),
        phases = listOf(VOGuidePhase(VOGuidePhase.Phase.EARLY, items("early", 4)), VOGuidePhase(VOGuidePhase.Phase.MID, items("mid", 8)), VOGuidePhase(VOGuidePhase.Phase.LATE, items("late", 8))),
    )

    private fun show(guide: VOGuide = this.guide) = compose.setContent { AppTheme(isDarkTheme = true) { HeroGuideScreen(GuideState.Data(guide, matchups = null)) } }

    private fun item(name: String): Rect = compose.onNodeWithContentDescription(name).fetchSemanticsNode().boundsInRoot

    private fun assertWhole() {
        show()
        assertEquals(emptyList<String>(), compose.cutTexts())
        listOf("start", "mid", "late").forEach { phase -> assertEquals("$phase takes one line", item("$phase 0").top, item("$phase 7").top) }
        assertTrue("the name touches the icon", item("mid 0").left - compose.text("СЕРЕДИНА").run { bounds.left + layout.getLineRight(0) } >= 4)
    }

    @Test
    fun `everything is whole on a phone`() = assertWhole()

    @Test
    @Config(qualifiers = "ru-w360dp-h1600dp-mdpi")
    fun `everything is whole on a narrow phone`() = assertWhole()

    @Test
    @Config(fontScale = 1.35f)
    fun `everything is whole with a large font`() = assertWhole()

    private fun assertRanksAreWhole() {
        show()
        val ranks = guide.rankWinrates.map { it.winrate.toString() }
        assertEquals(emptyList<String>(), compose.cutTexts().filter { it in ranks || it in rankNames })
        assertTrue(ranks.map { compose.text(it).bounds }.zipWithNext().all { (one, next) -> one.right < next.left })
    }

    // "43." instead of 43.3
    @Test
    @Config(qualifiers = "ru-w360dp-h2600dp-mdpi", fontScale = 2f)
    fun `the largest font does not cut the ranks`() = assertRanksAreWhole()

    @Test
    @Config(qualifiers = "en-w360dp-h2600dp-mdpi", fontScale = 1.35f)
    fun `the English names of the ranks are whole with a large font`() = assertRanksAreWhole()

    @Test
    fun `the winrates of the ranks are apart and written like the main one`() {
        show()
        val ranks = listOf("43.3", "45.6", "46.5", "46.9", "48.2", "48.8", "50.3").map { compose.text(it).bounds }
        assertTrue(ranks.zipWithNext().all { (one, next) -> one.right + 4 < next.left })
        compose.text("57.9")
    }

    @Test
    fun `ranks that lose have no empty place over them`() {
        show(guide.copy(rankWinrates = guide.rankWinrates.take(6)))
        val gap = compose.text("43.3").bounds.top - compose.text("Про-пики: 6 (50%) · Баны: 5").bounds.bottom
        assertTrue("$gap", gap in 6f..18f)
    }

    @Test
    fun `the items of all the phases stand in columns`() {
        show()
        assertEquals(item("mid 3"), item("early 3").copy(top = item("mid 3").top, bottom = item("mid 3").bottom))
    }

    @Test
    fun `the lines under the winrate are one caption`() {
        show()
        val first = compose.text("Винрейт · 98.2K матчей").bounds
        val second = compose.text("Про-пики: 6 (50%) · Баны: 5").bounds
        assertTrue("${second.top - first.top}", second.top - first.top <= 19)
    }

    @Test
    @Config(qualifiers = "ru-w768dp-h1600dp-mdpi")
    fun `an iPad gives the skills and the items its whole width`() {
        show()
        assertTrue(compose.texts().filter { it.text == "18" }.minOf { it.bounds.right } > 768 * .9f)
        assertTrue("${item("mid 7")}", item("mid 7").right > 768 * .8f)
        assertTrue("the ranks stay beside the winrate", compose.text("43.3").bounds.left > compose.text("Про-пики: 6 (50%) · Баны: 5").bounds.right)
    }
}

private val rankNames = setOf("Рек", "Страж", "Рыц", "Гер", "Лег", "Влас", "Бож", "Herald", "Guard", "Crus", "Archon", "Legend", "Ancient", "Divine")
