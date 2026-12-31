package n7.ad2.games.internal.compose

import android.graphics.Bitmap
import android.icu.text.BreakIterator
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import kotlinx.datetime.LocalDate
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.games.api.NearbyPlayer
import n7.ad2.games.api.PartyFailure
import n7.ad2.games.api.PartyState
import n7.ad2.games.api.Via
import n7.ad2.games.internal.GamesViewModel
import n7.ad2.games.internal.data.GameVO
import n7.ad2.games.internal.games.guess.GuessDay
import n7.ad2.games.internal.games.guess.GuessPlan
import n7.ad2.games.internal.leaderboard.FriendsRecords
import n7.ad2.games.internal.progress.Progress
import n7.ad2.games.leaderboard.Record
import n7.ad2.games.room.GameMode
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val PHONE = "ru-w390dp-h1400dp-mdpi"
/** The largest text of Android, an iPhone stops at 1.35 */
private const val LARGEST = 2f
private const val PAD = "ru-w1050dp-h1400dp-mdpi"

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = PHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
internal class GamesListTest {

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val today = LocalDate(2026, 12, 26)
    private val player = NearbyPlayer("p", "fx-phonebig", Via.WIFI, ip = null, port = 0, deviceAddress = "aa")

    @Test
    fun `on a phone every large card has a row of its own`() {
        list()

        assertThat(card("Мид").top).isAtLeast(card("Викторина-шоу").bottom)
        assertThat(card("Мид").width.value).isWithin(3f).of(358f)
    }

    @Test
    @Config(qualifiers = PAD)
    fun `on a wide screen two large cards stand beside each other and are of one height`() {
        list()

        val (show, mid) = card("Викторина-шоу") to card("Мид")
        assertThat(mid.left).isAtLeast(show.right)
        assertThat(mid.height.value).isWithin(6f).of(show.height.value)
    }

    @Test
    fun `the hero of the day stands right under the challenge of the day`() {
        list()

        val title = compose.onNodeWithText("Вызов дня", substring = true).getUnclippedBoundsInRoot()
        assertThat(card("Кто этот герой?").top).isAtLeast(title.top)
        assertThat(card("Кто этот герой?").bottom).isLessThan(compose.onNodeWithText("ИГРЫ").getUnclippedBoundsInRoot().top)
        compose.onNodeWithText("раз в день", substring = true).assertExists()
        assertThat(compose.texts().map { it.words }.filter { "егодня" in it }).isEmpty()
    }

    @Test
    @Config(qualifiers = PAD)
    fun `on a wide screen the hero of the day has the row of its own`() {
        list()

        assertThat(card("Кто этот герой?").width.value).isWithin(3f).of(1050f - 32f)
        assertThat(card("Мид").left).isAtLeast(card("Викторина-шоу").right)
    }

    @Test
    fun `the card tells how the hero of today was named`() {
        val hidden = GuessPlan.hero(today)
        val others = GuessPlan.heroes.filter { it != hidden }
        list(guess = GuessDay(today, others.take(3) + hidden))

        assertThat(compose.texts().map { it.words.replace('\u00a0', ' ') }).contains("Сегодня угадан: попытка 4 из 8")
    }

    @Test
    fun `the card tells that the hero of today was not named`() {
        list(guess = GuessDay(today, GuessPlan.heroes.filter { it != GuessPlan.hero(today) }.take(8)))

        assertThat(compose.texts().map { it.words }).contains("Сегодня не угадан")
    }

    @Test
    @Config(qualifiers = PAD)
    fun `a picture of a hero on a wide card is not cut to a strip and hangs in the middle`() {
        show { Box(Modifier.width(900.dp)) { BigGameCard(GameVO.Show, records = null, tilt = 0f) {} } }

        val picture = screen()
        // the frame of the card is above the blue field
        val field = 3 until 116
        fun isPaper(x: Int, y: Int) = Color(picture.getPixel(x, y)).run { red > 0.85f && green > 0.8f }
        val inLine = (10 until 380).filter { isPaper(it, 60) }
        // the first picture lies on the left part of the card
        val width = inLine.last() - inLine.first()
        assertWithMessage("the width of a picture 62 dp high").that(width).isIn(80..118)
        val column = field.filter { isPaper((inLine.first() + inLine.last()) / 2, it) }
        val (above, under) = column.first() - field.first to field.last - column.last()
        assertWithMessage("$above over the picture and $under under it").that(above).isIn(under - 2..under + 2)
    }

