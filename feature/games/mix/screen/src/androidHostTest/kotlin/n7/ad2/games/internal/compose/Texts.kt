package n7.ad2.games.internal.compose

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.text.TextLayoutResult
import com.google.common.truth.Truth.assertWithMessage

/** All the words on the screen as they are laid out */
internal fun ComposeTestRule.texts(): List<TextLayoutResult> =
    onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true).fetchSemanticsNodes().mapNotNull { node ->
        val results = mutableListOf<TextLayoutResult>()
        node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
        results.firstOrNull()
    }

internal val TextLayoutResult.words: String get() = layoutInput.text.text

internal val TextLayoutResult.isCut: Boolean get() = didOverflowHeight || isLineEllipsized(lineCount - 1)

/** Lines set wider than one and a half of the letters read as separate sentences, not as a paragraph */
internal fun ComposeTestRule.linesStandTogether() {
    val wrapped = texts().filter { it.lineCount > 1 }
    assertWithMessage("the texts of several lines").that(wrapped).isNotEmpty()
    val loose = wrapped.filter { with(it.layoutInput.density) { (it.getLineTop(1) - it.getLineTop(0)) > it.layoutInput.style.fontSize.toPx() * 1.55f } }
    assertWithMessage("the texts with the lines far apart").that(loose.map { it.words }).isEmpty()
}

/** A line higher than its circle is laid from the top and the letter goes down from the middle */
internal fun ComposeTestRule.lettersAreInTheMiddle(vararg letters: String) {
    val found = texts().filter { it.words in letters }
    assertWithMessage("the letters in the circles").that(found.map { it.words }.toSet()).containsExactlyElementsIn(letters)
    assertWithMessage("the letters higher than their circles").that(found.filter { it.didOverflowHeight }.map { it.words }).isEmpty()
}
