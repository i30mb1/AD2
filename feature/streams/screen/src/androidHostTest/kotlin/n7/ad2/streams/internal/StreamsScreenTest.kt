package n7.ad2.streams.internal

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import java.io.IOException
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.streams.api.StreamsList
import n7.ad2.streams.internal.data.Pagination
import n7.ad2.streams.internal.data.Stream
import n7.ad2.streams.internal.data.Streams
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xhdpi")
internal class StreamsScreenTest {

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val opened = mutableListOf<String>()
    private val asked = mutableListOf<String>()
    private var isOnline = true

    private fun show() {
        val viewModel = StreamsViewModel { first, after, language ->
            asked += "$first $after $language"
            if (!isOnline) throw IOException("no internet")
            val from = after.ifEmpty { "0" }.toInt()
            Streams(List(first) { Stream(title = "Title ${from + it}", userLogin = "login${from + it}", userName = "Name ${from + it}") }, Pagination("${from + first}"))
        }
        compose.setContent { AppTheme(isDarkTheme = true) { StreamsList(viewModel, onStream = { opened += it }) } }
    }

    private fun scrollTo(index: Int) = compose.onNode(hasScrollToIndexAction()).performScrollToIndex(index)

    @Test
    fun `a stream is opened by the login`() {
        show()
        compose.onNodeWithText("Name 0").performClick()
        compose.onNodeWithText("Name 2").performClick()
        assertEquals(listOf("login0", "login2"), opened)
    }

    @Test
    fun `the next streams are loaded before the end is seen`() {
        show()
        scrollTo(40)
        compose.waitForIdle()
        assertEquals(listOf("99  null"), asked)

        scrollTo(75)
        compose.waitForIdle()
        assertEquals(listOf("99  null", "33 99 null"), asked)

        scrollTo(131)
        compose.onNodeWithText("Name 130").assertIsDisplayed()
    }

    @Test
    fun `a language has its own list and the list starts from the beginning`() {
        show()
        compose.onNodeWithText("Russian").performClick()
        compose.waitForIdle()
        assertEquals(listOf("99  null", "99  ru"), asked)
    }

    @Test
    fun `without the internet the list tells about it and can be asked for again`() {
        isOnline = false
        show()
        compose.onNodeWithText("no internet").assertIsDisplayed()

        isOnline = true
        compose.onNodeWithText("Retry").performClick()
        compose.onNodeWithText("no internet").assertDoesNotExist()
        compose.onNodeWithText("Name 0").assertIsDisplayed()
    }
}
