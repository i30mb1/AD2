package n7.ad2.parser.items

import org.junit.Assert.assertEquals
import org.junit.Test

/** `scripts/npc/neutral_items.txt`: an item that is not read from it counts as removed from the game and loses its files. */
class NeutralTiersTest {

    // the shape since 7.42: the items of a tier are split into pools
    @Test
    fun `items of every pool with their tier, without the enhancements`() {
        val text = """
            "neutral_items"
            {
                "neutral_tiers"
                {
                    "1"
                    {
                        "start_time" "0:00"
                        "item_pools"
                        {
                            "pool_a" { "options" "1" "items" { "item_chipped_vest" "1" } }
                            "pool_b" { "options" "1" "items" { "item_dormant_curio" "1" "item_weighted_dice" "1" } }
                        }
                        "enhancements" { "global" { "item_enhancement_quickened" "1" } }
                    }
                    "5" { "item_pools" { "pool_a" { "items" { "item_book_of_the_dead" "1" } } } }
                }
            }
        """.trimIndent()

        assertEquals(
            mapOf("item_chipped_vest" to 1, "item_dormant_curio" to 1, "item_weighted_dice" to 1, "item_book_of_the_dead" to 5),
            neutralTiers(text),
        )
    }

    @Test(expected = IllegalStateException::class)
    fun `a tier without items is an unknown format, not an empty pool`() {
        neutralTiers(""""neutral_items" { "neutral_tiers" { "1" { "somewhere_else" { "item_chipped_vest" "1" } } } }""")
    }
}
