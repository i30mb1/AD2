package n7.ad2.companion.internal.data

/** Small things the system keeps for the app. */
internal interface Settings {
    fun string(key: String): String?
    fun int(key: String): Int
    fun boolean(key: String, default: Boolean): Boolean

    /** The values are String, Int, Boolean or null, which removes the key. */
    fun put(vararg values: Pair<String, Any?>)
}
