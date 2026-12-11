package n7.ad2.parser.editor

import org.json.simple.JSONArray
import org.json.simple.JSONObject
import org.json.simple.parser.JSONParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What a person wrote about a hero lies over the texts of the parser, field by field. */
class HeroEditsTest {

    private fun json(text: String) = JSONParser().parse(text) as JSONObject

    private val source
        get() = json(
            """{"name":"Axe","short":"Short","bio":"Bio","trivia":["Fact"],"stats":{"health":700.0},
            "abilities":[{"key":"axe_call","name":"Call","description":"Taunts for 2 seconds","notes":["Note"],"scepter":null,"shard":"Shard text"}],
            "talents":[{"level":10,"left":"L10","right":"R10"}],
            "wiki":{"guide":{"playstyle":{"text":"Fights","pros":["Strong"],"cons":[]}}}}""",
        )

    private fun edit(value: Any?, source: Any?) = Edit(value, source)

    @Test
    fun `an edit replaces the text and is marked as verified`() {
        val result = HeroEdits.apply(source, mapOf("ability/axe_call/description" to edit("Forces enemies to attack", "Taunts for 2 seconds"), "talent/10/left" to edit("Left", "L10")))

        assertEquals("Forces enemies to attack", HeroEdits.read(result.description, "ability/axe_call/description"))
        assertEquals("Left", HeroEdits.read(result.description, "talent/10/left"))
        assertEquals(listOf("ability/axe_call/description", "talent/10/left"), result.description["verified"])
        // numbers stay with the parser
        assertEquals(700.0, (result.description["stats"] as JSONObject)["health"])
        assertTrue(result.stale.isEmpty())
    }

    @Test
    fun `a guide is written where the wiki has none`() {
        val items = JSONParser().parse("""[{"title":"Старт","level":3,"entries":[{"name":"Tango","icon":"items/tango/full.webp","lines":["Лечит"]}]}]""") as JSONArray
        val result = HeroEdits.apply(source, mapOf("items" to edit(items, null)))

        assertEquals(items, (result.description["wiki"] as JSONObject)["recommendedItems"])
    }

    // the patch changed 2 seconds to 3: the text of the person would lie to the player
    @Test
    fun `a game text changed by a patch wins until a person checks it again`() {
        val patched = source
        HeroEdits.write(patched, "ability/axe_call/description", "Taunts for 3 seconds")

        val result = HeroEdits.apply(patched, mapOf("ability/axe_call/description" to edit("Forces for 2 seconds", "Taunts for 2 seconds")))

        assertEquals("Taunts for 3 seconds", HeroEdits.read(result.description, "ability/axe_call/description"))
        assertEquals(setOf("ability/axe_call/description"), result.stale)
        assertFalse("verified" in result.description)
    }

    @Test
    fun `a wiki text changed on the wiki does not touch what a person wrote`() {
        val value = json("""{"text":"Mine","pros":[],"cons":[]}""")
        val result = HeroEdits.apply(source, mapOf("guide" to edit(value, json("""{"text":"Old wiki","pros":[],"cons":[]}"""))))

        assertEquals(value, HeroEdits.read(result.description, "guide"))
        assertTrue(result.stale.isEmpty())
    }

    @Test
    fun `an edit of an ability the game no longer has is left out`() {
        val result = HeroEdits.apply(source, mapOf("ability/axe_old/description" to edit("Text", "Old"), "ability/axe_old/wikiNotes" to edit(JSONArray(), null)))

        assertEquals(setOf("ability/axe_old/description", "ability/axe_old/wikiNotes"), result.stale)
        assertEquals(source, result.description)
    }

    @Test
    fun `reverting gives back what the parser wrote`() {
        val edits = mapOf(
            "bio" to edit("My bio", "Bio"),
            "items" to edit(JSONArray().apply { add("x") }, null),
            "tips" to edit(JSONArray().apply { add("y") }, null),
            "guide" to edit(json("""{"text":"Mine","pros":[],"cons":[]}"""), HeroEdits.read(source, "guide")),
        )

        assertEquals(source, HeroEdits.revert(HeroEdits.apply(source, edits).description, edits))
    }

    @Test
    fun `fields a person can edit`() {
        val paths = HeroEdits.fields(source).map { it.path }

        assertTrue(paths.containsAll(listOf("short", "bio", "trivia", "guide", "items", "counters", "tips", "ability/axe_call/description", "ability/axe_call/notes", "ability/axe_call/shard", "talent/10/right")))
        // no scepter upgrade in the game, nothing to describe
        assertFalse("ability/axe_call/scepter" in paths)
        assertNull(HeroEdits.read(source, "items"))
    }

    @Test
    fun `only tags the app draws are kept in a text`() {
        assertEquals("<b>Bold</b> text\nline", EditValue.normalize(EditKind.TEXT, "<b>Bold</b> <script>text</script><br>line  ") { true })
        assertEquals(listOf("One", "Two"), EditValue.normalize(EditKind.LINES, JSONArray().apply { addAll(listOf(" One ", "", "Two")) }) { true })
    }

    @Test
    fun `an icon the app does not have is refused`() {
        val sections = JSONParser().parse("""[{"title":"Старт","level":3,"entries":[{"name":"X","icon":"../../secret","lines":["a"]}]}]""")
        val error = runCatching { EditValue.normalize(EditKind.SECTIONS, sections) { false } }.exceptionOrNull()
        assertTrue(error.toString(), error is IllegalArgumentException)
    }

    @Test
    fun `empty entries and sections disappear`() {
        val sections = JSONParser().parse("""[{"title":"Старт","level":3,"entries":[{"name":null,"icon":null,"lines":["  "]}]},{"title":"Итог","level":3,"entries":[{"lines":["a"]}]}]""")
        val expected = JSONParser().parse("""[{"title":"Итог","level":3,"entries":[{"name":null,"icon":null,"lines":["a"]}]}]""")
        assertEquals(expected, EditValue.normalize(EditKind.SECTIONS, sections) { true })
    }
}
