package n7.ad2.core.ui

import androidx.compose.runtime.Composable

// What the screens ask of the phone, each system does it in its own way.

@Composable
expect fun BackHandler(enabled: Boolean = true, onBack: () -> Unit)

/** While it is there with [isOn] the screen does not go out by itself. */
@Composable
expect fun KeepScreenOn(isOn: Boolean)

/** The text of a file that comes with the app, null when there is no such file. Blocks. */
@Composable
expect fun rememberAssetReader(): (path: String) -> String?

/** "2,450" as they write it in the language of the phone. */
@Composable
expect fun goldText(gold: Int): String

/** "52.6": exactly [digits] after the point, as they write it in the language of the phone. */
expect fun fixedText(value: Double, digits: Int): String

/** How many midnights have passed since [millis]. */
expect fun daysSince(millis: Long): Int

/** "15 November" as they write it in the language of the phone. */
@Composable
expect fun dateText(millis: Long): String

/** "Dec 24" of a day that is written as "2026-12-24". */
@Composable
expect fun shortDayText(day: String): String

/** "Nov 15, 2026" as they write it in the language of the phone. */
expect fun fullDateText(millis: Long): String
