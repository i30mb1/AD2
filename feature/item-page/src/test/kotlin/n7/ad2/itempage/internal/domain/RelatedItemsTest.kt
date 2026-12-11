package n7.ad2.itempage.internal.domain

import n7.ad2.itempage.internal.domain.usecase.relatedItems
import n7.ad2.items.domain.model.Item
import org.junit.Assert.assertEquals
import org.junit.Test

/** The item page ends with the other items of the same shop section, so the neighbours are one tap away. */
class RelatedItemsTest {

    private fun item(name: String, type: String, cost: Int? = 100) = Item(name, name, "file:///android_asset/items/$name/full.webp", type, false, cost)

    private val shop = listOf(item("Iron Branch", "Attributes", 50), item("circlet", "Attributes", 155), item("tango", "Consumables", 90), item("crown", "Attributes", 450))

    @Test
    fun `the neighbours are the other items of the same section, in the order of the shop`() {
        val related = relatedItems(shop, key = "circlet")

        assertEquals(listOf("iron_branch", "crown"), related.map { it.key })
        assertEquals(listOf(50, 450), related.map { it.cost })
    }

    @Test
    fun `the item is found whatever the spelling of its name in the shop`() {
        assertEquals(listOf("circlet", "crown"), relatedItems(shop, key = "iron_branch").map { it.key })
    }

    @Test
    fun `an item the shop does not list and an item alone in its section have no neighbours`() {
        assertEquals(emptyList<String>(), relatedItems(shop, key = "aegis").map { it.key })
        assertEquals(emptyList<String>(), relatedItems(shop, key = "tango").map { it.key })
    }
}
