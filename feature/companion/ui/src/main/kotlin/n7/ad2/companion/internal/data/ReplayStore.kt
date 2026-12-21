package n7.ad2.companion.internal.data

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import n7.ad2.companion.engine.MatchReplay

/** Who was where in the played matches, a small file for each. They stay when the big recordings are gone. */
internal class ReplayStore(private val directory: File) {

    private val json = Json { ignoreUnknownKeys = true }

    fun has(matchId: String): Boolean = file(matchId).exists()

    fun read(matchId: String): MatchReplay? = try {
        file(matchId).takeIf(File::exists)?.let { file -> GZIPInputStream(file.inputStream()).bufferedReader().use { json.decodeFromString<MatchReplay>(it.readText()) } }
    } catch (_: IOException) {
        null
    } catch (_: SerializationException) {
        null
    }

    /** Writes next to the file first, so a killed process leaves no half of a file. */
    fun save(matchId: String, replay: MatchReplay) {
        val draft = File(directory, "$matchId.new")
        try {
            directory.mkdirs()
            GZIPOutputStream(draft.outputStream()).bufferedWriter().use { it.write(json.encodeToString(replay)) }
            Files.move(draft.toPath(), file(matchId).toPath(), StandardCopyOption.REPLACE_EXISTING)
        } catch (_: IOException) {
            // no space left: the match is without its map
        }
    }

    private fun file(matchId: String) = File(directory, "$matchId.gz")
}
