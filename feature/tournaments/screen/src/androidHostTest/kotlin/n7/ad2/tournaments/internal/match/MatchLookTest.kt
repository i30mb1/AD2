package n7.ad2.tournaments.internal.match

import android.graphics.Bitmap
import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.WindowInsets
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.core.graphics.Insets
import androidx.core.view.WindowInsetsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.IOException
import kotlin.math.abs
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.core.ui.compose.appColorDark
import n7.ad2.tournaments.domain.model.DetailsPlayer
import n7.ad2.tournaments.domain.model.DetailsTeam
import n7.ad2.tournaments.domain.model.DraftHero
import n7.ad2.tournaments.domain.model.Forecast
import n7.ad2.tournaments.domain.model.GameMap
import n7.ad2.tournaments.domain.model.MapPlayer
import n7.ad2.tournaments.domain.model.MatchDetails
import n7.ad2.tournaments.domain.model.MatchStatus
import n7.ad2.tournaments.domain.model.PastMatch
import n7.ad2.tournaments.internal.boundsOf
import n7.ad2.tournaments.internal.details
import n7.ad2.tournaments.internal.isCut
import n7.ad2.tournaments.internal.layoutOf
import n7.ad2.tournaments.internal.screen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val CLOCK = 47
private const val CAMERA = 59

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "ru-w390dp-h763dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
internal class MatchLookTest {

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val draft = List(5) { DraftHero("Pick $it", "", isPick = true, isLeft = true) } + List(7) { DraftHero("Ban $it", "", isPick = false, isLeft = true) }
    private val live = details(scoreLeft = 1, twitchChannel = "dota2ti").copy(
        left = team("Froglings"),
        right = team("CyberHero"),
        maps = listOf(game(1, isLeft = true), game(2, isLeft = false), game(3, isLeft = null)),
    )

    private val player = MapPlayer("Weathermaker", "Axe", "", level = 25, kills = 12, deaths = 3, assists = 24, gpm = 612, xpm = 700, netWorth = 0, itemIconUrls = List(6) { "" }, isLeft = true)

    private fun team(name: String) = DetailsTeam(name, "", rating = 1015, position = 43, players = List(5) { DetailsPlayer("$name $it", null, null, isCaptain = it == 0, kda = null) })
    private fun game(number: Int, isLeft: Boolean?) = GameMap(number, isFinished = isLeft != null, winnerIsLeft = isLeft, 0, 0, 0, draft, emptyList())

    private fun show(match: MatchDetails = live, clock: Int = 0, camera: Int = 0) = show(MatchViewModel.State.Content(match), clock, camera)

