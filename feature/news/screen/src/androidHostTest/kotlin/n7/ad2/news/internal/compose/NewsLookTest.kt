package n7.ad2.news.internal.compose

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.news.api.NewsFilter
import n7.ad2.news.api.NewsVO
import n7.ad2.news.internal.LoadedPosts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val FIRST = "Valve добавила в Dota 2 нового героя Bex & Bogg - дуэт ведьмы и пожирателя миров"
private const val SECOND = "Dota 2 получила продолжение \"Тёмного карнавала\" - обновление 7.42 уже в игре"

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "ru-w390dp-h763dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
internal class NewsLookTest {

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun show() {
        val posts = listOf(FIRST, SECOND).map { NewsVO(it, it, imageUrl = "", source = "Valve", date = "8 дек", isOfficial = true) }
        compose.setContent { AppTheme(isDarkTheme = true) { NewsScreen(LoadedPosts(posts, onEndNear = {}), NewsFilter.ALL, {}, {}, openPart = { 1f }) } }
    }

    private fun bounds(text: String) = compose.onNodeWithText(text, useUnmergedTree = true).getUnclippedBoundsInRoot()

    private fun isCut(text: String): Boolean {
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText(text, useUnmergedTree = true).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        return layouts.single().let { it.didOverflowHeight || it.isLineEllipsized(it.lineCount - 1) }
    }

    @Test
    fun `a title of three lines is read whole`() {
        show()
        assertFalse(isCut(SECOND))
    }

    @Test
    @Config(fontScale = 1.35f)
    fun `large letters of a title do not touch the source under it`() {
        show()
        assertTrue("${bounds(SECOND)} touches ${bounds("Valve · 8 дек")}", bounds("Valve · 8 дек").top - bounds(SECOND).bottom >= 4.dp)
    }

    @Test
    @Config(qualifiers = "ru-w734dp-h372dp-land-mdpi")
    fun `on a lying phone the first title is seen at once`() {
        show()
        assertTrue("${bounds(FIRST)} is under the screen", bounds(FIRST).bottom <= 372.dp)
    }

    @Test
    @Config(qualifiers = "ru-w1024dp-h768dp-land-mdpi")
    fun `on a lying iPad the posts are not wider than the eyes read`() {
        show()
        assertEquals(840f, compose.onNodeWithText(SECOND).getUnclippedBoundsInRoot().width.value, 1f)
        assertTrue("${bounds(FIRST)} is under the screen", bounds(FIRST).bottom <= 768.dp)
    }

    @Test
    @Config(qualifiers = "ru-w768dp-h1024dp-mdpi")
    fun `on an upright iPad the first picture stays large`() {
        show()
        assertEquals(744f, compose.onNodeWithText(SECOND).getUnclippedBoundsInRoot().width.value, 1f)
        assertTrue("the title is under the picture", bounds(FIRST).top > (744 * 9 / 16).dp)
    }

    @Test
    fun `a picture that is not here is not an empty hole`() {
        show()
        compose.waitForIdle()
        val row = compose.onNodeWithText(SECOND).getUnclippedBoundsInRoot()
        val screen = compose.onRoot().captureToImage().asAndroidBitmap().copy(Bitmap.Config.ARGB_8888, false)
        val middle = row.top.value.toInt() + 8 + 31
        val colors = (0 until 112).map { screen.getPixel(row.left.value.toInt() + 8 + it, middle) }.toSet()
        assertTrue("only $colors", colors.size > 1)
    }
}
