package n7.ad2.games.internal.data

import platform.Foundation.NSUserDefaults

internal class DefaultsSettings(private val defaults: NSUserDefaults) : Settings {

    override fun string(key: String): String? = defaults.stringForKey(key)
    override fun int(key: String): Int = defaults.integerForKey(key).toInt()

    override fun put(vararg values: Pair<String, Any>) = values.forEach { (key, value) ->
        when (value) {
            is String -> defaults.setObject(value, key)
            is Int -> defaults.setInteger(value.toLong(), key)
            else -> error("$key is ${value::class}")
        }
    }
}
