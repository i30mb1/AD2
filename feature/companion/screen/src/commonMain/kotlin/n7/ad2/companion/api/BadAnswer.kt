package n7.ad2.companion.api

import okio.IOException

/**
 * A server has answered, but not with what it was asked for: with it the loader of "My match" tells a refusal from a way that is closed.
 * The address is not here on purpose, the number of the player may be in it.
 */
class BadAnswer(val status: Int, host: String? = null) : IOException("$status from $host")
