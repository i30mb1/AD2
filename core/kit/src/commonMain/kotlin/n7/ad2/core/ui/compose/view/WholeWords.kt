package n7.ad2.core.ui.compose.view

import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.modifiers.TextAutoSizeLayoutScope
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit

/** The letters are of the size [largest]; only a word that is wider than its place makes them smaller, a half of it on the next line is worse. */
data class WholeWords(private val largest: TextUnit) : TextAutoSize {

    override fun TextAutoSizeLayoutScope.getFontSize(constraints: Constraints, text: AnnotatedString): TextUnit {
        var size = largest
        while (size.value > largest.value * SMALLEST && performLayout(constraints, text, size).isWordBroken()) size *= STEP
        return size
    }

    private fun TextLayoutResult.isWordBroken(): Boolean {
        val text = layoutInput.text
        return (1 until lineCount).any { line -> getLineStart(line).let { text[it - 1].isLetter() && text[it].isLetter() } }
    }
}

private const val STEP = 0.95f
private const val SMALLEST = 0.5f
