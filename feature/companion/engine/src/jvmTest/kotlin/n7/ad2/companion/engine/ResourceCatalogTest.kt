package n7.ad2.companion.engine

import com.google.common.truth.Expect
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Rule
import org.junit.Test
import java.io.File

class ResourceCatalogTest {

    @Test
    fun `every hero has an order of skills with names`() {
        heroes.forEach { hero ->
            val skills = hero.skills!!
            val abilities = skills.steps.filterNot { it.first().isDigit() }
            assertWithMessage(hero.valve).that(skills.names.keys).containsExactlyElementsIn(abilities.toSet())
            assertWithMessage(hero.valve).that(skills.steps.size).isAtLeast(18)
            assertWithMessage(hero.valve).that(skills.steps.filter { it.first().isDigit() }.map { it.take(2) }).containsExactly("10", "15", "20", "25").inOrder()
        }
    }

    @get:Rule
    val expect: Expect = Expect.create()

    private val assets = File("../../../core/database/src/main/assets")
    private val catalog = ResourceCatalog()
    private val items = valveNames("items").map { requireNotNull(catalog.item(it)) }
    private val heroes = valveNames("heroes").map { requireNotNull(catalog.hero(it)) }

    @Test
    fun `prices and recipes are those of the game`() {
        assertItem("black_king_bar", cost = 4050, recipe = 1450, "mithril_hammer" to 1600, "ogre_axe" to 1000)
        assertItem("heavens_halberd", cost = 2400, recipe = 425, "ogre_axe" to 1000, "helm_of_iron_will" to 975)
        assertItem("blade_mail", cost = 2350, recipe = 400, "broadsword" to 1000, "splintmail" to 950)
        assertItem("assault", cost = 5125, recipe = 1300, "buckler" to 425, "hyperstone" to 2000, "platemail" to 1400)
        assertItem("phase_boots", cost = 1450, recipe = 0, "boots" to 500, "chainmail" to 500, "blades_of_attack" to 450)
    }

    @Test
    fun `a part that is needed twice is there twice`() {
        assertThat(catalog.item("desolator")?.parts).containsExactly("mithril_hammer", "mithril_hammer", "blight_stone").inOrder()
    }

    @Test
    fun `a next level is the previous one and the same recipe`() {
        assertItem("dagon_2", cost = 4100, recipe = 1100, "dagon" to 3000)
        assertItem("travel_boots_2", cost = 4500, recipe = 2000, "travel_boots" to 2500)
    }

    @Test
    fun `parts and the recipe are the price of every item`() {
        items.filter { it.parts.isNotEmpty() }.forEach { item ->
            val parts = item.parts.map { part -> requireNotNull(catalog.item(part)) { "${item.valve} needs $part" } }
            assertWithMessage(item.valve).that(parts.sumOf(Item::cost) + item.recipeCost).isEqualTo(item.cost)
        }
    }

    @Test
    fun `only the secret shop sells these`() {
        val secret = listOf("platemail", "hyperstone", "demon_edge", "reaver", "relic", "mystic_staff", "ultimate_orb", "eagle", "void_stone")
        val usual = listOf("ogre_axe", "mithril_hammer", "blink", "broadsword", "black_king_bar", "tpscroll")

        assertThat(secret.filter { catalog.item(it)?.isSecretShop == true }).isEqualTo(secret)
        assertThat(usual.filter { catalog.item(it)?.isSecretShop == false }).isEqualTo(usual)
    }

    @Test
    fun `Valve names lead to the folders of the app`() {
        assertThat(catalog.item("assault")?.key).isEqualTo("assault_cuirass")
        assertThat(catalog.item("blink")?.key).isEqualTo("blink_dagger")
        assertThat(catalog.item("bfury")?.key).isEqualTo("battle_fury")
        assertThat(catalog.item("ultimate_scepter")?.key).isEqualTo("aghanim's_scepter")
    }

    // the page skips the recipe among the parts, so does the test; the next levels of Dagon have the name of the first one, its page is about all of them
    @Test
    fun `the items section of the app has the same prices and recipes`() {
        items.filter { it.key != null && !it.valve.startsWith("dagon_") }.forEach { item ->
            listOf("en", "ru").forEach { language ->
                val page = Json.parseToJsonElement(File(assets, "items/${item.key}/$language/description.json").readText()).jsonObject
                val parts = (page["consistFrom"] as? JsonArray).orEmpty().map { it.jsonPrimitive.content }.filterNot { "recipe" in it }

                expect.withMessage("${item.key} $language").that(page.getValue("cost").jsonPrimitive.content).isEqualTo("${item.cost}")
                expect.withMessage("${item.key} $language").that(parts).containsExactlyElementsIn(item.parts.map { catalog.item(it)?.key })
            }
        }
    }

