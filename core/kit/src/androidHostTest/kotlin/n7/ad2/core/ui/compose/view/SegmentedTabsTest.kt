package n7.ad2.core.ui.compose.view

import androidx.compose.foundation.layout.Column
import androidx.compose.material.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.test.ext.junit.runners.AndroidJUnit4
import n7.ad2.core.ui.compose.AppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
internal class SegmentedTabsTest {

    @get:Rule val compose = createComposeRule()

    /** The size of the word beside the same word that nobody makes smaller. */
    private fun shrink(): Float {
        compose.setContent {
            AppTheme {
                Column {
                    SegmentedTabs(listOf("RU", "EN"), selected = 0, onSelect = {}, height = 32.dp, segmentWidth = 42.dp)
                    Text("RU", Modifier.testTag("plain"), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        return width(hasText("RU") and !hasTestTag("plain")) / width(hasTestTag("plain"))
    }

    private fun width(word: SemanticsMatcher): Float {
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNode(word, useUnmergedTree = true).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        return layouts.single().let { it.getLineRight(0) - it.getLineLeft(0) }
    }

    @Test
    @Config(fontScale = 1.5f)
    fun `a word that fits is as large as the person asked`() = assertEquals(1f, shrink(), .03f)

    @Test
    @Config(fontScale = 2f)
    fun `the largest font does not become the smallest`() = assertTrue(shrink() > .8f)
}
