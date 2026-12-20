package n7.ad2.companion.engine

import com.google.common.truth.Truth.assertThat
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.EOFException
import java.io.File
import java.util.zip.GZIPInputStream

/** Tells about a real match: the recordings of the app, never in git. */
class StoryRecordingTest {

    private val records = File("../../../.scratch/rec").listFiles().orEmpty().filter { it.extension == "gz" }.sortedBy(File::getName)

    @Test
    fun `a match in two recordings, the app was installed in the middle`() {
        assumeTrue(records.size == 2)
        val catalog = ResourceCatalog()
        val teller = StoryTeller(catalog)
        records.forEach { file ->
            GZIPInputStream(file.inputStream()).bufferedReader().use { reader ->
                try {
                    reader.forEachLine { line -> GsiParser.parse(line.substringAfter('\t'))?.let { teller.add(it, line.substringBefore('\t').toLong()) } }
                } catch (_: EOFException) {
                    // the app was killed
                }
            }
        }
        val story = teller.tell()!!

        assertThat(story.purchases.map { it.valve to it.at?.div(60) }).containsExactly(
            "power_treads" to 3, "dragon_lance" to 4, "invis_sword" to 6, "yasha" to 8, "manta" to 12, "butterfly" to 14, "satanic" to 14,
        ).inOrder()
        // three enemies were out of sight for 12 seconds, then all three came
        assertThat(story.deaths.map { listOf(it.at, it.seconds, it.gold, it.causes) }).containsExactly(listOf(529, 35, 486, listOf(DeathCause.ENEMIES_MISSING)))
        assertThat(story.run { listOf(isWhole, isRadiant, isTurbo, until) }).containsExactly(true, false, false, 1046).inOrder()
    }
}
