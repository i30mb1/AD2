package n7.ad2.parser.heroes

import org.json.simple.JSONObject
import org.json.simple.parser.JSONParser
import org.junit.Assert.*
import org.junit.Test

class CatalogRefreshTest {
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
