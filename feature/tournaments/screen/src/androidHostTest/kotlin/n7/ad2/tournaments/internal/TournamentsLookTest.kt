package n7.ad2.tournaments.internal

import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.datetime.LocalDate
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.tournaments.domain.model.MatchStatus
import n7.ad2.tournaments.domain.model.MatchTeam
import n7.ad2.tournaments.domain.model.TournamentMatch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "ru-w390dp-h763dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
internal class TournamentsLookTest {

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun show(vararg matches: TournamentMatch) {
        val state = TournamentsViewModel.State.Content(matches.toList(), LocalDate(2026, 12, 26))
        compose.setContent { AppTheme(isDarkTheme = true) { Box(Modifier.background(AppTheme.color.background)) { TournamentsScreen(state, {}, {}, openPart = { 1f }) } } }
    }

    private fun next(left: String, right: String, id: Int = 1) = match(id).copy(team1 = MatchTeam(left, ""), team2 = MatchTeam(right, ""))
    private val live = match(9, MatchStatus.LIVE).copy(time = "Игра 3/3 · +0:00")

    @Test
    @Config(fontScale = 1.5f)
    fun `every filter is read whole`() {
        show(live)
        assertEquals(emptyList<String>(), listOf("Все", "Скоро", "Завершены").filter { compose.boundsOf(it).width.value + 1 < compose.layoutOf(it).multiParagraph.maxIntrinsicWidth })
        assertTrue(compose.boundsOf("Завершены").right <= (390 - 12 - 12).dp)
    }

    @Test
    @Config(fontScale = 1.35f)
    fun `the badge of a live match has its word inside`() {
        compose.setContent { AppTheme(isDarkTheme = true) { Box(Modifier.background(AppTheme.color.background)) { LiveBadge("LIVE") } } }
        assertFalse(compose.isCut("LIVE"))
        assertEquals("the letters are in the middle of the badge", 0f, marginsOfLetters(), 2f)
    }

    /** How much more room there is over the white letters than under them. */
    private fun marginsOfLetters(): Float {
        val screen = compose.screen()
        val word = compose.boundsOf("LIVE")
        val x = word.left.value.toInt()..word.right.value.toInt()
        val red = (0 until screen.height).filter { Color.red(screen.getPixel(4, it)) > 200 }
        val white = (0 until screen.height).filter { y -> x.any { Color.green(screen.getPixel(it, y)) > 150 } }
        return ((white.first() - red.first()) - (red.last() - white.last())).toFloat()
    }

    @Test
    fun `the logos of a live match are level when only one name takes two lines`() {
        show(live.copy(team1 = MatchTeam("Yangon Galacticos", ""), team2 = MatchTeam("CyberHero", "")))
        assertEquals(2, compose.layoutOf("Yangon Galacticos").lineCount)
        assertEquals(compose.boundsOf("CyberHero").top.value, compose.boundsOf("Yangon Galacticos").top.value, .6f)
    }

    @Test
    fun `a name of a live match has the whole width of its half`() {
        show(live.copy(team1 = MatchTeam("Legends Gaming", "")))
        assertEquals((390 - 12 * 2 - 16 * 2 - 96) / 2, compose.layoutOf("Legends Gaming").layoutInput.constraints.maxWidth)
    }

    @Test
    @Config(qualifiers = "ru-w360dp-h740dp-mdpi", fontScale = 2f)
    fun `nothing is cut with the largest text of Android`() {
        show(live.copy(team2 = MatchTeam("CyberHero", "")), next("Team", "TBD").copy(startSeconds = 1798290000))
        assertFalse(compose.isCut("CyberHero"))
        assertFalse(compose.isCut("ИГРА 3/3\n+0:00"))
        val time = compose.onAllNodesWithText(":", substring = true, useUnmergedTree = true).fetchSemanticsNodes().map { it.config[SemanticsProperties.Text].single().text }.single { it.length == 5 }
        assertFalse("$time is cut", compose.isCut(time))
    }

    @Test
    fun `a long name takes the room a short one does not need`() {
        show(next("Legends Gaming", "TBD"), next("TBR", "Yellow Submarine", id = 2))
        listOf("Legends Gaming", "TBD", "TBR", "Yellow Submarine").forEach {
            assertFalse(it, compose.isCut(it))
            assertEquals(it, 1, compose.layoutOf(it).lineCount)
        }
    }

    @Test
    @Config(fontScale = 1.35f)
    fun `two long names take the second line`() {
        show(next("Direborn Esports", "Yangon Galacticos"), next("V", "Yellow Submarine", id = 2), next("RISE", "Natus Vincere", id = 3))
        listOf("Direborn Esports", "Yangon Galacticos", "V", "Yellow Submarine", "RISE", "Natus Vincere").forEach { assertFalse(it, compose.isCut(it)) }
    }

    @Test
    @Config(fontScale = 1.35f)
    fun `the time of a finished match is seen after a long tournament`() {
        show(match(1, MatchStatus.FINISHED).copy(tournament = "EPL World Series: Southeast Asia Season 21", time = "10 час. назад", score = "2:0"))
        assertFalse(compose.isCut("EPL World Series: Southeast Asia Season 21 · 10\u00A0час.\u00A0назад"))
    }

    @Test
    fun `the time of a finished match is never torn between two lines`() {
        show(*Array(7) { match(it, MatchStatus.FINISHED).copy(tournament = "European Pro League Season " + "3".repeat(it * 2 + 1), time = "4 час. назад", score = "2:0") })
        val captions = compose.onAllNodesWithText("назад", substring = true, useUnmergedTree = true).fetchSemanticsNodes().map { it.config[SemanticsProperties.Text].single().text }
        assertEquals(7, captions.size)
        assertEquals(emptyList<String>(), captions.filter { text -> compose.layoutOf(text).run { getLineForOffset(text.lastIndexOf('4')) != getLineForOffset(text.lastIndex) } })
    }

    @Test
    fun `a row of an upcoming match is as high as before`() {
        show(next("Team", "TBD"))
        assertEquals(65f, compose.onNodeWithText("TBD").getUnclippedBoundsInRoot().height.value, 1f)
    }

    @Test
    fun `a word instead of a score is not in the font of the numbers and stays away from the rail`() {
        show(match(1, MatchStatus.FINISHED).copy(score = "П:ТЛ"), match(2, MatchStatus.FINISHED).copy(score = "2:1"))
        val word = compose.layoutOf("П:ТЛ")
        val score = compose.layoutOf("2:1")
        assertNotEquals(score.layoutInput.style.fontFamily, word.layoutInput.style.fontFamily)
        assertTrue("the letters are larger than the numbers", word.size.height <= score.size.height)
        assertTrue("${compose.boundsOf("П:ТЛ")}", compose.boundsOf("П:ТЛ").right <= (12 + 54 - 4).dp)
    }

    @Test
    fun `the game and its time are one caption`() {
        show(live)
        assertTrue(compose.boundsOf("ИГРА 3/3\n+0:00").height <= 36.dp)
    }

    @Test
    @Config(qualifiers = "ru-w1024dp-h768dp-land-mdpi")
    fun `on a lying iPad the two teams stand together`() {
        show(next("Team", "TBD"), live)
        assertEquals((1024 - 840) / 2f, compose.boundsOf("Все").left.value - 12, 1f)
        assertEquals(840f - 54 - 14 - 8, compose.onNodeWithText("TBD").getUnclippedBoundsInRoot().width.value, 1f)
    }
}
