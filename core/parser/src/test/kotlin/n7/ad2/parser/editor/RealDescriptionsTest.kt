package n7.ad2.parser.editor

import java.io.File
import org.json.simple.JSONObject
import org.json.simple.parser.JSONParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The panel on the descriptions the app ships. */
class RealDescriptionsTest {

    private val assets = File("../database/src/main/assets")
    private val files = File(assets, "heroes").walk().filter { it.name == "description.json" }.toList()

    @Test
    fun `a text marked as right stays as it is`() {
        assertTrue(files.size > 250)
        val changed = files.flatMap { file ->
            val description = JSONParser().parse(file.readText()) as JSONObject
            HeroEdits.fields(description).mapNotNull { field ->
                val value = HeroEdits.read(description, field.path) ?: return@mapNotNull null
                val normalized = runCatching { EditValue.normalize(field.kind, value) { File(assets, it).exists() } }.getOrElse { it.message }
                "${file.parentFile.parentFile.name}/${file.parentFile.name} ${field.path}: $normalized\n   was $value".takeUnless { HeroEdits.same(normalized, value) }
            }
        }
        assertEquals("", changed.take(5).joinToString("\n"))
    }

    @Test
    fun `accepting changes nothing but the accepted text`() {
        files.forEach { file ->
            val text = file.readText()
            assertEquals(file.path, text, (JSONParser().parse(text) as JSONObject).copy().toJSONString())
        }
    }
}
