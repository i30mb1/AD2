package n7.ad2.companion.engine

internal val PLACES = MapPlaces(
    runeTop = Point(-1600f, 1100f),
    runeBottom = Point(1200f, -1300f),
    fountainRadiant = Point(-7456f, -6938f),
    fountainDire = Point(7152f, 6592f),
)

internal const val OWN_ID = 4

internal fun slots(vararg names: String, purchaser: Int = OWN_ID): Map<String, GsiItem> =
    names.withIndex().associate { (index, name) -> "slot$index" to GsiItem("item_$name", purchaser) }

internal fun stash(vararg names: String): Map<String, GsiItem> =
    names.withIndex().associate { (index, name) -> "stash$index" to GsiItem("item_$name", OWN_ID) }

internal val SCROLL = mapOf("teleport0" to GsiItem("item_tpscroll", OWN_ID))

/** A player of Radiant in the lane, everything is calm. */
internal fun packet(
    clock: Int = 0,
    gold: Int = 0,
    at: Point = Point(-5000f, -500f),
    items: Map<String, GsiItem> = SCROLL,
    minimap: List<GsiMark> = emptyList(),
    towerHealth: Int = 1800,
    map: (GsiMap) -> GsiMap = { it },
    player: (GsiPlayer) -> GsiPlayer = { it },
    hero: (GsiHero) -> GsiHero = { it },
) = GsiPacket(
    map = map(
        GsiMap(
            name = "start",
            matchId = "77",
            gameTime = clock + 100,
            clock = clock,
            state = if (clock < 0) "DOTA_GAMERULES_STATE_PRE_GAME" else "DOTA_GAMERULES_STATE_GAME_IN_PROGRESS",
            winner = "none",
        ),
    ),
    player = player(GsiPlayer(accountId = "owner", activity = "playing", team = "radiant", gold = gold)),
    hero = hero(GsiHero(name = LEGION, x = at.x, y = at.y, isAlive = true, healthPercent = 100)),
    items = items,
    minimap = minimap,
    buildings = mapOf("radiant" to mapOf("dota_goodguys_tower1_top" to towerHealth)),
)

internal val MENU = GsiPacket(player = GsiPlayer())

internal fun ally(at: Point) = GsiMark("minimap_herocircle", 2, SNIPER, at.x, at.y)

internal fun secretShop(at: Point) = GsiMark("minimap_secretshop", 5, "", at.x, at.y)

internal fun GsiHero.dead(seconds: Int) = copy(isAlive = false, respawnSeconds = seconds, healthPercent = 0)
