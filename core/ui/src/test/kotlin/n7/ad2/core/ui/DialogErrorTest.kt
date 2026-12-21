package n7.ad2.core.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import n7.ad2.core.ui.compose.AppTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The error dialog says in words that something failed, shows what exactly and can be closed with its button. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DialogErrorTest {

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `the dialog has a title in plain words and shows the error under it`() {
        compose.setContent { AppTheme(isDarkTheme = true) { ErrorDialogContent("java.net.UnknownHostException", onCloseClicked = {}) } }

        compose.onNodeWithText(compose.activity.getString(R.string.ui_error_title)).assert(isHeading())
        compose.onNodeWithText("java.net.UnknownHostException").assertIsDisplayed()
    }

    @Test
    fun `the button closes the dialog`() {
        var closed = 0
        compose.setContent { AppTheme(isDarkTheme = true) { ErrorDialogContent("error", onCloseClicked = { closed++ }) } }

        compose.onNodeWithText(compose.activity.getString(R.string.ui_close)).performClick()

        assertEquals(1, closed)
    }
}
