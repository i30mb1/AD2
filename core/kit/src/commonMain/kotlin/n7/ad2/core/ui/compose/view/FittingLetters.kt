package n7.ad2.core.ui.compose.view

import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.modifiers.TextAutoSizeLayoutScope
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/**
 * The letters are of the size [largest], only a text that does not fit makes them smaller. TextAutoSize.StepBased is not for the iPhone:
 * it asks whether the line ended with "…", and there the answer is always no.
 */
data class FittingLetters(private val smallest: TextUnit, private val largest: TextUnit) : TextAutoSize {

    override fun TextAutoSizeLayoutScope.getFontSize(constraints: Constraints, text: AnnotatedString): TextUnit {
        if (!performLayout(constraints, text, largest).isCut()) return largest
        var fitting = minOf(smallest.value, largest.value)
        var cut = largest.value
        while (cut - fitting > STEP) {
            val middle = (fitting + cut) / 2
            if (performLayout(constraints, text, middle.sp).isCut()) cut = middle else fitting = middle
        }
        return fitting.sp
    }
}

/** There is more of the text than is shown. Only Android tells it by the last line, the iPhone by the lines that have no place. */
fun TextLayoutResult.isCut(): Boolean = hasVisualOverflow || lineCount > 0 && isLineEllipsized(lineCount - 1)

/** In sp: the eye does not see a smaller one. */
private const val STEP = 0.25f
