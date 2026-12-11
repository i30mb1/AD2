package n7.ad2.parser.heroes

import java.io.File
import n7.ad2.parser.heroes.valve.ValveHeroParser
import n7.ad2.parser.heroes.valve.ValvePatchNotes
import org.json.simple.JSONArray
import org.json.simple.JSONObject
import org.json.simple.parser.JSONParser
import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Offline tests on real responses saved in src/test/resources:
 *   - valve_abaddon_ru.json      https://www.dota2.com/datafeed/herodata?language=russian&hero_id=102
 *   - wiki_lion_*_trivia.html    Trivia section of https://dota2.fandom.com/(ru/)api.php?action=parse&page=Lion
 */
class HeroParserOfflineTest {

    private val abaddon: JSONObject by lazy { parse(rawAbaddon()) }

    private fun rawAbaddon(): JSONObject {
        val root = JSONParser().parse(File("src/test/resources/valve_abaddon_ru.json").readText()) as JSONObject
        val heroes = ((root["result"] as JSONObject)["data"] as JSONObject)["heroes"] as JSONArray
        return heroes.first() as JSONObject
    }

    private fun parse(hero: JSONObject): JSONObject = ValveHeroParser.parse(hero) { key, _ -> "images/abilities/$key.webp" }

    private fun ability(name: String, hero: JSONObject = abaddon): JSONObject = (hero["abilities"] as JSONArray)
        .filterIsInstance<JSONObject>()
        .first { it["name"] == name }

    private fun param(ability: JSONObject, label: String): JSONObject = (ability["params"] as JSONArray)
        .filterIsInstance<JSONObject>()
        .first { it["label"] == label }

    @Test
    fun `hero summary`() {
        assertEquals(ValveHeroParser.SCHEMA_VERSION, abaddon["schema"])
        assertEquals("Abaddon", abaddon["name"])
        assertEquals("universal", abaddon["primaryAttribute"])
        assertEquals("melee", abaddon["attackType"])
        assertEquals(1L, abaddon["complexity"])
        val roles = (abaddon["roles"] as JSONArray).filterIsInstance<JSONObject>().associate { it["role"] to it["level"] }
        assertEquals(mapOf("carry" to 1L, "support" to 2L, "durable" to 2L), roles)
        assertTrue((abaddon["bio"] as String).length > 100)
    }

    @Test
    fun `level 1 stats include what the attributes give`() {
        val stats = abaddon["stats"] as JSONObject
        assertEquals(582.0, stats["health"])
        assertEquals(303.0, stats["mana"])
        assertEquals(2.7, stats["armor"])
        // a universal hero gets 0.45 damage for each point of every attribute: 21 + 22 + 19 = 62 → +27.9, dota2.com shows 49-59
        assertEquals(49.9, stats["damageMin"])
        assertEquals(59.9, stats["damageMax"])
        // every point of intelligence adds 0.125% to the base 25% magic resistance since 7.42
        assertEquals(27.38, stats["magicResist"])
        assertEquals(325.0, stats["moveSpeed"])
    }

    @Test
    fun `aghanim texts and values come only from abilities the upgrade changes`() {
        // the datafeed keeps texts of upgrades the game no longer has, e.g. a scepter text on Juggernaut's Blade Fury
        val hero = rawAbaddon()
        val coil = (hero["abilities"] as JSONArray).filterIsInstance<JSONObject>().first { it["name_loc"] == "Mist Coil" }
        coil["scepter_loc"] = "Old scepter text"
        coil["shard_loc"] = "Old shard text"
        (coil["special_values"] as JSONArray).filterIsInstance<JSONObject>().forEach { value ->
            value["values_scepter"] = (JSONArray() as MutableList<Any?>).apply { add(100L) }
            value["values_shard"] = (JSONArray() as MutableList<Any?>).apply { add(50L) }
        }

        val parsed = ability("Mist Coil", parse(hero))
        assertNull(parsed["scepter"])
        assertNull(parsed["shard"])
        (parsed["params"] as JSONArray).filterIsInstance<JSONObject>().forEach { param ->
            assertNull(param.toString(), param["scepter"])
            assertNull(param.toString(), param["shard"])
        }
    }

