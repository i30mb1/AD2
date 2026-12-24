package n7.ad2.companion.internal.data

import com.google.common.truth.Truth
import java.io.File
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import okio.Path.Companion.toOkioPath
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

internal class MatchRecorderTest {

    @get:Rule val folder = TemporaryFolder()

    private val directory get() = folder.root.toOkioPath()
    private fun File.lines() = GZIPInputStream(inputStream()).bufferedReader().readLines()

    @Test
    fun `every packet of a match is a line of its file`() {
        MatchRecorder(directory).run {
            write("77", at = 1, packet = "{a}")
            write("77", at = 2, packet = "{b}")
            close()
        }
        Truth.assertThat(folder.root.resolve("77-1.gz").lines()).containsExactly("1\t{a}", "2\t{b}").inOrder()
    }

    @Test
    fun `a match continued after a restart gets a file of its own`() {
        MatchRecorder(directory).run { write("77", 1, "{a}"); close() }
        MatchRecorder(directory).run { write("77", 2, "{b}"); close() }
        Truth.assertThat(folder.root.resolve("77-2.gz").lines()).containsExactly("2\t{b}")
    }

    @Test
    fun `what was written is readable while the match goes on`() {
        val recorder = MatchRecorder(directory)
        repeat(MatchRecorder.FLUSH_EVERY) { recorder.write("77", it.toLong(), "{$it}") }
        // the file has no end yet, so it is read by a byte: a buffered reader would ask for more than there is
        val input = GZIPInputStream(folder.root.resolve("77-0.gz").inputStream())
        val lines = buildString { repeat(MatchRecorder.FLUSH_EVERY) { do append(input.read().toChar()) while (last() != '\n') } }.lines()
        Truth.assertThat(lines.first()).isEqualTo("0\t{0}")
        Truth.assertThat(lines).contains("24\t{24}")
        recorder.close()
    }

    @Test
    fun `all the recordings of a match are read in order, one of them has no end`() {
        val killed = MatchRecorder(directory)
        repeat(MatchRecorder.FLUSH_EVERY) { killed.write("77", 10L + it, "{\"имя\":$it}") }
        MatchRecorder(directory).run { write("77", 90, "{last}"); close() }
        MatchRecorder(directory).run { write("777", 95, "{other}"); close() }

        val read = mutableListOf<Pair<Long, String>>()
        MatchRecorder(directory).read("77") { at, packet -> read += at to packet }
        Truth.assertThat(read).hasSize(MatchRecorder.FLUSH_EVERY + 1)
        Truth.assertThat(read.first()).isEqualTo(10L to "{\"имя\":0}")
        Truth.assertThat(read.last()).isEqualTo(90L to "{last}")
        killed.close()
    }

    @Test
    fun `a recording made by the versions before the common code is read`() {
        GZIPOutputStream(folder.root.resolve("77-1.gz").outputStream()).use { it.write("1\t{\"имя\":1}\n2\t{b}\n".toByteArray()) }
        val read = mutableListOf<Pair<Long, String>>()
        MatchRecorder(directory).read("77") { at, packet -> read += at to packet }
        Truth.assertThat(read).containsExactly(1L to "{\"имя\":1}", 2L to "{b}").inOrder()
    }

    @Test
    fun `a packet that comes after the end makes no file`() {
        MatchRecorder(directory).run {
            write("77", 1, "{a}")
            finish()
            write("77", 2, "{b}")
        }
        Truth.assertThat(folder.root.list()).asList().containsExactly("77-1.gz")
        Truth.assertThat(folder.root.resolve("77-1.gz").lines()).containsExactly("1\t{a}")
    }

    @Test
    fun `only the last matches are kept`() {
        repeat(MatchRecorder.KEEP + 3) { index ->
            MatchRecorder(directory).run { write("$index", 1, "{}"); close() }
            folder.root.resolve("$index-1.gz").setLastModified(1_000_000L + index * 10_000L)
        }
        MatchRecorder(directory).run { write("new", 1, "{}"); close() }
        Truth.assertThat(folder.root.list()).hasLength(MatchRecorder.KEEP)
        Truth.assertThat(folder.root.resolve("new-1.gz").exists()).isTrue()
        Truth.assertThat(folder.root.resolve("0-1.gz").exists()).isFalse()
    }

    @Test
    fun `a name that is not a match number does not leave the folder`() {
        MatchRecorder(directory / "records").run { write("../evil", 1, "{}"); close() }
        Truth.assertThat(folder.root.resolve("evil-1.gz").exists()).isFalse()
    }
}
