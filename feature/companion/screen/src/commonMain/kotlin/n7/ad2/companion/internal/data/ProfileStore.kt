package n7.ad2.companion.internal.data

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okio.FileSystem
import okio.IOException
import okio.Path
import okio.SYSTEM

/** The last statistics of the player in a small file on this phone: they are there at once and without the internet. */
internal class ProfileStore(private val file: Path) {

    private val files = FileSystem.SYSTEM
    private val json = Json { ignoreUnknownKeys = true }

    fun read(): Profile? = try {
        if (files.exists(file)) json.decodeFromString<Profile>(files.read(file) { readUtf8() }) else null
    } catch (_: IOException) {
        null
    } catch (_: SerializationException) {
        null
    }

    fun save(profile: Profile) {
        try {
            files.createDirectories(checkNotNull(file.parent))
            files.write(file) { writeUtf8(json.encodeToString(profile)) }
        } catch (_: IOException) {
            // no space left: it is loaded again the next time
        }
    }

    fun delete() = files.delete(file)
}
