package n7.ad2.games.internal.data

/** Small things the system keeps for a game: its own file on Android, its own suite on the iPhone. */
internal interface Settings {
    fun string(key: String): String?

    /** 0 when there is nothing by [key] */
    fun int(key: String): Int

    /** The values are String or Int */
    fun put(vararg values: Pair<String, Any>)
}
