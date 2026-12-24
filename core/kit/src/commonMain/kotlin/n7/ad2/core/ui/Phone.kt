package n7.ad2.core.ui

import androidx.compose.runtime.Composable

// What the screens ask of the phone, each system does it in its own way.

@Composable
expect fun BackHandler(enabled: Boolean = true, onBack: () -> Unit)

/** The text of a file that comes with the app, null when there is no such file. Blocks. */
@Composable
expect fun rememberAssetReader(): (path: String) -> String?

/** "2,450" as they write it in the language of the phone. */
@Composable
expect fun goldText(gold: Int): String

/** How many midnights have passed since [millis]. */
expect fun daysSince(millis: Long): Int

/** "15 November" as they write it in the language of the phone. */
@Composable
expect fun dateText(millis: Long): String
