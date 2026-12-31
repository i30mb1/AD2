package n7.ad2.parser.patch

import n7.ad2.parser.LocaleHeroes
import n7.ad2.parser.assetsDatabase
import n7.ad2.parser.heroes.valve.ValveApi
import n7.ad2.parser.saveFile
import org.json.simple.JSONObject

fun main() = println(if (PatchNames.save()) "✓ patches/names.json" else "- patches/names.json: no changes")

/**
 * `patches/names.json`: whose number is it. Valve writes the changes of a patch down by the numbers of the heroes, the items and the abilities,
 * and the app loads a new patch by itself. Run it after a patch that brings something new:
 *
 *     ./gradlew :core:parser:runPatchNames
 *
 * `name` is English and finds the files of a hero and of an item, `ru` is there when the game has another one in Russian,
 * `file` when the files have another name.
 */
internal object PatchNames {

    class Named(val id: Long, val key: String, val name: String, val russian: String)

    // the changes of the bear are written apart from the ones of his master, the list of the heroes does not have him
    private const val SPIRIT_BEAR = "1961"
    private const val TALENT = "special_bonus_"

    fun save(): Boolean = saveFile(
        "$assetsDatabase/patches",
        "names.json",
        json(named("herolist", "heroes"), named("itemlist", "itemabilities"), named("abilitylist", "itemabilities")),
    )

    fun json(heroes: List<Named>, items: List<Named>, abilities: List<Named>): String = section(
        "heroes" to names(heroes) + (SPIRIT_BEAR to entry("Spirit Bear", "Spirit Bear", file = "Lone Druid")),
        "items" to names(items),
        "abilities" to names(abilities.filterNot { it.key.startsWith(TALENT) }) { it.key },
    )

    private fun named(list: String, field: String): List<Named> {
        val russian = ValveApi.names(list, field, LocaleHeroes.RU).associateBy { it.id }
        return ValveApi.names(list, field, LocaleHeroes.EN).map { Named(it.id, it.key, it.name, russian[it.id]?.name.orEmpty().ifEmpty { it.name }) }
    }

    private fun names(all: List<Named>, file: (Named) -> String? = { null }): Map<String, JSONObject> =
        all.filter { it.name.isNotBlank() }.sortedBy { it.id }.associate { "${it.id}" to entry(it.name, it.russian, file(it)) }

    private fun entry(name: String, russian: String, file: String?) = JSONObject().apply {
        put("name", name)
        if (russian != name) put("ru", russian)
        if (file != null) put("file", file)
    }

    /** A name on a line: a new patch is a few lines of a diff. */
    private fun section(vararg sections: Pair<String, Map<String, JSONObject>>): String = sections.joinToString(",\n", "{\n", "\n}\n") { (name, entries) ->
        entries.entries.joinToString(",\n", "\"$name\": {\n", "\n}") { (id, entry) -> "\"$id\": ${entry.toJSONString()}" }
    }
}
