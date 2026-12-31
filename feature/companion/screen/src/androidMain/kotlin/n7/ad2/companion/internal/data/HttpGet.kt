package n7.ad2.companion.internal.data

import java.net.HttpURLConnection
import java.net.URL
import n7.ad2.companion.api.BadAnswer

private const val CONNECT_TIMEOUT_MS = 10_000
private const val READ_TIMEOUT_MS = 20_000

/** The errors of the system name the whole address with the number of the player in it, so the answer is checked here. */
internal fun httpGet(url: String): String {
    val connection = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = CONNECT_TIMEOUT_MS
        readTimeout = READ_TIMEOUT_MS
        setRequestProperty("Accept", "application/json")
        setRequestProperty("User-Agent", "AD2/1.0")
    }
    return try {
        val status = connection.responseCode
        if (status != HttpURLConnection.HTTP_OK) throw BadAnswer(status, connection.url.host)
        connection.inputStream.bufferedReader().use { it.readText() }
    } finally {
        connection.disconnect()
    }
}