    @Test
    fun `ability kinds`() {
        assertEquals("basic", ability("Mist Coil")["kind"])
        assertEquals("innate", ability("Withering Mist")["kind"])
        assertEquals("ultimate", ability("Borrowed Time")["kind"])
        assertEquals("images/abilities/abaddon_death_coil.webp", ability("Mist Coil")["image"])
    }

    @Test
    fun `ability header values`() {
        val coil = ability("Mist Coil")
        assertEquals("8/7/6/5", coil["cooldown"])
        assertEquals("50/55/60/65", coil["manaCost"])
        assertEquals("625", coil["castRange"])
        assertEquals("magical", coil["damageType"])
        assertEquals("allies_yes_enemies_no", coil["spellImmunity"])
        assertEquals(listOf("unit_target"), coil["behavior"])
        assertNull(coil["channelTime"])
    }

    @Test
    fun `placeholders in descriptions are resolved`() {
        val mist = ability("Withering Mist")["description"] as String
        assertTrue(mist, mist.contains("5 сек."))
        assertTrue(mist, mist.contains("29.5%"))
        assertTrue(mist, mist.contains("40%"))
        assertFalse(mist, mist.contains("%%"))
        assertFalse(mist, Regex("%[a-z_]+%").containsMatchIn(mist))
    }

    // Earth Spirit's Enchant Remnant has "< br>" in the datafeed, many texts have two spaces after a sentence
    @Test
    fun `line breaks with a space inside and double spaces of the datafeed`() {
        val hero = rawAbaddon()
        val coil = (hero["abilities"] as JSONArray).filterIsInstance<JSONObject>().first { it["name_loc"] == "Mist Coil" }
        coil["desc_loc"] = "Releases a coil.  Damages an enemy. < br>\nCan be cast on allies.<br/>Costs health."

        assertEquals("Releases a coil. Damages an enemy.\n\nCan be cast on allies.\nCosts health.", ability("Mist Coil", parse(hero))["description"])
    }

    // the RU patch notes of 7.41 have "в радиусе %friendly_hero_distance%" where the EN ones have the number
    @Test
    fun `values in patch notes are filled from the hero's abilities`() {
        val values = ValveHeroParser.values(rawAbaddon())
        assertEquals("95/170/245/320", values["damage_heal"])
        val note = JSONObject().apply {
            put("note", "Урон увеличен до %damage_per_second%, радиус — %unknown_value%")
            put("indent_level", 1L)
        }

        val notes = ValvePatchNotes.notes(JSONArray().apply { add(note) }, mapOf("damage_per_second" to "40/50/60/70"))

        assertEquals("Урон увеличен до 40/50/60/70, радиус — %unknown_value%", (notes.single() as JSONObject)["text"])
    }

    @Test
    fun `aghanim upgrades use their own values`() {
        assertTrue(ability("Aphotic Shield")["shard"] as String, (ability("Aphotic Shield")["shard"] as String).contains("75%"))
        assertTrue((ability("Borrowed Time")["scepter"] as String).contains("550"))
        assertNull(ability("Mist Coil")["scepter"])
    }

    @Test
    fun `params with talent bonus`() {
        val damage = param(ability("Mist Coil"), "УРОН/ЛЕЧЕНИЕ")
        assertEquals("95/170/245/320", damage["value"])
        assertEquals("+35", damage["talent"])
        assertEquals("40%", param(ability("Mist Coil"), "УРОН СЕБЕ")["value"])
        assertEquals("3", param(ability("Borrowed Time"), "ДЛИТЕЛЬНОСТЬ")["scepter"])
    }

