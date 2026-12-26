package n7.ad2.tournaments.internal

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.DpRect

/** @param index which one of the same texts, from the top of the screen */
internal fun ComposeTestRule.layoutOf(text: String, index: Int = 0): TextLayoutResult {
    val layouts = mutableListOf<TextLayoutResult>()
    onAllNodesWithText(text, useUnmergedTree = true)[index].performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
    return layouts.single()
}

internal fun ComposeTestRule.isCut(text: String, index: Int = 0): Boolean = layoutOf(text, index).let {
    // the last words of a clipped line are cut without a sign of it
    it.didOverflowHeight || it.isLineEllipsized(it.lineCount - 1) || it.lineCount == 1 && it.multiParagraph.maxIntrinsicWidth > it.size.width + 1
}

internal fun ComposeTestRule.boundsOf(text: String): DpRect = onNodeWithText(text, useUnmergedTree = true).getUnclippedBoundsInRoot()

internal fun ComposeTestRule.screen(): Bitmap = onRoot().captureToImage().asAndroidBitmap().copy(Bitmap.Config.ARGB_8888, false)
