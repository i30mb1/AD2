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
        val replayTeller = ReplayTeller(catalog)
        records.forEach { file ->
            GZIPInputStream(file.inputStream()).bufferedReader().use { reader ->
                try {
                    reader.forEachLine { line ->
                        val packet = GsiParser.parse(line.substringAfter('\t')) ?: return@forEachLine
                        teller.add(packet, line.substringBefore('\t').toLong())
                        replayTeller.add(packet)
                    }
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

        val replay = replayTeller.tell()!!
        assertThat(replay.from to replay.until).isEqualTo(-88 to 1046)
        assertThat(replay.heroes.groupingBy { it.side }.eachCount()).containsExactly(ReplaySide.PLAYER, 1, ReplaySide.ALLY, 4, ReplaySide.ENEMY, 5)
        val fallen = replay.buildings.filter { it.fellAt != null }
        assertThat(fallen.filter { it.isOwn }.map { it.kind to it.fellAt }).containsExactly(BuildingKind.TOWER to 589, BuildingKind.TOWER to 665, BuildingKind.TOWER to 764)
        assertThat(fallen.filter { !it.isOwn }.groupingBy { it.kind }.eachCount()).containsExactly(BuildingKind.TOWER, 6, BuildingKind.BARRACKS, 2)
        // the result says 14 as well
        assertThat(replay.kills).hasSize(14)
        // dead friends and an enemy whose body was found nine seconds later
        fun isThere(valve: String, clock: Int) = replay.place(replay.heroes.first { it.valve == "npc_dota_hero_$valve" }, clock.toFloat()) != null
        assertThat(listOf(770, 790, 806, 820).map { isThere("warlock", it) }).containsExactly(true, false, false, true).inOrder()
        assertThat(listOf(490, 510, 530).map { isThere("witch_doctor", it) }).containsExactly(true, false, true).inOrder()
        assertThat(listOf(908, 924, 960).map { isThere("juggernaut", it) }).containsExactly(true, false, false).inOrder()
    }
}
