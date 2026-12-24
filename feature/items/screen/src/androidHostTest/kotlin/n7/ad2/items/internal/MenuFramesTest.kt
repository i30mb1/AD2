package n7.ad2.items.internal

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composer
import androidx.compose.runtime.CompositionTracer
import androidx.compose.runtime.InternalComposeTracingApi
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.items.internal.model.ItemUI
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The menu slides over the items: every frame moves the list under the status bar, none of them builds it anew. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
internal class MenuFramesTest {

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @OptIn(InternalComposeTracingApi::class)
    @Test
    fun `a moving menu does not recompose the items`() {
        val items = listOf(ItemUI.Header("Magical")) + List(20) { ItemUI.Body("item_$it", "Item $it", "", viewedByUser = true, cost = 100) }
        val part = mutableFloatStateOf(0f)
        compose.setContent { AppTheme(isDarkTheme = true) { ItemsScreen(items, "", {}, {}, openPart = { part.floatValue }) } }
        compose.waitForIdle()

        val composed = mutableListOf<String>()
        Composer.setTracer(object : CompositionTracer {
            override fun traceEventStart(key: Int, dirty1: Int, dirty2: Int, info: String) {
                composed += info
            }

            override fun traceEventEnd() = Unit
            override fun isTraceInProgress() = true
        })
        try {
            repeat(FRAMES) {
                compose.runOnUiThread { part.floatValue += 1f / FRAMES }
                compose.waitForIdle()
            }
        } finally {
            Composer.setTracer(null)
        }

        assertTrue("$FRAMES frames recomposed ${composed.size} parts, the first are ${composed.take(3)}", composed.size <= 2)
    }
}

private const val FRAMES = 30
