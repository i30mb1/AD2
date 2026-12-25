package n7.ad2.streams.api

import n7.ad2.streams.internal.AvStreamPlayer
import n7.ad2.streams.internal.UrlSessionStreams

/** One for the whole app. */
fun streamsPhone(): StreamsPhone = UrlSessionStreams()

/** A new one for every page. */
fun streamPlayer(): StreamPlayer = AvStreamPlayer()
