package n7.ad2.hero.page.internal.pager

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composer
import androidx.compose.runtime.CompositionTracer
import androidx.compose.runtime.InternalComposeTracingApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import n7.ad2.core.ui.compose.AppTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The banner folds under the finger: every frame moves it, none of them builds it anew. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
internal class BannerFramesTest {

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @OptIn(InternalComposeTracingApi::class)
    @Test
    fun `folding does not recompose the banner`() {
        val collapse = BannerCollapse(rangePx = 300f)
        val composed = mutableListOf<String>()
        Composer.setTracer(object : CompositionTracer {
            override fun traceEventStart(key: Int, dirty1: Int, dirty2: Int, info: String) {
                composed += info
            }

            override fun traceEventEnd() = Unit
            override fun isTraceInProgress() = true
        })
        try {
            compose.setContent { AppTheme(isDarkTheme = true) { Box(Modifier.testTag("banner")) { HeroBanner("Axe", artUrl = "", description = null, collapse = { collapse.fraction }, onBack = {}) } } }
            compose.onNodeWithTag("banner").assertHeightIsEqualTo(BANNER_HEIGHT)
            assertTrue("the tracer does not see the banner", composed.any { ".HeroBanner (" in it })
            composed.clear()
            repeat(FRAMES) {
                compose.runOnUiThread { collapse.onPreScroll(Offset(0f, -10f), NestedScrollSource.UserInput) }
                compose.waitForIdle()
            }
        } finally {
            Composer.setTracer(null)
        }

        compose.onNodeWithTag("banner").assertHeightIsEqualTo(TOOLBAR_HEIGHT)
        val banner = composed.count { ".HeroBanner (" in it }
        assertTrue("$FRAMES frames: the banner $banner times, all parts ${composed.size} times", banner <= 1)
    }
}

private const val FRAMES = 30
