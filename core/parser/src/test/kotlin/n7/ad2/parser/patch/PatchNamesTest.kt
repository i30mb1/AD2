package n7.ad2.parser.patch

import java.io.File
import org.json.simple.JSONArray
import org.json.simple.JSONObject
import org.json.simple.parser.JSONParser
import org.junit.Assert.assertEquals
import org.junit.Test

/** `patches/names.json`: Valve writes the changes of a patch down by numbers, the app has to know whose they are. */
class PatchNamesTest {

    private fun named(id: Long, key: String, name: String, russian: String = name) = PatchNames.Named(id, key, name, russian)

    private fun parse(json: String) = JSONParser().parse(json) as JSONObject

    @Test
    fun `a name is found by its number, the Russian one only when it is another`() {
        val names = PatchNames.json(
            heroes = listOf(named(1, "npc_dota_hero_antimage", "Anti-Mage")),
            items = listOf(named(1, "item_blink", "Blink Dagger"), named(2091, "item_tier1_token", "Tier 1 Token", "Жетон 1 разряда")),
            abilities = listOf(named(5003, "antimage_mana_break", "Mana Break")),
        )
        assertEquals(
            parse(
                """{
                "heroes": {"1": {"name": "Anti-Mage"}, "1961": {"name": "Spirit Bear", "file": "Lone Druid"}},
                "items": {"1": {"name": "Blink Dagger"}, "2091": {"name": "Tier 1 Token", "ru": "Жетон 1 разряда"}},
                "abilities": {"5003": {"name": "Mana Break", "file": "antimage_mana_break"}}
                }""",
            ),
            parse(names),
        )
    }

    @Test
    fun `what has no name and the talents are left out, the notes tell about a talent in words`() {
        val abilities = listOf(named(0, "dota_base_ability", ""), named(7039, "special_bonus_attack_damage_251", "+{s:value} Damage"))
        assertEquals(emptyMap<String, Any>(), parse(PatchNames.json(emptyList(), emptyList(), abilities))["abilities"])
    }

    @Test
    fun `the file of the app knows every number of 7_42 and 7_42a`() {
        val names = parse(File("../database/src/main/assets/patches/names.json").readText())
        val patches = parse(checkNotNull(javaClass.getResource("/patch_ids.json")).readText())
        val unknown = patches.flatMap { (patch, kinds) ->
            (kinds as JSONObject).flatMap { (kind, ids) -> (ids as JSONArray).filter { "$it" !in names[kind] as JSONObject }.map { "$patch $kind $it" } }
        }
        assertEquals(emptyList<String>(), unknown)
    }
}
