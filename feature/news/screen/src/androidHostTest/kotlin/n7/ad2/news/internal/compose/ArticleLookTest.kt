package n7.ad2.news.internal.compose

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.WindowInsets
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import androidx.core.graphics.Insets
import androidx.core.view.WindowInsetsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.core.ui.compose.appColorDark
import n7.ad2.items.domain.model.ArticleBlock
import n7.ad2.items.domain.model.ArticleText
import n7.ad2.news.internal.ArticleViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val TITLE = "Valve добавила в Dota 2 нового героя Bex & Bogg"
private const val CLOCK = 47
private const val CAMERA = 59

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "ru-w390dp-h763dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
internal class ArticleLookTest {

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val text = "Анонс опубликован на официальном сайте игры. По лору, Бекс — младшая ведьма второго ранга. ".repeat(6)
    private val header = ArticleViewModel.Header(TITLE, imageUrl = "", source = "PlayGround.ru", date = "10 декабря 2026", author = "Александр Константинов", isOfficial = false, url = "https://steam/1")
    private val background = appColorDark.background.toArgb()

    private fun show(clock: Int = 0, camera: Int = 0) {
        val insets = WindowInsetsCompat.Builder()
            .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, clock, 0, 0))
            .setInsets(WindowInsetsCompat.Type.displayCutout(), Insets.of(camera, 0, camera, 0))
            .build()
        val blocks = List(6) { ArticleBlock.Paragraph(listOf(ArticleText("$it $text"))) }
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.WindowInsets(insets)) {
                AppTheme(isDarkTheme = true) { ArticleScreen(ArticleViewModel.State(header, blocks, isLoading = false, isError = false), {}, {}) }
            }
        }
    }

    private fun screen(): Bitmap = compose.onRoot().captureToImage().asAndroidBitmap().copy(Bitmap.Config.ARGB_8888, false)
    private fun bounds(text: String) = compose.onNodeWithText(text).getUnclippedBoundsInRoot()

    /** The finger moves slowly, so the page stops where it is left. */
    private fun scroll(by: Int) {
        compose.onNode(hasScrollAction()).performTouchInput {
            val slop = viewConfiguration.touchSlop
            swipe(Offset(5f, 700f), Offset(5f, 700f - by - slop), durationMillis = 3000)
        }
        compose.waitForIdle()
    }

    @Test
    @Config(qualifiers = "ru-w734dp-h372dp-land-mdpi")
    fun `on a lying phone the title is seen under the picture`() {
        show(camera = CAMERA)
        assertTrue("${bounds(TITLE)} is under the screen", bounds(TITLE).bottom <= 372.dp)
    }

    @Test
    @Config(qualifiers = "ru-w734dp-h372dp-land-mdpi")
    fun `the picture goes under the camera and the words do not`() {
        show(camera = CAMERA)
        val screen = screen()
        listOf(1, 732).forEach { assertNotEquals("the edge $it is empty", background, screen.getPixel(it, 90)) }
        assertEquals((CAMERA + 16).toFloat(), bounds(TITLE).left.value, 1f)
        assertTrue(compose.onNodeWithContentDescription("Назад").getUnclippedBoundsInRoot().left >= (CAMERA + 12).dp)
        assertTrue(compose.onNodeWithContentDescription("Поделиться").getUnclippedBoundsInRoot().right <= (734 - CAMERA - 12).dp)
    }

    @Test
    fun `a picture that is not here is not an empty hole`() {
        show()
        val screen = screen()
        val colors = (0 until 390).map { screen.getPixel(it, 390 * 9 / 16 / 2) }.toSet()
        assertTrue("only $colors", colors.size > 1)
    }

    @Test
    @Config(qualifiers = "ru-w1024dp-h768dp-land-mdpi")
    fun `on a lying iPad a line is not longer than the eyes read`() {
        show()
        assertEquals(720f, bounds("0 $text").width.value, 1f)
        compose.onNode(hasScrollAction()).performScrollToNode(hasText("ОТКРЫТЬ ОРИГИНАЛ"))
        assertEquals(720f, bounds("ОТКРЫТЬ ОРИГИНАЛ").width.value, 1f)
    }

    @Test
    @Config(fontScale = 1.35f)
    fun `the date and the author are read whole beside or under the source`() {
        show()
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText("10 декабря 2026 · Александр Константинов").performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        assertFalse(layouts.single().run { didOverflowHeight || isLineEllipsized(0) })
    }

    @Test
    fun `words are never seen behind the clock`() {
        show(clock = CLOCK)
        // the picture is under the clock on purpose
        assertNotEquals(background, screen().getPixel(200, 200))
        // to where the title begins to go under the clock
        scroll(by = 240)
        val title = bounds(TITLE)
        assertTrue("$title is not under the clock", title.top.value < CLOCK && title.bottom.value > CLOCK)
        val screen = screen()
        val seen = (0 until CLOCK).flatMap { y -> (0 until 390).map { x -> screen.getPixel(x, y) } }.toSet()
        assertEquals(setOf(background), seen)
    }
}