    private fun show(state: MatchViewModel.State, clock: Int = 0, camera: Int = 0) {
        val insets = WindowInsetsCompat.Builder()
            .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, clock, 0, 0))
            .setInsets(WindowInsetsCompat.Type.displayCutout(), Insets.of(camera, 0, camera, 0))
            .build()
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.WindowInsets(insets)) {
                AppTheme(isDarkTheme = true) { Box(Modifier.background(AppTheme.color.background)) { MatchScreen(state, {}, {}, {}) } }
            }
        }
    }

    /** The finger moves slowly, so the page stops where it is left. */
    private fun scroll(by: Int) {
        compose.onNode(hasScrollAction()).performTouchInput {
            val slop = viewConfiguration.touchSlop
            swipe(Offset(5f, height - 5f), Offset(5f, height - 5f - by - slop), durationMillis = 3000)
        }
        compose.waitForIdle()
    }

    @Test
    @Config(fontScale = 1.35f)
    fun `who won a game is read on its tab`() {
        show()
        val tab = compose.onNodeWithText("Игра 2").getUnclippedBoundsInRoot()
        assertFalse(compose.isCut("Игра 2"))
        val name = compose.boundsOf("Идёт")
        assertFalse(compose.isCut("Идёт"))
        assertTrue("$name is not inside of $tab", name.top >= tab.top && name.bottom <= tab.bottom)
    }

    @Test
    fun `all the bans are on the screen of a phone`() {
        show()
        val bans = (0 until 7).map { index -> compose.onAllNodesWithContentDescription("Ban $index")[0].getUnclippedBoundsInRoot() }
        assertEquals(List(7) { 26f }, bans.map { it.width.value })
        assertTrue("${bans.last()}", bans.last().right <= (390 - 12 - 14).dp)
    }

    @Test
    fun `the mark of the captain is not higher than the name`() {
        show()
        assertTrue(compose.onAllNodesWithText("C", useUnmergedTree = true)[0].getUnclippedBoundsInRoot().height <= 18.dp)
    }

    @Test
    @Config(fontScale = 1.8f)
    fun `the largest text of Android fits into the rows of the players`() {
        val player = live.copy(maps = emptyList(), left = live.left.copy(players = listOf(DetailsPlayer("Bob", null, null, false, null))))
        show(player)
        compose.onNode(hasScrollAction()).performScrollToNode(hasText("Bob"))
        assertFalse(compose.isCut("Bob"))
    }

    @Test
    @Config(fontScale = 1.35f)
    fun `a long name of one word gets smaller, one of two words takes two lines`() {
        show(live.copy(left = team("Weathermakers"), right = team("Yangon Galacticos"), maps = emptyList()))
        assertEquals(1, compose.layoutOf("Weathermakers").lineCount)
        assertFalse(compose.isCut("Weathermakers"))
        assertFalse(compose.isCut("Yangon Galacticos"))
        assertTrue("the badge is not touched", compose.onAllNodesWithText("Weathermakers", useUnmergedTree = true)[0].getUnclippedBoundsInRoot().right <= ((390 - 124) / 2 - 4).dp)
    }

    @Test
    fun `a word instead of a score is not in the font of the numbers`() {
        show(live.copy(technicalScore = "П:ТЛ"))
        assertNotEquals(compose.layoutOf("0 : 0").layoutInput.style.fontFamily, compose.layoutOf("П:ТЛ").layoutInput.style.fontFamily)
    }

    @Test
    @Config(fontScale = 1.35f)
    fun `the state of a match is one line under the score`() {
        show(live.copy(status = MatchStatus.FINISHED))
        assertEquals(1, compose.layoutOf("ЗАВЕРШЁН · BO3").lineCount)
        assertFalse(compose.isCut("ЗАВЕРШЁН · BO3"))
    }

    @Test
    @Config(qualifiers = "ru-w360dp-h740dp-mdpi", fontScale = 2f)
    fun `the badge of a live match is whole with the largest text of Android`() {
        show()
        assertFalse(compose.isCut("LIVE · BO3"))
    }

    @Test
    @Config(qualifiers = "ru-w360dp-h740dp-mdpi", fontScale = 2f)
    fun `the state of a finished match is whole with the largest text of Android`() {
        show(live.copy(status = MatchStatus.FINISHED))
        assertFalse(compose.isCut("ЗАВЕРШЁН · BO3"))
    }

    @Test
    @Config(fontScale = 1.5f)
    fun `each of five games has its number`() {
        show(live.copy(maps = List(5) { game(it + 1, isLeft = true) }))
        assertEquals(emptyList<Int>(), (1..5).filter { compose.isCut("Игра $it") })
    }

    @Test
    fun `the experience of a player is read whole after the gold`() {
        show(live.copy(forecast = null, maps = listOf(game(1, isLeft = null).copy(draft = emptyList(), players = listOf(player)))))
        assertFalse(compose.isCut("612 GPM · 700 XPM"))
    }

    @Test
    @Config(fontScale = 1.35f)
    fun `the name of a player is read whole when the letters are large`() {
        show(live.copy(forecast = null, maps = listOf(game(1, isLeft = null).copy(draft = emptyList(), players = listOf(player)))))
        assertFalse(compose.isCut("Weathermaker"))
        assertFalse(compose.isCut("612 GPM · 700 XPM"))
    }

    @Test
    @Config(qualifiers = "ru-w375dp-h667dp-mdpi")
    fun `the players are read whole and in the same letters on a phone of 375`() = playersAreWhole()

    @Test
    fun `the players are read whole and in the same letters on a phone of 390`() = playersAreWhole()

    @Test
    @Config(qualifiers = "ru-w402dp-h874dp-mdpi")
    fun `the players are read whole and in the same letters on a phone of 402`() = playersAreWhole()

    @Test
    @Config(qualifiers = "ru-w430dp-h932dp-mdpi")
    fun `the players are read whole and in the same letters on a phone of 430`() = playersAreWhole()

    @Test
    @Config(qualifiers = "ru-w375dp-h667dp-mdpi", fontScale = 0.85f)
    fun `the players are read whole and in the same letters when the letters are small`() = playersAreWhole()

    private fun playersAreWhole() {
        val players = listOf(
            player.copy(nick = "waveformn", kills = 3, deaths = 6, assists = 22, gpm = 339, xpm = 488),
            player.copy(nick = "Weathermaker", kills = 12, deaths = 13, assists = 24, gpm = 612, xpm = 700),
            player.copy(nick = "Bob", kills = 0, deaths = 1, assists = 2, gpm = 888, xpm = 948),
        )
        show(live.copy(forecast = null, maps = listOf(game(1, isLeft = null).copy(draft = emptyList(), players = players))))
        assertEquals(emptyList<String>(), players.map { it.nick }.filter { compose.isCut(it) })
        // the digits are of one width, so the lines of the same letters are too
        val widths = players.map { compose.layoutOf("${it.gpm} GPM · ${it.xpm} XPM").multiParagraph.maxIntrinsicWidth }
        assertEquals("$widths", 1, widths.distinct().size)
    }

    @Test
    fun `the names of the forecast are read whole beside the draw`() = forecastIsWhole()

    @Test
    @Config(fontScale = 1.35f)
    fun `the names of the forecast are read whole when the letters are large`() = forecastIsWhole()

    private fun forecastIsWhole() {
        show(live.copy(left = team("Weathermakers"), right = team("Yangon Galacticos"), maps = emptyList(), forecast = Forecast(leftPercent = 48, drawPercent = 22, rightPercent = 30)))
        assertFalse(compose.isCut("Weathermakers", index = 1))
        assertFalse(compose.isCut("Yangon Galacticos", index = 1))
        assertFalse(compose.isCut("Ничья 22%"))
    }

    @Test
    fun `nothing of the header is seen behind the clock`() {
        show(clock = CLOCK)
        scroll(by = 70)
        val button = compose.onNodeWithContentDescription("Назад").getUnclippedBoundsInRoot()
        assertTrue("$button is not under the clock", button.top.value < CLOCK)
        val screen = compose.screen()
        // the glow is dithered, a line of it is a step or two of one color
        val spread = (0 until CLOCK).maxOf { y -> (0 until 390).map { x -> Color.green(screen.getPixel(x, y)) }.let { it.max() - it.min() } }
        assertTrue("something is seen there: $spread", spread <= 3)
        assertNotEquals("the glow of a live match goes on under the clock", appColorDark.background.toArgb(), screen.getPixel(5, CLOCK / 2))
        assertTrue("there is no edge under the clock", redStep(screen) <= 3)
    }

    private fun redStep(screen: Bitmap) = abs(Color.red(screen.getPixel(1, CLOCK - 1)) - Color.red(screen.getPixel(1, CLOCK)))

    @Test
    fun `under the header the clock is over a plain background`() {
        show(live.copy(headToHead = List(15) { PastMatch(0, "DreamLeague", "Froglings", "", "CyberHero", "", 2, 1) }), clock = CLOCK)
        repeat(3) { scroll(by = 400) }
        val screen = compose.screen()
        assertEquals(setOf(appColorDark.background.toArgb()), (0 until CLOCK).flatMap { y -> (0 until 390).map { x -> screen.getPixel(x, y) } }.toSet())
    }

    @Test
    @Config(qualifiers = "ru-w734dp-h372dp-land-mdpi")
    fun `on a lying phone the glow goes under the camera and the words do not`() {
        show(camera = CAMERA)
        val screen = compose.screen()
        listOf(1, 732).forEach { assertNotEquals("the edge $it is empty", appColorDark.background.toArgb(), screen.getPixel(it, 5)) }
        assertTrue(compose.onNodeWithContentDescription("Назад").getUnclippedBoundsInRoot().left >= (CAMERA + 10).dp)
        assertTrue(compose.boundsOf("ИГРЫ").left >= (CAMERA + 12).dp)
    }

    @Test
    @Config(qualifiers = "ru-w734dp-h372dp-land-mdpi")
    fun `on a lying phone the games are seen under the header`() {
        show(camera = CAMERA)
        assertTrue("${compose.boundsOf("Игра 1")}", compose.boundsOf("Игра 1").bottom <= 340.dp)
        assertTrue(compose.onNodeWithText("Смотреть трансляцию").getUnclippedBoundsInRoot().right <= (734 - CAMERA).dp)
    }

    @Test
    @Config(qualifiers = "ru-w734dp-h372dp-land-mdpi")
    fun `the way back is beside the camera when the page does not come`() {
        show(MatchViewModel.State.Error(IOException("no internet")), camera = CAMERA)
        assertTrue(compose.onNodeWithContentDescription("Назад").getUnclippedBoundsInRoot().left >= (CAMERA + 10).dp)
    }

    @Test
    @Config(qualifiers = "ru-w1024dp-h768dp-land-mdpi")
    fun `on a lying iPad the page is not wider than the eyes read`() {
        show()
        assertEquals((1024 - 840) / 2f + 4, compose.boundsOf("ИГРЫ").left.value - 12, 1f)
        assertEquals(840f, compose.onNodeWithText("Смотреть трансляцию").getUnclippedBoundsInRoot().width.value, 1f)
    }
}
