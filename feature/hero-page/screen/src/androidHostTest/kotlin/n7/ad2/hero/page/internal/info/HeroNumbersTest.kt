package n7.ad2.hero.page.internal.info

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.hero.page.internal.cutTexts
import n7.ad2.hero.page.internal.info.components.HeroNumbersCard
import n7.ad2.hero.page.internal.text
import n7.ad2.heroes.domain.model.AttackType
import n7.ad2.heroes.domain.model.HeroDescription
import n7.ad2.heroes.domain.model.HeroRole
import n7.ad2.heroes.domain.model.HeroStats
import n7.ad2.heroes.domain.model.Role
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The words around the numbers of a hero are read whole on every screen. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-w390dp-h763dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
internal class HeroNumbersTest {

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val hero = HeroDescription(
        name = "Invoker",
        attackType = AttackType.RANGED,
        short = "Провоцирует врагов, заставляя их атаковать его",
        roles = listOf(HeroRole(Role.INITIATOR, 3), HeroRole(Role.DURABLE, 3), HeroRole(Role.DISABLER, 2), HeroRole(Role.SUPPORT, 1), HeroRole(Role.CARRY, 1)),
        stats = HeroStats(health = 580.0, healthRegen = 2.15, mana = 339.0, manaRegen = 1.1, damageMin = 41.0, damageMax = 47.0, attackRate = 1.7, attackRange = 600.0, projectileSpeed = 900.0, moveSpeed = 280.0, visionDay = 1800.0, visionNight = 800.0),
    )

    private fun show(hero: HeroDescription = this.hero) = compose.setContent { AppTheme(isDarkTheme = true) { HeroNumbersCard(hero, level = 1, onLevelChange = {}) } }

    @Test
    fun `the short text of the hero takes the width of the phone`() {
        show()
        val text = compose.text(hero.short)
        assertTrue("${text.layout.lineCount} lines", text.layout.lineCount <= 2)
        assertTrue("the levels go under it", compose.text("15").bounds.top >= text.bounds.bottom)
    }

    @Test
    @Config(qualifiers = "ru-w768dp-h1024dp-mdpi")
    fun `on a wide screen the levels stay beside the short text`() {
        show()
        assertTrue(compose.text("15").bounds.top < compose.text(hero.short).bounds.bottom)
        assertEquals("two columns", compose.text("Урон").bounds.top, compose.text("Броня").bounds.top, 1f)
    }

    @Test
    @Config(qualifiers = "ru-w360dp-h740dp-xhdpi")
    fun `the names of the stats are whole on a narrow phone`() {
        show()
        assertEquals(emptyList<String>(), compose.cutTexts())
        assertEquals("two columns", compose.text("Урон").bounds.bottom, compose.text("Броня").bounds.bottom, 1f)
    }

    @Test
    @Config(fontScale = 1.35f)
    fun `with a large font everything is whole`() {
        show()
        assertEquals(emptyList<String>(), compose.cutTexts())
    }

    private fun assertLateHeroIsWhole() {
        show(hero.copy(stats = hero.stats.copy(health = 2580.0, healthRegen = 12.15, mana = 1339.0, manaRegen = 11.15)))
        assertEquals(emptyList<String>(), compose.cutTexts())
        assertEquals("the roles have letters of one size", compose.text("Контроль").bounds.height, compose.text("Поддержка").bounds.height, 6f)
    }

    // "25" instead of 2580
    @Test
    @Config(qualifiers = "ru-w360dp-h1200dp-xhdpi", fontScale = 1.35f)
    fun `four digits of health are whole on a narrow phone with a large font`() = assertLateHeroIsWhole()

    @Test
    @Config(qualifiers = "ru-w360dp-h1200dp-xhdpi", fontScale = 2f)
    fun `with the largest font too`() = assertLateHeroIsWhole()

    // the font of the numbers has no such letter, it came out as "+2.15/C"
    @Test
    fun `the unit of the regeneration is written with the font of the texts`() {
        show()
        assertEquals("the middle of the bar", compose.text("580").bounds.center.y, compose.text("+2.15").bounds.center.y, 4f)
        assertEquals("the same line", compose.text("+2.15").run { bounds.top + layout.firstBaseline }, compose.text("/с").run { bounds.top + layout.firstBaseline }, 1f)
    }
}
