package n7.ad2.hero.page.internal.pager

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import n7.ad2.AppLocale
import n7.ad2.core.ui.compose.AppTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The language is told with color, a screen reader has to hear it too. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
internal class LocaleToggleTest {

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `the language the responses are in is the selected one`() {
        compose.setContent { AppTheme(isDarkTheme = true) { LocaleToggle(AppLocale.English, onLocaleChange = {}) } }

        compose.onNodeWithText("EN").assertIsSelected()
        compose.onNodeWithText("RU").assertIsNotSelected()
    }
}