    @Test
    fun `talents are paired by level`() {
        val talents = (abaddon["talents"] as JSONArray).filterIsInstance<JSONObject>()
        assertEquals(listOf(10L, 15L, 20L, 25L), talents.map { (it["level"] as Number).toLong() })
        assertEquals("+30 к урону в секунду от Curse of Avernus", talents[0]["right"])
        assertEquals("Aphotic Shield даёт +8 здоровья в секунду", talents[0]["left"])
        assertEquals("–10 сек. перезарядки Borrowed Time", talents[1]["right"])
        assertEquals("Mist Coil применяется по области радиусом 350", talents[3]["left"])
        talents.forEach { talent -> assertFalse(talent.toString(), talent.toString().contains("{s:")) }
    }

    // Disruptor's Kinetic Fence is given by the shard and its text needs the shard value, the base one is 0: "?% reduced knockback"
    @Test
    fun `text of an ability given by an upgrade uses the values of the upgrade`() {
        val hero = rawAbaddon()
        val coil = rawAbility(hero, "Mist Coil")
        coil["ability_is_granted_by_shard"] = true
        coil["desc_loc"] = "%knockback_pct%%% reduced knockback, %damage_heal% damage"
        coil["special_values"] = jsonArray(
            specialValue("knockback_pct", base = listOf(0L), shard = listOf(50L)),
            specialValue("damage_heal", base = listOf(95L, 170L), shard = emptyList()),
        )

        assertEquals("50% reduced knockback, 95/170 damage", ability("Mist Coil", parse(hero))["description"])
    }

    // RU talent of Techies: {s:bonus_stun_duration} is explosion_stun_duration 1.5, the same talent also sets the flag stun_on_explosion 1
    @Test
    fun `talent value is found by the end of its name`() {
        val hero = rawAbaddon()
        val talent = ((hero["talents"] as JSONArray).first() as JSONObject)
        talent["name_loc"] = "Взрыв оглушает на {s:bonus_stun_duration} сек."
        talent["special_values"] = JSONArray()
        fun bonus(value: Number) = JSONObject().apply {
            put("name", talent["name"])
            put("value", value)
            put("operation", 0L)
        }
        rawAbility(hero, "Mist Coil")["special_values"] = jsonArray(
            specialValue("stun_on_explosion").apply { put("bonuses", jsonArray(bonus(1L))) },
            specialValue("explosion_stun_duration").apply { put("bonuses", jsonArray(bonus(1.5))) },
        )

        val first = (parse(hero)["talents"] as JSONArray).first() as JSONObject
        assertEquals("Взрыв оглушает на 1.5 сек.", first["right"])
    }

    private fun rawAbility(hero: JSONObject, name: String): JSONObject = (hero["abilities"] as JSONArray)
        .filterIsInstance<JSONObject>()
        .first { it["name_loc"] == name }

    private fun specialValue(name: String, base: List<Long> = emptyList(), shard: List<Long> = emptyList()) = JSONObject().apply {
        put("name", name)
        put("values_float", jsonArray(*base.toTypedArray()))
        put("values_shard", jsonArray(*shard.toTypedArray()))
    }

    private fun jsonArray(vararg values: Any): JSONArray = JSONArray().apply { values.forEach { add(it) } }

    @Test
    fun `trivia collects every list and drops audio buttons`() {
        val en = parseTrivia(Jsoup.parse(File("src/test/resources/wiki_lion_en_trivia.html"), "UTF-8"))
        assertEquals(2, en.size)
        assertTrue(en[0].startsWith("In the transition from DotA to Dota 2"))
        en.forEach { assertFalse(it, it.contains("Link") || it.contains("▶")) }

        val ru = parseTrivia(Jsoup.parse(File("src/test/resources/wiki_lion_ru_trivia.html"), "UTF-8"))
        assertTrue(ru.isNotEmpty())
        assertTrue(ru[0].startsWith("При переходе из DotA в Dota 2"))
    }
}
