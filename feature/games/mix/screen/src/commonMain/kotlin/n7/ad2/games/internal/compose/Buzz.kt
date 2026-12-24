package n7.ad2.games.internal.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback

/** A short buzz of the phone at a moment of a game: something went right or wrong */
internal enum class Buzz { GOOD, BAD }

private val Buzz.feedback: HapticFeedbackType get() = if (this == Buzz.GOOD) HapticFeedbackType.Confirm else HapticFeedbackType.Reject

/** Buzzes once [count] grows: a spell invoked, a creep taken, a board won; the first value is the start */
@Composable
internal fun BuzzOnIncrease(count: Int, buzz: Buzz) {
    val haptic = LocalHapticFeedback.current
    var last by remember { mutableIntStateOf(count) }
    LaunchedEffect(count) {
        if (count > last) haptic.performHapticFeedback(buzz.feedback)
        last = count
    }
}

/** Buzzes once my answer of a round is known: [correct] null - no answer yet */
@Composable
internal fun BuzzOnAnswer(correct: Boolean?) {
    val haptic = LocalHapticFeedback.current
    LaunchedEffect(correct) {
        if (correct != null) haptic.performHapticFeedback((if (correct) Buzz.GOOD else Buzz.BAD).feedback)
    }
}
