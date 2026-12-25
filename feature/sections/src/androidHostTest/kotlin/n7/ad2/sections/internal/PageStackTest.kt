package n7.ad2.sections.internal

import androidx.activity.ComponentActivity
import androidx.compose.material.Text
import androidx.compose.runtime.Composer
import androidx.compose.runtime.CompositionTracer
import androidx.compose.runtime.InternalComposeTracingApi
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertLeftPositionInRootIsEqualTo
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
internal class PageStackTest {

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @OptIn(InternalComposeTracingApi::class)
    @Test
    fun `a page that slides in is built once`() {
        val route = Route(Section.HEROES) {}
        compose.setContent { PageStack(route.pages(Section.HEROES), route::back) { page -> Text(if (page is Page.Hero) page.name else "the list") } }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        fun frames(count: Int) = repeat(count) {
            Snapshot.sendApplyNotifications()
            compose.mainClock.advanceTimeByFrame()
        }
        compose.runOnUiThread { route.open(Page.Hero("Axe")) }
        frames(5)

        val composed = mutableListOf<String>()
        Composer.setTracer(object : CompositionTracer {
            override fun traceEventStart(key: Int, dirty1: Int, dirty2: Int, info: String) {
                composed += info
            }

            override fun traceEventEnd() = Unit
            override fun isTraceInProgress() = true
        })
        try {
            frames(12)
        } finally {
            Composer.setTracer(null)
        }
        // both are on the way
        compose.onAllNodesWithText("the list").assertCountEquals(1)
        assertEquals(emptyList<String>(), composed)

        frames(20)
        compose.onAllNodesWithText("the list").assertCountEquals(0)
        compose.onNodeWithText("Axe").assertLeftPositionInRootIsEqualTo(0.dp)
    }
}