    @Test
    fun `every item with a key has a picture`() {
        val withoutPicture = items.mapNotNull(Item::key).filterNot { File(assets, "items/$it/full.webp").exists() }

        assertThat(withoutPicture).isEmpty()
    }

    @Test
    fun `the app has a picture of every item of the shop`() {
        assertThat(items.filter { it.key == null }.map(Item::valve)).isEmpty()
    }

    @Test
    fun `names that are not items of the shop are not known`() {
        assertThat(catalog.item("recipe_black_king_bar")).isNull()
        assertThat(catalog.item("empty")).isNull()
        assertThat(catalog.hero("npc_dota_hero_nobody")).isNull()
    }

    @Test
    fun `goals are whole items and expensive parts by name and Dagon is there once`() {
        val goals = catalog.goals

        assertThat(goals.map(Item::name)).isInOrder()
        assertThat(goals.map(Item::name)).containsNoDuplicates()
        assertThat(goals.filter { it.key == null || it.parts.isEmpty() && it.cost < 900 }).isEmpty()
        assertThat(goals.map(Item::valve)).containsAtLeast("black_king_bar", "dagon", "travel_boots", "travel_boots_2", "magic_wand", "ogre_axe", "starforge")
        assertThat(goals.map(Item::valve)).containsNoneOf("dagon_2", "dagon_5", "chainmail")
    }

    @Test
    fun `every hero of the app is there with a face inside the picture`() {
        val folders = assets.resolve("heroes").listFiles(File::isDirectory).orEmpty().map(File::getName)

        assertThat(heroes.map(Hero::key)).containsExactlyElementsIn(folders)
        heroes.forEach { hero ->
            val (x, y, height) = hero.art
            assertWithMessage(hero.valve).that(height).isGreaterThan(0.05f)
            assertWithMessage(hero.valve).that(height).isLessThan(0.3f)
            assertWithMessage(hero.valve).that(listOf(x, y).all { it in 0f..1f }).isTrue()
        }
    }

    @Test
    fun `heroes have their names`() {
        val legion = requireNotNull(catalog.hero("npc_dota_hero_legion_commander"))

        assertThat(legion.name).isEqualTo("Legion Commander")
        assertThat(legion.key).isEqualTo("legion_commander")
        assertThat(catalog.hero("npc_dota_hero_necrolyte")?.key).isEqualTo("necrophos")
        assertThat(catalog.hero("npc_dota_hero_vengefulspirit")?.name).isEqualTo("Vengeful Spirit")
        assertThat(catalog.hero("npc_dota_hero_nevermore")?.name).isEqualTo("Shadow Fiend")
    }

    @Test
    fun `the first shopping is for 600 gold at most`() {
        assertThat(heroes.filter { it.start.isEmpty() }.map(Hero::key)).isEmpty()
        heroes.forEach { hero ->
            assertWithMessage(hero.valve).that(hero.start.sumOf { requireNotNull(catalog.item(it)).cost }).isIn(350..600)
            // more pictures do not fit the plate
            assertWithMessage(hero.valve).that(hero.start.distinct().size).isAtMost(7)
        }
    }

    @Test
    fun `the tiers of the jungle open at their minutes`() {
        assertThat(catalog.neutrals.map { it.start / 60 }).containsExactly(0, 15, 30, 50).inOrder()
        assertThat(catalog.neutrals.map { it.items.size }.min()).isAtLeast(5)
        assertThat(catalog.neutrals.first().items).contains("kobold_cup")
    }

    @Test
    fun `the builds are of known items worth saving for`() {
        heroes.forEach { hero ->
            assertWithMessage(hero.valve).that(hero.items.filter { (catalog.item(it)?.cost ?: 0) < 900 }).isEmpty()
            (hero.builds.now + hero.builds.before).forEach { assertWithMessage(hero.valve).that(it).containsNoDuplicates() }
        }
    }

    @Test
    fun `a hero is found by the number other services know it by`() {
        val names = Json.parseToJsonElement(File(assets, "patches/names.json").readText()).jsonObject.getValue("heroes").jsonObject
        val numbers = names.map { (number, hero) -> hero.jsonObject["name"]?.jsonPrimitive?.content to number.toInt() }.toMap()

        heroes.forEach { assertWithMessage(it.valve).that(catalog.hero(numbers.getValue(it.name))).isEqualTo(it) }
        assertThat(catalog.hero(97)?.name).isEqualTo("Magnus")
        assertThat(catalog.hero(9999)).isNull()
    }

