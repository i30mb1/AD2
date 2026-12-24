package n7.ad2.companion.engine

/**
 * Places that Dota does not send. They are the entities of the map of patch 7.42 (game/dota/maps/dota.vpk of 18.12.2026,
 * default_ents.vents_c): dota_item_rune_spawner_powerup and ent_dota_fountain. Look again when a patch moves the river.
 */
val dotaMap = MapPlaces(
    runeTop = Point(-1640f, 1112f),
    runeBottom = Point(1180f, -1216f),
    fountainRadiant = Point(-7456f, -6938f),
    fountainDire = Point(7152f, 6592f),
)
