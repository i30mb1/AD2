package n7.ad2.games.internal.data

internal class MapSettings(vararg values: Pair<String, Any>) : Settings {

    private val values = mutableMapOf(*values)

    override fun string(key: String): String? = values[key] as String?
    override fun int(key: String): Int = values[key] as Int? ?: 0

    override fun put(vararg values: Pair<String, Any>) {
        this.values += values
    }
}
