package n7.ad2.items.internal

import n7.ad2.items.resources.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/** The sections of the shop come from the data in English, the list names them in the language of the app. */
class ItemSectionTitleTest {

    @Test
    fun `every section of the shop has a name of its own`() {
        val types = listOf(
            "Consumables", "Attributes", "Equipment", "Miscellaneous", "Secret", "Accessories", "Support", "Magical", "Armor", "Weapons", "Artifacts", "Boss Rewards",
            "Neutral Items Tier 1", "Neutral Items Tier 2", "Neutral Items Tier 3", "Neutral Items Tier 4", "Neutral Items Tier 5",
        )

        types.forEach { type -> assertNotNull(type, sectionTitleRes(type)) }
        assertEquals(types.size, types.map(::sectionTitleRes).distinct().size)
    }

    @Test
    fun `the name is found whatever the case of the type`() {
        assertEquals(Res.string.items_section_consumables, sectionTitleRes("consumables"))
    }

    @Test
    fun `a section the app does not know keeps the name from the data`() {
        assertNull(sectionTitleRes("Brand New Shop"))
    }
}
