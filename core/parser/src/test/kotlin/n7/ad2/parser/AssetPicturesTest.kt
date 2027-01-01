package n7.ad2.parser

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The apps take the folder of pictures whole, so a picture nobody opens makes both of them heavier. */
class AssetPicturesTest {

    private val assets = File("../database/src/main/assets")

    @Test
    fun `pictures of abilities lie in their own folder, next to it only what is opened by name`() {
        val opened = setOf(
            "aghanim's_scepter_symbol.webp",
            "aghanim's_shard_symbol.webp",
            "black_hole.webp", // docs/superpowers/mockups/2026-10-31-games-art.html
        )
        assertEquals(opened, File(assets, "images").listFiles { file -> file.isFile }.orEmpty().map { it.name }.toSet())
    }

    @Test
    fun `every picture of a description is there`() {
        val pictures = assets.walk().filter { it.name == "description.json" }
            .flatMap { picture.findAll(it.readText().replace("\\/", "/")).map(MatchResult::value) }
            .toSet()
        assertTrue(pictures.size > 700)
        assertEquals(emptyList<String>(), pictures.filterNot { File(assets, it).exists() })
    }

    private val picture = Regex("""images/abilities/[^"/]+\.webp""")
}
