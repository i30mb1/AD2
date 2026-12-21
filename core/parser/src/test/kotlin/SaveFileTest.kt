package n7.ad2.parser

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SaveFileTest {
    @get:Rule val folder = TemporaryFolder()

    @Test fun preservesCheckoutPathOnCaseSensitiveSystems() {
        val dir = folder.newFolder("AD2 checkout", "items")
        assertTrue(saveFile(dir.path, "list.json", "[]"))
        assertTrue(dir.resolve("list.json").exists())
        assertFalse(saveFile(dir.path, "list.json", "[]"))
    }
}
