package n7.ad2.parser.items

import org.junit.Assert.assertEquals
import org.junit.Test

/** The wiki counts what the attributes of an item give, and the count stays on the page after a patch has changed the attributes. */
class WikiInformationTest {

    private val head = "Атрибуты этого предмета дают следующие дополнительные бонусы:"

    @Test
    fun `a count of the current attributes stays`() {
        val lines = listOf(head, "240 здоровья и 1,2 восстановления здоровья.", "12 основного урона от атаки героям силы.", "Уклонение псевдослучайное.")

        assertEquals(lines, freshInformation(lines, listOf("+12 к силе", "+4.5 к броне")))
    }

    @Test
    fun `a count of the old attributes goes, the rest stays`() {
        val lines = listOf("Передаваемый предмет.", head, "500 здоровья и 2 восстановления здоровья.", "20 основного урона от атаки героям силы.", "Уклонение псевдослучайное.")

        assertEquals(listOf("Передаваемый предмет.", "Уклонение псевдослучайное."), freshInformation(lines, listOf("+12 к силе")))
    }

    @Test
    fun `the item has no attributes any more`() {
        val lines = listOf("The item's attributes grants the following additional bonuses:", "660 health and 2.7 health regeneration.", "30 main attack damage to heroes.")

        assertEquals(emptyList<String>(), freshInformation(lines, emptyList()))
    }

    @Test
    fun `all attributes, agility and intelligence are counted too`() {
        val lines = listOf(
            "The item's attributes grants the following additional bonuses:", "200 health and 0.9 health regeneration.",
            "240 mana, 1 mana regeneration and 2% flat base magic resistance.", "15 attack speed and 2.5 main armor.",
        )

        assertEquals(lines, freshInformation(lines, listOf("+10 All Attributes", "+10 Intelligence", "+5 Agility")))
        assertEquals(emptyList<String>(), freshInformation(lines, listOf("+10 All Attributes", "+20 Intelligence", "+5 Agility")))
        assertEquals(emptyList<String>(), freshInformation(lines, listOf("+10 All Attributes", "+10 Intelligence", "+9 Agility")))
    }

    @Test
    fun `levels are not checked`() {
        val lines = listOf("The item grants the following bonuses:", "120 health and 0.6 health regeneration.")

        assertEquals(lines, freshInformation(lines, listOf("+6/7/8 All Attributes")))
    }

    @Test
    fun `a heading that lost its list goes`() {
        assertEquals(listOf("Уклонение псевдослучайное."), freshInformation(listOf("Уклонение псевдослучайное.", "Для предметов, основанных на Sange:"), emptyList()))
    }

    // the wiki still counts 22 of health from a point of strength, the game gives 20
    @Test
    fun `health of the old formula is counted again`() {
        val bonuses = listOf("+40 Strength")
        assertEquals(
            listOf("Provides the following bonuses:", "800 health and 4 health regeneration"),
            freshInformation(listOf("Provides the following bonuses:", "880 health and 4 health regeneration"), bonuses),
        )
        assertEquals(
            listOf("Даёт следующие бонусы:", "800 здоровья"),
            freshInformation(listOf("Даёт следующие бонусы:", "880 здоровья"), listOf("+40 к силе")),
        )
    }

    @Test
    fun `health of neither formula is dropped`() {
        assertEquals(emptyList<String>(), freshInformation(listOf("Provides the following bonuses:", "500 health"), listOf("+40 Strength")))
    }
}
