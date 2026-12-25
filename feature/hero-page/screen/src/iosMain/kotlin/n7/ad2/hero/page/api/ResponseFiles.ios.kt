package n7.ad2.hero.page.api

import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okio.ByteString
import okio.ByteString.Companion.toByteString
import okio.FileSystem
import okio.IOException
import okio.Path
import okio.Path.Companion.toPath
import okio.SYSTEM
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSHTTPURLResponse
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSURL
import platform.Foundation.NSURLSession
import platform.Foundation.NSUserDomainMask
import platform.Foundation.dataTaskWithURL

/** The saved lines are in the documents of the app, the system deletes them only with the app. */
fun responseFiles(): ResponseFiles = DocumentFiles

private object DocumentFiles : ResponseFiles {

    // the address of the documents changes with an update of the app, so it is never kept
    private fun folder(heroName: String): Path =
        (NSSearchPathForDirectoriesInDomains(NSDocumentDirectory, NSUserDomainMask, true).first() as String).toPath() / "responses" / heroName

    override fun saved(heroName: String): List<String> =
        FileSystem.SYSTEM.listOrNull(folder(heroName)).orEmpty().map { it.toString() }.filter { it.endsWith(".mp3") }

    override suspend fun save(response: HeroResponse): String {
        val sound = load(response.address)
        val file = folder(response.heroName) / response.fileName
        withContext(Dispatchers.IO) {
            // a half of a file must not look like a saved line
            val part = "$file.part".toPath()
            FileSystem.SYSTEM.createDirectories(folder(response.heroName))
            FileSystem.SYSTEM.write(part) { write(sound) }
            FileSystem.SYSTEM.atomicMove(part, file)
        }
        return file.toString()
    }

    private suspend fun load(url: String): ByteString = suspendCancellableCoroutine { answer ->
        val address = NSURL.URLWithString(url) ?: throw IOException("a broken address $url")
        val task = NSURLSession.sharedSession.dataTaskWithURL(address) { data, response, error ->
            val code = (response as? NSHTTPURLResponse)?.statusCode
            // the wiki or the Wi-Fi of a cafe may answer with a page
            val isPage = response?.MIMEType?.startsWith("text/") == true
            when {
                error != null -> answer.resumeWithException(IOException(error.localizedDescription))
                data == null || code != OK || isPage || data.length == 0uL -> answer.resumeWithException(IOException("$code from ${address.host}"))
                else -> answer.resume(data.toByteString())
            }
        }
        answer.invokeOnCancellation { task.cancel() }
        task.resume()
    }

    private const val OK = 200L
}
