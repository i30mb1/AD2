package n7.ad2.games.internal

import androidx.compose.runtime.Composable
import kotlinx.datetime.LocalDate

// What the games ask of the phone, each system does it in its own way.

/** Milliseconds since the phone was started: a match is timed by it, the clock on the wall may be moved. */
internal expect fun elapsedRealtime(): Long

/** "0.25" or "0,25": the decimals as they write them in the language of the phone. */
internal expect fun decimalText(value: Double, digits: Int): String

/** «1 ноября» in the language of the phone */
@Composable
internal expect fun dayTitle(date: LocalDate): String
