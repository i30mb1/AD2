package n7.ad2.hero.page.internal

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.toSize

/** A text as it is drawn. The real graphics are needed: without them every letter is one pixel wide and everything fits. */
internal class ShownText(node: SemanticsNode) {
    val layout: TextLayoutResult = mutableListOf<TextLayoutResult>().also { node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(it) }.single()
    val text: String = layout.layoutInput.text.text
    val bounds: Rect = Rect(node.positionInRoot, node.size.toSize())

    /** Some letters are not seen or a word is broken in its middle. */
    val isCut: Boolean
        get() = layout.didOverflowHeight || layout.isLineEllipsized(layout.lineCount - 1) || (0 until layout.lineCount - 1).any { line ->
            val end = layout.getLineEnd(line)
            text[end - 1].isLetterOrDigit() && text[end].isLetterOrDigit()
        }
}

internal fun ComposeTestRule.texts(): List<ShownText> =
    onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true).fetchSemanticsNodes().map(::ShownText)

internal fun ComposeTestRule.text(text: String): ShownText = texts().let { all -> all.firstOrNull { it.text == text } ?: error("no $text among ${all.map { it.text }}") }

internal fun ComposeTestRule.cutTexts(): List<String> = texts().filter { it.isCut }.map { it.text }
