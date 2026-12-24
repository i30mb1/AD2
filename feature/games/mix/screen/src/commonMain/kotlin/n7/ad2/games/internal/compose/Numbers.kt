package n7.ad2.games.internal.compose

/** 1 350: thousands split by a space whatever the phone's language */
internal fun points(value: Int): String {
    val digits = "$value".removePrefix("-").reversed().chunked(3).joinToString(" ").reversed()
    return if (value < 0) "-$digits" else digits
}

/** +150, −100 or 0: the points of a round */
internal fun signed(value: Int): String = when {
    value > 0 -> "+${points(value)}"
    value < 0 -> "−${points(-value)}"
    else -> "0"
}

/** 1:05 */
internal fun minutes(seconds: Long): String = "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"
