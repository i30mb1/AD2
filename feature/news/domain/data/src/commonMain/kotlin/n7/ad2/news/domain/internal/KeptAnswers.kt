package n7.ad2.news.domain.internal

import kotlin.concurrent.Volatile
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okio.FileSystem
import okio.IOException
import okio.Path
import okio.Path.Companion.toPath
import okio.SYSTEM

/** The answers of Valve on the disk of the phone: the next time they are there at once and without the internet. */
internal class KeptAnswers(private val folder: String, private val httpGet: suspend (url: String) -> String) {

    private class Kept<T>(val text: String, val value: T, val savedAt: Instant)

    private val files = FileSystem.SYSTEM

    // the news and a page of a hero may ask for the same patch together: the second one takes what the first has loaded.
    // Every file has a lock of its own, a slow answer must not hold the other patches
    private val locks = mutableMapOf<String, Mutex>()
    private val locksLock = Mutex()

    /** What was read since the start, by the name of its file. */
    @Volatile private var known = emptyMap<String, Kept<*>>()

    /**
     * What is kept in the file [name], then what [url] says when the kept one [isOld] and is not the same. Fails only when there is neither.
     *
     * @param parse fails on an answer that is not what was asked for, such one is not kept
     */
    fun <T> get(name: String, url: String, isOld: (value: T, savedAt: Instant) -> Boolean, parse: (text: String) -> T): Flow<T> = flow {
        val file = folder.toPath() / name
        val kept = read(file, parse)
        if (kept != null) emit(kept.value)
        if (kept != null && !isOld(kept.value, kept.savedAt)) return@flow
        val fresh = try {
            lockOf(name).withLock { read(file, parse)?.takeIf { !isOld(it.value, it.savedAt) } ?: load(file, url, parse) }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            if (kept == null) throw error
            // the kept one is better than an error
            return@flow
        }
        if (fresh.text != kept?.text) emit(fresh.value)
    }

    private suspend fun lockOf(name: String): Mutex = locksLock.withLock { locks.getOrPut(name, ::Mutex) }

    private suspend fun <T> load(file: Path, url: String, parse: (text: String) -> T): Kept<T> {
        val text = httpGet(url)
        val value = parse(text)
        val savedAt = try {
            files.createDirectories(folder.toPath())
            // a half of a file must not look like a whole one
            val part = "$file.part".toPath()
            files.write(part) { writeUtf8(text) }
            files.atomicMove(part, file)
            savedAt(file)
        } catch (_: IOException) {
            // no space left: it is loaded again the next time
            Clock.System.now()
        }
        return Kept(text, value, savedAt).also { known += file.name to it }
    }

    /** Null when there is no file or it is broken. */
    private fun <T> read(file: Path, parse: (text: String) -> T): Kept<T>? = try {
        val savedAt = savedAt(file)
        // a file is always read with the same parse
        @Suppress("UNCHECKED_CAST")
        val before = known[file.name] as Kept<T>?
        before?.takeIf { it.savedAt == savedAt } ?: files.read(file) { readUtf8() }.let { text -> Kept(text, parse(text), savedAt) }.also { known += file.name to it }
    } catch (_: IOException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    } catch (_: IllegalStateException) {
        null
    }

    private fun savedAt(file: Path): Instant = Instant.fromEpochMilliseconds(files.metadata(file).lastModifiedAtMillis ?: 0)
}
