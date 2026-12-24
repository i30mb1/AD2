package n7.ad2.companion.internal.data

import platform.Foundation.NSUserDefaults

internal class DefaultsSettings(private val defaults: NSUserDefaults) : Settings {

    override fun string(key: String): String? = defaults.stringForKey(key)
    override fun int(key: String): Int = defaults.integerForKey(key).toInt()
    override fun boolean(key: String, default: Boolean): Boolean = if (defaults.objectForKey(key) == null) default else defaults.boolForKey(key)

    override fun put(vararg values: Pair<String, Any?>) = values.forEach { (key, value) ->
        when (value) {
            null -> defaults.removeObjectForKey(key)
            is String -> defaults.setObject(value, key)
            is Int -> defaults.setInteger(value.toLong(), key)
            is Boolean -> defaults.setBool(value, key)
            else -> error("$key is ${value::class}")
        }
    }
}
