package n7.ad2.parser.heroes.valve

import java.io.File
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import org.json.simple.JSONObject
import org.json.simple.parser.JSONParser

/** Requests to the servers of Valve, the same for the heroes and the items. */
internal object ValveHttp {

    const val DATAFEED = "https://www.dota2.com/datafeed"

    private val client = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(15))
        .followRedirects(HttpClient.Redirect.NORMAL)
        .build()

    /** Asks three times before it gives up. */
    fun json(url: String): JSONObject {
        val request = HttpRequest.newBuilder(URI(url))
            .timeout(Duration.ofSeconds(30))
            .header("Accept", "application/json")
            .build()
        var lastError: Exception? = null
        repeat(3) { attempt ->
            try {
                val response = client.send(request, HttpResponse.BodyHandlers.ofString(Charsets.UTF_8))
                if (response.statusCode() == 200) return JSONParser().parse(response.body()) as JSONObject
                lastError = IllegalStateException("HTTP ${response.statusCode()} for $url")
            } catch (e: Exception) {
                lastError = e
            }
            Thread.sleep(1000L * (attempt + 1))
        }
        throw lastError ?: IllegalStateException("failed $url")
    }

    fun bytes(url: String): ByteArray {
        val request = HttpRequest.newBuilder(URI(url)).timeout(Duration.ofSeconds(60)).build()
        val response = client.send(request, HttpResponse.BodyHandlers.ofByteArray())
        if (response.statusCode() != 200) error("HTTP ${response.statusCode()} for $url")
        return response.body()
    }
}

internal fun JSONObject.path(vararg keys: String): Any? = keys.fold(this as Any?) { node, key -> (node as? JSONObject)?.get(key) }

/** False when there is no ffmpeg or it did not manage. */
internal fun toWebp(png: File, webp: File): Boolean = try {
    val process = ProcessBuilder("ffmpeg", "-y", "-loglevel", "error", "-i", png.path, "-c:v", "libwebp", "-quality", "90", webp.path)
        .redirectErrorStream(true)
        .start()
    process.inputStream.readAllBytes()
    process.waitFor() == 0 && webp.length() > 0
} catch (e: Exception) {
    false
}
