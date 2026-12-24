package n7.ad2.items.domain

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

/** The iPhone has no database, its shop comes right from the files. */
class ItemsDataTest {

    private val assets = mapOf(
        "items/shop.json" to """[{"name":"blink_dagger","type":"Secret"},{"name":"tango","type":"Consumables"},{"name":"aegis_of_the_immortal","type":"Boss Rewards"}]""",
        "items/names.json" to """{"tango":"Tango","aegis_of_the_immortal":"Aegis of the Immortal"}""",
        "items/tango/en/description.json" to """{"name":"Tango","cost":"90"}""",
        "items/blink_dagger/en/description.json" to """{"name":"Blink Dagger","cost":"2250"}""",
    )
    private val read = mutableListOf<String>()
    private val data = ItemsData({ path -> assets.getValue(path).also { read += path } }, Dispatchers.IO)

    @Test
    fun `the shop is shown in the order of its file with the names and the prices`() = runBlocking {
        val items = data.getListedItems().first()

        assertEquals(listOf("Blink Dagger", "Tango", "Aegis of the Immortal"), items.map { it.title })
        assertEquals(listOf(2250, 90, null), items.map { it.cost })
        assertEquals("file:///android_asset/items/tango/full.webp", items[1].imageUrl)
        assertEquals("Consumables", items[1].type)
    }

    @Test
    fun `asking again reads no files`() = runBlocking {
        data.getListedItems().first()
        val before = read.size
        data.getListedItems().first()

        assertEquals(before, read.size)
    }
}
