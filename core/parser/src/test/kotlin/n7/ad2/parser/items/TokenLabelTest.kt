package n7.ad2.parser.items

import org.junit.Assert.assertEquals
import org.junit.Test

/** A bonus is written with a token (`+$attack_range_melee`), an unknown one gets into the app as it is, in English. */
class TokenLabelTest {

    @Test
    fun `tokens have the words of the game in both languages`() {
        val russian = listOf("attack_range_melee", "restoration_amp", "aoe_bonus").map { tokenLabel(it, Language.RU) }
        val english = listOf("attack_range_melee", "restoration_amp", "aoe_bonus").map { tokenLabel(it, Language.EN) }

        assertEquals(listOf("к дальности атаки (в ближнем бою)", "к пополнению здоровья", "к радиусу заклинаний"), russian)
        assertEquals(listOf("Attack Range (Melee Only)", "Health Restoration", "Area of Effect"), english)
    }
}