    @Test
    fun `the names of two small cards are on one line`() {
        list()

        val (left, right) = listOf("Инвокер", "Крестики 9×9").map { compose.onNodeWithText(it, useUnmergedTree = true).getUnclippedBoundsInRoot().top.value }
        // one of the cards is turned a little
        assertThat(left).isWithin(2.5f).of(right)
    }

    @Test
    @Config(fontScale = 1.35f)
    fun `the bar of the level is as long as the words over it`() {
        show { LevelChip(Progress(0)) }

        val words = compose.onNodeWithText("уровень · 0/200").getUnclippedBoundsInRoot()
        val chip = screen()
        val y = words.bottom.value.toInt() + 5
        val bar = (words.left.value.toInt() until chip.width).filter { chip.getPixel(it, y) == BAR }
        assertThat(bar.last().toFloat()).isWithin(2f).of(words.right.value)
    }

    @Test
    fun `the gold on the picture of the lane does not grow with the text`() {
        show {
            Column {
                listOf(1f, 1.35f).forEach { scale ->
                    CompositionLocalProvider(LocalDensity provides Density(1f, scale)) { BigGameCard(GameVO.Mid, records = null, tilt = 0f) {} }
                }
            }
        }

        val (usual, large) = List(2) { compose.onAllNodesWithText("+41", useUnmergedTree = true)[it].getUnclippedBoundsInRoot() }
        assertThat(large.width).isEqualTo(usual.width)
        assertThat(large.height).isEqualTo(usual.height)
    }

    @Test
    @Config(qualifiers = PAD)
    fun `the button of the day is not stretched over a wide screen`() {
        list()

        assertThat(playWidth()).isEqualTo(400.dp)
    }

    @Test
    fun `the button of the day is as wide as its card on a phone`() {
        list()

        assertThat(playWidth()).isEqualTo((390 - 2 * 16 - 2 * 16).dp)
    }

    @Test
    @Config(fontScale = 1.35f)
    fun `the name of the player nearby is read whole`() {
        list(PartyState(nearby = listOf(player)))

        assertThat(compose.texts().single { it.words == "Рядом в сети: fx-\u2060phonebig" }.isCut).isFalse()
    }

    /** Android keeps such a name together by itself, the iPhone breaks a line wherever the rules of the languages let it. */
    @Test
    fun `the name of the player nearby is not broken at its hyphen`() {
        val nearby = PartyState(nearby = listOf(player.copy(name = "fx-pro")))
        show { Column { listOf(nearby, nearby.copy(connecting = true)).forEach { NearbyCard(it, onPlay = {}, onHelp = {}) } } }

        val named = compose.texts().map { it.words }.filter { "fx-" in it }
        assertThat(named).hasSize(3)
        assertThat(named.filter { words -> BreakIterator.getLineInstance().apply { setText(words) }.isBoundary(words.indexOf("fx-") + 3) }).isEmpty()
    }

    @Test
    fun `the number of the players is not torn from their word on a phone of any width`() {
        show {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                (320..440 step 4).forEach { width -> Box(Modifier.width(width.dp)) { NearbyCard(PartyState(nearby = listOf(player)), onPlay = {}, onHelp = {}) } }
            }
        }

