package n7.ad2.heroes.ui.internal

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composer
import androidx.compose.runtime.CompositionTracer
import androidx.compose.runtime.InternalComposeTracingApi
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.feature.heroes.ui.internal.HeroesScreen
import n7.ad2.feature.heroes.ui.internal.domain.vo.VOHero
import n7.ad2.heroes.domain.model.HeroAttribute
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The menu slides over the heroes: every frame moves the grid under the status bar, none of them builds it anew. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
internal class MenuFramesTest {

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @OptIn(InternalComposeTracingApi::class)
    @Test
    fun `a moving menu does not recompose the heroes`() {
        val heroes = listOf(VOHero.Header(HeroAttribute.AGILITY)) + List(20) { VOHero.Body("Hero $it", "", viewedByUser = true) }
        val part = mutableFloatStateOf(0f)
        compose.setContent { AppTheme(isDarkTheme = true) { HeroesScreen(heroes, "", {}, {}, {}, openPart = { part.floatValue }) } }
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
