package n7.ad2.companion.engine

import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull

/**
 * What the app reads of a packet of Dota.
 *
 * @property token the key from the file the player put into the folder of Dota
 * @property isWatching the packet is about a game of other people
 * @property items null when the packet has no such section, empty places have the name "empty"
 * @property buildings max health of the buildings by side and name
 */
data class GsiPacket(
    val token: String? = null,
    val map: GsiMap? = null,
    val player: GsiPlayer? = null,
    val hero: GsiHero? = null,
    val items: Map<String, GsiItem>? = null,
    val minimap: List<GsiMark> = emptyList(),
    val buildings: Map<String, Map<String, Int>> = emptyMap(),
    val isWatching: Boolean = false,
    /** Names and levels. */
    val abilities: Map<String, Int> = emptyMap(),
    /** The talents that are taken: 1 and 2 are the sides of the level 10, 7 and 8 of the level 25. */
    val talents: Set<Int> = emptySet(),
    /** They stay in the packets for some seconds. */
    val kills: List<GsiKill> = emptyList(),
    val buybacks: List<GsiBuyback> = emptyList(),
)

/** @property victim number of the player, it says nothing about the side */
data class GsiKill(val victim: Int, val time: Float)

/** @property player number of the one who came back for gold, of either team: the same number as in [GsiKill] */
data class GsiBuyback(val player: Int, val time: Float)

@Serializable
data class GsiMap(
    val name: String? = null,
    @SerialName("matchid") val matchId: String? = null,
    @SerialName("game_time") val gameTime: Int? = null,
    @SerialName("clock_time") val clock: Int? = null,
    @SerialName("game_state") val state: String? = null,
    @SerialName("paused") val isPaused: Boolean = false,
    @SerialName("win_team") val winner: String? = null,
    @SerialName("customgamename") val customGame: String? = null,
    @SerialName("radiant_score") val radiantScore: Int = 0,
    @SerialName("dire_score") val direScore: Int = 0,
) {
    /** "Demo Hero" of the game: everything works there, but it is not a match to remember. */
    val isHeroDemo get() = name.orEmpty().startsWith("hero_demo")
}

@Serializable
data class GsiPlayer(
    @SerialName("accountid") val accountId: String? = null,
    val activity: String? = null,
    val kills: Int = 0,
    val deaths: Int = 0,
    val assists: Int = 0,
    @SerialName("last_hits") val lastHits: Int = 0,
    @SerialName("team_name") val team: String? = null,
    val gold: Int = 0,
    @SerialName("gpm") val goldPerMinute: Int = 0,
    @SerialName("gold_reliable") val reliableGold: Int = 0,
    @SerialName("gold_unreliable") val unreliableGold: Int = 0,
)

/** @property buybackCooldown seconds till the buyback is ready again, 0 - it is ready */
@Serializable
data class GsiHero(
    val name: String? = null,
    @SerialName("xpos") val x: Float? = null,
    @SerialName("ypos") val y: Float? = null,
    @SerialName("alive") val isAlive: Boolean = true,
    @SerialName("respawn_seconds") val respawnSeconds: Int = 0,
    @SerialName("buyback_cost") val buybackCost: Int = 0,
    @SerialName("buyback_cooldown") val buybackCooldown: Int = 0,
    @SerialName("health_percent") val healthPercent: Int = 0,
    @SerialName("silenced") val isSilenced: Boolean = false,
    @SerialName("stunned") val isStunned: Boolean = false,
    @SerialName("hexed") val isHexed: Boolean = false,
    @SerialName("disarmed") val isDisarmed: Boolean = false,
    @SerialName("aghanims_scepter") val hasScepter: Boolean = false,
    @SerialName("aghanims_shard") val hasShard: Boolean = false,
    val level: Int = 0,
    @SerialName("attributes_level") val attributes: Int = 0,
    @SerialName("smoked") val isSmoked: Boolean = false,
    @SerialName("muted") val isMuted: Boolean = false,
    @SerialName("magicimmune") val isMagicImmune: Boolean = false,
) {
    internal val place: Point? get() = if (x != null && y != null) Point(x, y) else null
}

/**
 * @property purchaser number of the player who paid, the same for all the things of one player
 * @property isReady it can be used this very moment
 */
@Serializable
data class GsiItem(val name: String? = null, val purchaser: Int? = null, @SerialName("can_cast") val isReady: Boolean = false)

/** One thing on the minimap. */
@Serializable
data class GsiMark(
    val image: String? = null,
    val team: Int? = null,
    @SerialName("unitname") val unit: String? = null,
    @SerialName("xpos") val x: Float = 0f,
    @SerialName("ypos") val y: Float = 0f,
) {
    internal val place: Point get() = Point(x, y)

    /** A hero of the team in [team], not an icon of an enemy; an invisible one has a mark of its own. */
    internal val isHero get() = image == "minimap_herocircle" || image == "minimap_heroinvis"
}

