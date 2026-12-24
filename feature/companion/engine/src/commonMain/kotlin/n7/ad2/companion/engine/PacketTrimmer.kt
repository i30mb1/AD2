package n7.ad2.companion.engine

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Makes the packet that may stay on the disk: the game without the people in it. */
object PacketTrimmer {

    private val DROPPED = setOf("auth", "previously", "added", "wearables")
    private val PERSONAL = setOf("steamid", "accountid", "message")

    /** The only words about a player that are not about the person. */
    private val PLAYER_WORDS = setOf("activity", "team_name")

    /** One line, null when the packet is not about a match. */
    fun trim(json: String): String? {
        val root = try {
            Json.parseToJsonElement(json) as? JsonObject
        } catch (_: SerializationException) {
            null
        }
        if (root?.get("map") !is JsonObject) return null
        val kept = root.filterKeys { it !in DROPPED }.mapValues { (name, value) -> value.withoutPeople(isPlayer = name == "player") }
        return JsonObject(kept).toString()
    }

    private fun JsonElement.withoutPeople(isPlayer: Boolean): JsonElement = when (this) {
        is JsonObject -> JsonObject(
            filterNot { (name, value) -> name in PERSONAL || isPlayer && value is JsonPrimitive && value.isString && name !in PLAYER_WORDS }
                .mapValues { (_, value) -> value.withoutPeople(isPlayer) },
        )

        is JsonArray -> JsonArray(filterNot { it.isChat }.map { it.withoutPeople(isPlayer) })
        is JsonPrimitive -> this
    }

    private val JsonElement.isChat get() = ((this as? JsonObject)?.get("event_type") as? JsonPrimitive)?.content == "chat_message"
}
