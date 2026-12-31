package n7.ad2.companion.engine

/** A handful of items with the prices of 7.42a, odd_thing is made up. */
internal object FakeCatalog : Catalog {

    private val items = listOf(
        part("ogre_axe", 1000),
        part("mithril_hammer", 1600),
        part("helm_of_iron_will", 975),
        part("broadsword", 1000),
        part("splintmail", 950),
        part("platemail", 1400, isSecretShop = true),
        part("hyperstone", 2000, isSecretShop = true),
        part("eaglesong", 2800, isSecretShop = true),
        part("boots", 500),
        part("chainmail", 500),
        part("blades_of_attack", 450),
        part("circlet", 155),
        part("tango", 90),
        part("branches", 55),
        part("blink", 2250),
        part("aghanims_shard", 1400),
        built("buckler", 425, 270, "circlet"),
        built("bracer", 505, 350, "circlet"),
        built("black_king_bar", 4050, 1450, "ogre_axe", "mithril_hammer"),
        built("heavens_halberd", 2400, 425, "ogre_axe", "helm_of_iron_will"),
        built("blade_mail", 2350, 400, "broadsword", "splintmail"),
        built("assault", 5125, 1300, "buckler", "platemail", "hyperstone"),
        built("lotus", 4000, 2600, "platemail"),
        built("phase_boots", 1450, 0, "boots", "chainmail", "blades_of_attack"),
        built("travel_boots", 2500, 2000, "boots"),
        built("travel_boots_2", 4500, 2000, "travel_boots").copy(recipe = "recipe_travel_boots"),
        built("desolator", 3500, 300, "mithril_hammer", "mithril_hammer"),
        built("swift_blink", 6800, 1750, "blink", "eaglesong"),
        built("ultimate_scepter", 4200, 3200, "ogre_axe"),
        built("ultimate_scepter_2", 5800, 1600, "ultimate_scepter"),
        built("odd_thing", 3000, 0, "ogre_axe", "nobody_knows"),
    ).associateBy(Item::valve)

    private val skills = SkillBuild(
        steps = listOf("press", "odds", "press", "courage", "press", "duel"),
        names = mapOf("odds" to "Overwhelming Odds", "press" to "Press the Attack", "courage" to "Moment of Courage", "duel" to "Duel"),
        ultimate = "duel",
    )

    private val start = listOf("circlet", "tango", "branches", "branches")

    private val heroes = listOf(
        hero(LEGION, "phase_boots", "blink", "blade_mail", "black_king_bar", "heavens_halberd", "assault", "desolator", "travel_boots"),
        hero(SNIPER, "bracer", "aghanims_shard", "ultimate_scepter", "phase_boots", "swift_blink"),
        hero(LONE_DRUID, "phase_boots", "desolator"),
    ).plus((1..9).map { hero("npc_dota_hero_$it", "blink").copy(ultimate = Ultimate("ultimate_$it", listOf(100, 80, 60)).takeIf { _ -> it != 9 }) }).associateBy(Hero::valve)

    override val goals: List<Item> = items.values.filter { it.parts.isNotEmpty() }

    override val neutrals = listOf(NeutralTier(0, setOf("first_tier")), NeutralTier(900, setOf("second_tier")))

    override val against = mapOf("heavens_halberd" to mapOf("npc_dota_hero_1" to 3f, "npc_dota_hero_2" to 1.5f))

    override fun item(valve: String): Item? = items[valve]

    override fun hero(valve: String): Hero? = heroes[valve]

    override fun hero(id: Int): Hero? = hero("npc_dota_hero_$id")

    fun get(valve: String): Item = items.getValue(valve)

    fun all(vararg valves: String): List<Item> = valves.map(::get)

    private fun part(valve: String, cost: Int, isSecretShop: Boolean = false) = Item(valve, valve, valve, cost, emptyList(), 0, isSecretShop)

    private fun built(valve: String, cost: Int, recipeCost: Int, vararg parts: String) = Item(valve, valve, valve, cost, parts.toList(), recipeCost, false)

    private fun hero(valve: String, vararg build: String) =
        Hero(valve, valve, valve, Builds(listOf(build.toList())), HeroArt(.5f, .5f, .2f), skills.takeIf { valve == LEGION }, start.takeIf { valve == LEGION }.orEmpty())
}

internal const val LEGION = "npc_dota_hero_legion_commander"
internal const val SNIPER = "npc_dota_hero_sniper"
internal const val LONE_DRUID = "npc_dota_hero_lone_druid"

internal fun bag(vararg names: String): Map<String, Int> = names.toList().groupingBy { it }.eachCount()
