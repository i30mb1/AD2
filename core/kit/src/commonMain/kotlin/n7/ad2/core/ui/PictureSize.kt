package n7.ad2.core.ui

import androidx.compose.ui.unit.IntSize
import kotlin.math.ceil

/** The size to keep a [picture] in: enough to fill its [place], a side of it that is not known is 0. It never grows. */
internal fun shrunk(picture: IntSize, place: IntSize): IntSize {
    val part = maxOf(place.width / picture.width.toFloat(), place.height / picture.height.toFloat())
    return if (part == 0f || part >= 1f) picture else IntSize(ceil(picture.width * part).toInt(), ceil(picture.height * part).toInt())
}

/** What was looked at lately, as much of it as [limit] has room for. The last one is always kept. */
internal class Recent<T : Any>(private val limit: Int, private val sizeOf: (T) -> Int) {

    private val all = LinkedHashMap<String, T>()
    private var size = 0

    /** The one that is looked at goes to the end: the first ones are forgotten. */
    operator fun get(key: String): T? = all.remove(key)?.also { all[key] = it }

    operator fun set(key: String, value: T) {
        all.remove(key)?.let { size -= sizeOf(it) }
        all[key] = value
        size += sizeOf(value)
        while (size > limit && all.size > 1) all.remove(all.keys.first())?.let { size -= sizeOf(it) }
    }
}