        val lines = compose.texts().filter { "игроков" in it.words }.map { text -> text.words.substring(text.getLineStart(text.lineCount - 1)) }
        assertThat(lines.filterNot { "до 6 игроков" in it.replace('\u00a0', ' ') }.distinct()).isEmpty()
    }

    @Test
    @Config(fontScale = 1.35f)
    fun `the lines of the list stand together`() {
        list(PartyState(nearby = listOf(player), failure = PartyFailure.CONNECTION))
        compose.linesStandTogether()
    }

    @Test
    @Config(fontScale = 1.35f)
    fun `the lines of the card of nobody nearby stand together`() {
        list(PartyState())
        compose.linesStandTogether()
    }

    @Test
    @Config(fontScale = 1.35f)
    fun `the lines of the help stand together`() {
        show { PartyHelp(PartyState(hasWifiDirect = false), onJoinManual = {}) }
        compose.linesStandTogether()
        compose.lettersAreInTheMiddle("1", "2", "3")
    }

    @Test
    @Config(fontScale = 1.35f)
    fun `the letters of the players and the level are in the middle of their circles`() {
        val records = FriendsRecords(listOf(record("Gleb", 300), record("Me", 200), record("Olga", 100)), meId = "Me")
        show {
            Column {
                LevelChip(Progress(0))
                BigGameCard(GameVO.Show, records, tilt = 0f) {}
                SmallGameCard(GameVO.XO, records, tilt = 0f) {}
                Avatar("fx", Color.Red)
                StandingRow(7, "Zed", score = 100, isMe = false, color = Color.Red)
            }
        }

        compose.lettersAreInTheMiddle("1", "G", "O", "F", "Z")
    }

    @Test
    @Config(fontScale = LARGEST)
    fun `the letters of the largest text are whole in their circles`() {
        val records = FriendsRecords(listOf(record("Gleb", 300), record("Me", 200), record("Olga", 100)), meId = "Me")
        show {
            Column {
                LevelChip(Progress(52_345))
                SmallGameCard(GameVO.XO, records, tilt = 0f) {}
                Avatar("fx", Color.Red)
                StandingRow(7, "Zed", score = 100, isMe = false, color = Color.Red)
            }
        }

        compose.lettersAreInTheMiddle("43", "G", "O", "F", "Z")
        assertThat(compose.texts().single { it.words == "43" }.lineCount).isEqualTo(1)
    }

    @Test
    @Config(qualifiers = "ru-w360dp-h1400dp-mdpi", fontScale = 1.35f)
    fun `the name of the player nearby is read whole on a small phone`() {
        list(PartyState(nearby = listOf(player)))

        assertThat(compose.texts().single { it.words == "Рядом в сети: fx-\u2060phonebig" }.isCut).isFalse()
    }

    @Test
    @Config(qualifiers = "ru-w734dp-h372dp-land-mdpi")
    fun `the address of a friend can be reached on a phone on its side`() {
        show { PartyHelp(PartyState(), onJoinManual = {}) }

        val button = compose.onNodeWithText("Подключиться")
        compose.onNode(hasScrollAction()).performTouchInput { swipeUp() }
        compose.mainClock.advanceTimeBy(1_000)
        assertThat(button.getUnclippedBoundsInRoot().bottom).isAtMost(372.dp)
        assertThat(button.getUnclippedBoundsInRoot().height).isAtLeast(40.dp)
    }

    @Test
    fun `the list is not built anew while the menu moves it down`() {
        var reads = 0
        val games = object : AbstractList<GameVO>() {
            override val size = GameVO.all.size
            override fun get(index: Int) = GameVO.all[index].also { reads++ }
        }
        var top by mutableStateOf(0)
        show {
            Box(Modifier.layout { measurable, constraints ->
                val list = measurable.measure(constraints.copy(maxHeight = constraints.maxHeight - top, minHeight = 0))
                layout(list.width, list.height) { list.place(0, top) }
            }) { GamesList(games, emptyMap(), Progress(0), GuessDay(today), online = false, onGameClicked = {}, header = {}) }
        }
        val built = reads
        assertThat(built).isGreaterThan(0)

        repeat(5) {
            top += 8
            Snapshot.sendApplyNotifications()
            compose.mainClock.advanceTimeByFrame()
        }
        assertThat(compose.onNodeWithText("Мид").getUnclippedBoundsInRoot().top).isGreaterThan(40.dp)
        assertThat(reads).isEqualTo(built)
    }

    private fun record(name: String, score: Int) = Record(name, name, "show", GameMode.SOLO, score, achievedAt = 0)

    private fun card(title: String) = compose.onNodeWithText(title).getUnclippedBoundsInRoot()

    /** The words of the button with its 12 dp at the sides */
    private fun playWidth(): Dp = 24.dp + compose.onNodeWithText("Играть", useUnmergedTree = true).getUnclippedBoundsInRoot().width

    private fun screen(): Bitmap = compose.onRoot().captureToImage().asAndroidBitmap().copy(Bitmap.Config.ARGB_8888, false)

    private fun list(party: PartyState? = null, guess: GuessDay = GuessDay(today)) = show {
        GamesList(
            games = GameVO.all,
            records = emptyMap(),
            progress = Progress(0),
            guess = guess,
            online = party != null,
            onGameClicked = {},
            header = {
                if (party != null) NearbyCard(party, onPlay = {}, onHelp = {})
                DailyCard(GamesViewModel.DailyCard(today, result = null, streak = 0), online = party != null, onClick = {})
            },
        )
    }

    /** The search for the players never stops. */
    private fun show(screen: @Composable () -> Unit) {
        compose.mainClock.autoAdvance = false
        compose.setContent { AppTheme(isDarkTheme = true) { screen() } }
        compose.mainClock.advanceTimeBy(1_000)
    }

    private companion object {
        val BAR = Color(0xFF45474D).toArgb()
    }
}