object GsiParser {

    private const val HERO_KILL = "CHAT_MESSAGE_HERO_KILL"
    private const val BUYBACK = "CHAT_MESSAGE_BUYBACK"

    private val json = Json { isLenient = true }

    /** null when it is not a packet at all. A section or a field of a wrong type is left out, the rest is read. */
    fun parse(text: String): GsiPacket? {
        val root = try {
            json.parseToJsonElement(text) as? JsonObject
        } catch (_: SerializationException) {
            null
        } ?: return null
        val map = root.section("map")?.read(GsiMap.serializer())
        return GsiPacket(
            token = (root.section("auth")?.get("token") as? JsonPrimitive)?.contentOrNull,
            map = map?.let { if (it.isHeroDemo) it.copy(matchId = NO_ID) else it },
            player = root.section("player")?.read(GsiPlayer.serializer()),
            hero = root.section("hero")?.read(GsiHero.serializer())?.withCooldownLeft(map?.gameTime ?: 0),
            items = root.section("items")?.sections()?.mapValues { (_, item) -> item.read(GsiItem.serializer()) },
            minimap = root.section("minimap")?.sections()?.values?.map { it.read(GsiMark.serializer()) }.orEmpty(),
            buildings = root.section("buildings")?.sections()?.mapValues { (_, side) -> side.maxHealth() }.orEmpty(),
            isWatching = listOf("player", "hero").any { root.section(it)?.run { "team2" in this || "team3" in this } == true },
            abilities = root.section("abilities")?.sections()?.values?.mapNotNull { it.level() }.orEmpty().toMap(),
            talents = root.section("hero")?.talents().orEmpty(),
            kills = root.events(HERO_KILL, ::GsiKill),
            buybacks = root.events(BUYBACK, ::GsiBuyback),
        )
    }

    /** Dota sends the moment of the game when the buyback is ready again, and it stays there after that. */
    private fun GsiHero.withCooldownLeft(now: Int) = copy(buybackCooldown = maxOf(0, buybackCooldown - now))

    private fun JsonObject.section(name: String): JsonObject? = get(name) as? JsonObject

    private fun JsonObject.sections(): Map<String, JsonObject> = mapNotNull { (name, value) -> (value as? JsonObject)?.let { name to it } }.toMap()

    private fun JsonObject.level(): Pair<String, Int>? {
        val name = (get("name") as? JsonPrimitive)?.contentOrNull ?: return null
        return (get("level") as? JsonPrimitive)?.intOrNull?.let { name to it }
    }

    private fun <T> JsonObject.events(type: String, create: (player: Int, time: Float) -> T): List<T> =
        (get("events") as? JsonArray)?.mapNotNull { (it as? JsonObject)?.event(type, create) }.orEmpty()

    /** The words of the event are one more json in a string. */
    private fun <T> JsonObject.event(type: String, create: (player: Int, time: Float) -> T): T? {
        val data = (get("data") as? JsonPrimitive)?.contentOrNull?.takeIf { type in it } ?: return null
        val event = try {
            json.parseToJsonElement(data) as? JsonObject
        } catch (_: SerializationException) {
            null
        }
        val player = (event?.get("playerid1") as? JsonPrimitive)?.intOrNull ?: return null
        return create(player, (event["time"] as? JsonPrimitive)?.floatOrNull ?: return null)
    }

    private fun JsonObject.talents(): Set<Int> =
        (1..8).filter { (get("talent_$it") as? JsonPrimitive)?.booleanOrNull == true }.toSet()

    private fun JsonObject.maxHealth(): Map<String, Int> =
        sections().mapNotNull { (name, building) -> (building["max_health"] as? JsonPrimitive)?.intOrNull?.let { name to it } }.toMap()

    @OptIn(ExperimentalSerializationApi::class)
    private fun <T> JsonObject.read(strategy: DeserializationStrategy<T>): T {
        val descriptor = strategy.descriptor
        val fitting = filter { (name, value) ->
            val index = descriptor.getElementIndex(name)
            index >= 0 && value.fits(descriptor.getElementDescriptor(index))
        }
        return json.decodeFromJsonElement(strategy, JsonObject(fitting))
    }

    @OptIn(ExperimentalSerializationApi::class)
    private fun JsonElement.fits(descriptor: SerialDescriptor): Boolean {
        if (this !is JsonPrimitive || this is JsonNull) return false
        return when (descriptor.kind) {
            PrimitiveKind.INT -> intOrNull != null
            PrimitiveKind.FLOAT -> floatOrNull != null
            PrimitiveKind.BOOLEAN -> booleanOrNull != null
            else -> true
        }
    }
}
