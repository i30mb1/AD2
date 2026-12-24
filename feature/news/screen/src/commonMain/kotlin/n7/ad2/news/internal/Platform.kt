package n7.ad2.news.internal

import androidx.compose.runtime.Composable

// What the news ask of the phone, each system does it in its own way.

/** The day of [seconds] by [pattern], in the language and the time zone of the phone. */
internal expect fun formatDay(seconds: Long, pattern: String): String

/** Where to load a picture of a post from: the iPhone does not load them without https. */
internal expect fun pictureAddress(url: String): String

/** Gives a text to another app, the page with the apps to pick from is called [title]. */
@Composable
internal expect fun rememberShare(title: String): (subject: String, text: String) -> Unit
