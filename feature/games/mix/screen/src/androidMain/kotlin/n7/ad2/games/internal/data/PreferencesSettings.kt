package n7.ad2.games.internal.data

import android.content.SharedPreferences

internal class PreferencesSettings(private val preferences: SharedPreferences) : Settings {

    override fun string(key: String): String? = preferences.getString(key, null)
    override fun int(key: String): Int = preferences.getInt(key, 0)

    override fun put(vararg values: Pair<String, Any>) {
        val editor = preferences.edit()
        values.forEach { (key, value) ->
            when (value) {
                is String -> editor.putString(key, value)
                is Int -> editor.putInt(key, value)
                else -> error("$key is ${value::class}")
            }
        }
        editor.apply()
    }
}
