package n7.ad2.drawer.internal.survey

import android.app.Application
import android.content.Context
import androidx.core.content.edit
import javax.inject.Inject
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** What was answered on this phone. */
internal interface SurveyStore {
    /** The last vote for every section. */
    var votes: Map<String, Vote>

    /** The answers that are not sent yet. */
    var queue: List<SurveyAnswer>

    /** The owner has closed the form. */
    var isClosed: Boolean
}

internal class SurveyStoreImpl @Inject constructor(private val application: Application) : SurveyStore {

    private companion object {
        const val KEY_VOTES = "votes"
        const val KEY_QUEUE = "queue"
        const val KEY_IS_CLOSED = "is_closed"
    }

    private val preferences by lazy { application.getSharedPreferences("survey", Context.MODE_PRIVATE) }

    override var votes: Map<String, Vote>
        get() = read(KEY_VOTES) ?: emptyMap()
        set(value) = preferences.edit { putString(KEY_VOTES, Json.encodeToString(value)) }

    override var queue: List<SurveyAnswer>
        get() = read(KEY_QUEUE) ?: emptyList()
        set(value) = preferences.edit { putString(KEY_QUEUE, Json.encodeToString(value)) }

    override var isClosed: Boolean
        get() = preferences.getBoolean(KEY_IS_CLOSED, false)
        set(value) = preferences.edit { putBoolean(KEY_IS_CLOSED, value) }

    private inline fun <reified T> read(key: String): T? = try {
        preferences.getString(key, null)?.let { text -> Json.decodeFromString<T>(text) }
    } catch (_: SerializationException) {
        null
    }
}
