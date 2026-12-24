package n7.ad2.companion.engine

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import java.io.File

/** Plays a recorded match. The recording has personal data and is never in git; nothing from it may get into a message of a test. */
class RecordingTest {

    private val recording = File("../../../.scratch/gsi-probe/match-2026-12-19.log")
    private val packets by lazy { recording.readLines().map { it.substringBefore('\t').toLong() to it.substringAfter('\t') } }

    @Before
    fun setUp() = assumeTrue(recording.exists())

    @Test
    fun `two matches from the menu to the result`() {
        val tracker = MatchTracker(ResourceCatalog(), PLACES)
        val states = mutableListOf<LiveState>()
        packets.zipWithNext { (now, json), (next, _) ->
            states += tracker.onPacket(requireNotNull(GsiParser.parse(json)), now)
            (now + TICK until next step TICK).forEach { states += tracker.onTick(it) }
        }
        states += tracker.onPacket(requireNotNull(GsiParser.parse(packets.last().second)), packets.last().first)

        assertThat(states.map { it.link }.distinct()).containsExactly(Link.IDLE, Link.LIVE)
        assertThat(states.map { it.match?.phase }.changes()).containsExactly(null, Phase.PICK, Phase.START, Phase.PLAY, null, Phase.PICK, Phase.START, Phase.PLAY, null).inOrder()
        assertThat(states.mapNotNull { it.match?.plate.name }.changes()).containsExactly(
            // the first match, 600 gold
            "start", "phase_boots, blade_mail, blink?", "phase_boots",
            // the second one, all the gold of the world: a recipe turns the goal, a built item gives the one before back
            "start", "phase_boots, blink, blade_mail?", "blade_mail, blink, black_king_bar?", "blade_mail, black_king_bar, ultimate_scepter?",
            "swift_blink", "monkey_king_bar", "swift_blink", "blade_mail", "buyback",
        ).inOrder()
        assertThat(states.mapNotNull { it.signal }).isEmpty()
        assertThat(states.mapNotNull { it.match }.first { it.enemies.isNotEmpty() }.run { phase to enemies.map { it.hero.key } })
            .isEqualTo(Phase.PICK to listOf("sven", "earthshaker", "necrophos", "vengeful_spirit", "lion"))
        assertThat(states.mapNotNull { it.match }.maxOf { it.enemies.size }).isEqualTo(5)
        assertThat(states.mapNotNull { it.match?.rune }.all { it.kind == RuneTimer.Kind.WATER && it.seconds in 40..120 }).isTrue()
        assertThat(states.last().summary?.run { listOf(isFinished, isWin, isComplete, items.size, durationSeconds) }).containsExactly(true, true, true, 6, 72).inOrder()
    }

    @Test
    fun `nothing about the person is left in what is kept`() {
        packets.forEachIndexed { index, (_, json) ->
            val original = Json.parseToJsonElement(json) as JsonObject
            val kept = PacketTrimmer.trim(json)
            assertWithMessage("line $index has a map").that(kept != null).isEqualTo(original["map"] is JsonObject)
            if (kept != null) {
                val personal = personal(original).distinct()
                assertWithMessage("line $index had something personal").that(personal.size).isAtLeast(3)
                val values = values(Json.parseToJsonElement(kept))
                assertWithMessage("line $index is clean").that(personal.none { it in values || it.length > LONG && it in kept }).isTrue()
                assertWithMessage("line $index is one line").that('\n' in kept).isFalse()
                assertWithMessage("line $index is read").that(GsiParser.parse(kept)?.map).isEqualTo(GsiParser.parse(json)?.map)
            }
        }
    }

    private fun personal(element: JsonElement, isPlayer: Boolean = false): List<String> = when (element) {
        is JsonObject -> element.flatMap { (name, value) ->
            if (value is JsonPrimitive && (name in setOf("steamid", "accountid", "message", "token") || isPlayer && name == "name")) {
                listOf(value.content)
            } else {
                personal(value, isPlayer || name == "player")
            }
        }

        is JsonArray -> element.flatMap { personal(it) }
        is JsonPrimitive -> emptyList()
    }

    private fun values(element: JsonElement): List<String> = when (element) {
        is JsonObject -> element.values.flatMap(::values)
        is JsonArray -> element.flatMap(::values)
        is JsonPrimitive -> listOfNotNull(element.content.takeIf { element.isString })
    }

    private val Plate?.name
        get() = when (this) {
            is Plate.Goal -> item.valve
            is Plate.Question -> options.joinToString(postfix = "?") { it.valve }
            is Plate.SaveForBuyback -> "buyback"
            is Plate.Start -> "start"
            null -> null
        }

    private fun <T> List<T>.changes(): List<T> = filterIndexed { index, value -> index == 0 || value != this[index - 1] }

    private companion object {
        const val TICK = 250L

        /** A shorter word may be in a name of a field by chance. */
        const val LONG = 5
    }
}
