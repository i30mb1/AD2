package n7.ad2.companion.internal.data

import android.content.SharedPreferences
import androidx.core.content.edit

internal class PreferencesSettings(private val preferences: SharedPreferences) : Settings {

    override fun string(key: String): String? = preferences.getString(key, null)
    override fun int(key: String): Int = preferences.getInt(key, 0)
    override fun boolean(key: String, default: Boolean): Boolean = preferences.getBoolean(key, default)

    override fun put(vararg values: Pair<String, Any?>) = preferences.edit {
        values.forEach { (key, value) ->
            when (value) {
                null -> remove(key)
                is String -> putString(key, value)
                is Int -> putInt(key, value)
                is Boolean -> putBoolean(key, value)
                else -> error("$key is ${value::class}")
            }
        }
    }
}