    @Test
    fun `every hero has something to build`() {
        val poor = heroes.filter { it.items.size < 8 || it.builds.now.size + it.builds.before.size < 10 }

        assertThat(poor.map(Hero::key)).containsExactly("bex_&_bogg", "tinker", "elder_titan")
    }

    @Test
    fun `the usual minute of an item is known`() {
        val minutes = catalog.hero("npc_dota_hero_antimage")!!.builds.minutes
        assertThat(minutes["bfury"]).isIn(10..18)
        assertThat(minutes["bfury"]).isLessThan(minutes["abyssal_blade"])
        val all = heroes.map(Hero::builds)
        assertThat(all.count { it.minutes.size >= 10 }).isAtLeast(110)
        assertThat(all.flatMap { it.minutes.values }.all { it in 1..80 }).isTrue()
    }

    @Test
    fun `the next levels are made with the recipe of the first one`() {
        listOf("dagon_2", "dagon_5").forEach { assertThat(catalog.item(it)?.recipe).isEqualTo("recipe_dagon") }
        assertThat(catalog.item("travel_boots_2")?.recipe).isEqualTo("recipe_travel_boots")
        assertThat(catalog.item("ultimate_scepter_2")?.recipe).isEqualTo("recipe_ultimate_scepter_2")
    }

    @Test
    fun `long ultimates have their cooldown`() {
        fun ultimate(hero: String) = catalog.hero("npc_dota_hero_$hero")?.ultimate
        assertThat(ultimate("abaddon")).isEqualTo(Ultimate("Borrowed Time", listOf(85, 75, 65)))
        assertThat(ultimate("dark_willow")?.cooldown).containsExactly(100, 90, 80).inOrder()
        listOf("invoker", "drow_ranger", "sniper").forEach { assertWithMessage(it).that(ultimate(it)).isNull() }
        assertThat(heroes.count { it.ultimate != null }).isAtLeast(90)
        heroes.mapNotNull(Hero::ultimate).forEach { assertWithMessage(it.name).that(it.cooldown.first()).isAtLeast(40) }
    }

    @Test
    fun `it is known what is bought against whom`() {
        assertThat(catalog.against.getValue("sphere")).containsKey("npc_dota_hero_doom_bringer")
        assertThat(catalog.against.getValue("monkey_king_bar")).containsKey("npc_dota_hero_windrunner")
        catalog.against.forEach { (item, enemies) ->
            assertWithMessage(item).that(catalog.item(item)).isNotNull()
            assertWithMessage(item).that(enemies.keys.filter { catalog.hero(it) == null }).isEmpty()
            assertWithMessage(item).that(enemies.values.min()).isAtLeast(1.25f)
        }
    }

    @Test
    fun `every ability of a build has its key`() {
        heroes.mapNotNull { hero -> hero.skills?.let { hero.key to it } }.forEach { (key, build) ->
            // Multicast is always on, it has no place among the buttons
            assertWithMessage(key).that(build.names.keys - build.keys.keys - "ogre_magi_multicast").isEmpty()
            assertWithMessage(key).that("QWEDFR".toList()).containsAtLeastElementsIn(build.keys.values)
            assertWithMessage(key).that(build.keys.values).containsNoDuplicates()
        }
        val hoodwink = requireNotNull(catalog.hero("npc_dota_hero_hoodwink")?.skills)
        assertThat(hoodwink.keys).containsExactly("hoodwink_acorn_shot", 'Q', "hoodwink_bushwhack", 'W', "hoodwink_scurry", 'E', "hoodwink_sharpshooter", 'R')
        assertThat(hoodwink.ultimateLevels).containsExactly(6, 12, 18).inOrder()
        assertThat(catalog.hero("npc_dota_hero_meepo")?.skills?.ultimateLevels).containsExactly(4, 11, 18, 25).inOrder()
    }

    private fun assertItem(valve: String, cost: Int, recipe: Int, vararg parts: Pair<String, Int>) {
        val item = requireNotNull(catalog.item(valve))

        assertWithMessage(valve).that(item.cost).isEqualTo(cost)
        assertWithMessage(valve).that(item.recipeCost).isEqualTo(recipe)
        assertWithMessage(valve).that(item.parts.map { it to catalog.item(it)?.cost }).containsExactlyElementsIn(parts).inOrder()
    }

    private fun valveNames(file: String): List<String> {
        val text = File("src/commonMain/resources/companion/$file.json").readText()
        return Json.parseToJsonElement(text).jsonArray.map { it.jsonObject.getValue("valve").jsonPrimitive.content }
    }
}
