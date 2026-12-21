package n7.ad2.parser.heroes

import n7.ad2.parser.editor.Edit
import n7.ad2.parser.editor.EditorStore
import n7.ad2.parser.editor.HeroTexts
import org.json.simple.JSONObject
import org.json.simple.parser.JSONParser
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class CatalogRefreshTest {
    @get:Rule val folder = TemporaryFolder()

    @Test fun refreshPreservesVerifiedWikiButDropsStaleGameText() {
        val store = EditorStore(folder.root)
        val file = folder.root.resolve("core/database/src/main/assets/heroes/axe/en/description.json")
        file.parentFile.mkdirs()
        file.writeText("""{"abilities":[],"short":"2 seconds","trivia":["Wiki"]}""")
        val edits = mapOf(
            "trivia" to Edit(listOf("Reviewed"), listOf("Wiki")),
            "short" to Edit("Two seconds", "2 seconds"),
        )
        store.saveDraft("axe", "en", HeroTexts("editor", HeroTexts.now(), edits))
        store.accept("axe", "en")

        val fresh = JSONParser().parse("""{"abilities":[],"short":"3 seconds"}""") as JSONObject
        keepEditorialContent(store.source("axe", "en"), fresh)
        val result = store.withVerified("axe", "en", fresh)
        assertEquals("3 seconds", result["short"])
        assertEquals(listOf("Reviewed"), result["trivia"])
        assertEquals(listOf("trivia"), result["verified"])
        assertEquals(listOf("Wiki"), store.accepted("axe", "en")!!.edits.getValue("trivia").source)
    }

    @Test fun keepsEditorialContentButRefreshesStatsAndMatchesAbilitiesByKey() {
        val old = JSONParser().parse("""{"wiki":{"guide":{"tips":[]}},"trivia":["text"],"abilities":[{"key":"a","wikiNotes":["note"]}],"stats":{"health":50}}""") as JSONObject
        val fresh = JSONParser().parse("""{"abilities":[{"key":"b"},{"key":"a"}],"stats":{"health":90}}""") as JSONObject
        keepEditorialContent(old, fresh)
        assertEquals(old["wiki"], fresh["wiki"])
        assertEquals(old["trivia"], fresh["trivia"])
        assertEquals(90L, (fresh["stats"] as JSONObject)["health"])
        val abilities = fresh["abilities"] as List<*>
        assertNull((abilities[0] as JSONObject)["wikiNotes"])
        assertEquals(listOf("note"), (abilities[1] as JSONObject)["wikiNotes"])
    }
}
