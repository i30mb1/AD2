package n7.ad2.tournaments.domain

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

private const val TIMEOUT_MS = 15_000

/** A page of the site as a computer gets it. */
fun httpGet(url: String): String {
    val connection = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = TIMEOUT_MS
        readTimeout = TIMEOUT_MS
        setRequestProperty("User-Agent", TournamentsData.USER_AGENT)
    }
    return try {
        val status = connection.responseCode
        if (status != HttpURLConnection.HTTP_OK) throw IOException("HTTP error fetching URL. Status=$status, URL=[$url]")
        connection.inputStream.bufferedReader().use { it.readText() }
    } finally {
        connection.disconnect()
    }
}
