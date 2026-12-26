package n7.ad2.hero.page.internal.info

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.core.ui.compose.view.NumberText
import n7.ad2.hero.page.internal.cutTexts
import n7.ad2.hero.page.internal.info.components.AbilityBar
import n7.ad2.hero.page.internal.info.components.AbilityPanel
import n7.ad2.hero.page.internal.info.components.LabelLine
import n7.ad2.hero.page.internal.info.components.TalentsSection
import n7.ad2.hero.page.internal.info.domain.vo.VOAbilityGroup
import n7.ad2.hero.page.internal.info.domain.vo.VOAbilityTalent
import n7.ad2.hero.page.internal.info.domain.vo.VOAghanim
import n7.ad2.hero.page.internal.text
import n7.ad2.heroes.domain.model.Ability
import n7.ad2.heroes.domain.model.AbilityBehavior
import n7.ad2.heroes.domain.model.AbilityParam
import n7.ad2.heroes.domain.model.DamageType
import n7.ad2.heroes.domain.model.Dispellable
import n7.ad2.heroes.domain.model.TalentLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The captions of the abilities and the numbers of the open one are read whole on a phone. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-w390dp-h763dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
internal class AbilityWordsTest {

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun show(content: @Composable () -> Unit) = compose.setContent { AppTheme(isDarkTheme = true, content = content) }

    private fun showBar(main: Int, extra: Int) {
        fun abilities(name: String, count: Int) = List(count) { Ability("$name $it") }
        val groups = listOf(
            VOAbilityGroup(VOAbilityGroup.Group.INNATE, abilities("innate", 1)),
            VOAbilityGroup(VOAbilityGroup.Group.MAIN, abilities("main", main)),
            VOAbilityGroup(VOAbilityGroup.Group.EXTRA, abilities("extra", extra)),
        )
        show { AbilityBar(groups, hotkeys = mapOf("main 0" to "Q"), VOAghanim(emptyList(), emptyList()), selected = "main 0", onSelect = {}) }
    }

    private fun showPanel(ability: Ability, talents: List<VOAbilityTalent> = emptyList()) = show { AbilityPanel(ability, talents, changes = emptyList()) }

    @Test
    fun `the captions of the bar are whole and stand under their icons`() {
        showBar(main = 5, extra = 1)
        assertEquals(emptyList<String>(), compose.cutTexts())
        val innate = compose.onAllNodes(isSelectable()).fetchSemanticsNodes().first().boundsInRoot
        assertEquals(innate.center.x, compose.text("ВРОЖД.").bounds.center.x, 1f)
    }

    @Test
    @Config(fontScale = 1.35f)
    fun `with a large font they are whole too`() {
        showBar(main = 5, extra = 1)
        assertEquals(emptyList<String>(), compose.cutTexts())
    }

    @Test
    @Config(qualifiers = "ru-w360dp-h763dp-mdpi", fontScale = 2f)
    fun `with the largest font of a narrow phone too`() {
        showBar(main = 3, extra = 10)
        assertEquals(emptyList<String>(), compose.cutTexts())
    }

    @Test
    @Config(qualifiers = "ru-w360dp-h1200dp-mdpi", fontScale = 2f)
    fun `the largest font hides no number of an ability`() {
        showPanel(Ability("Quas", params = listOf(AbilityParam("ВОССТ. ЗДОРОВЬЯ ЗА СФЕРУ", "1/2/3/4/5/6/7/8/9", talent = "2"))))
        assertEquals(emptyList<String>(), compose.cutTexts())
    }

    @Test
    @Config(fontScale = 2f)
    fun `the levels of the tree of talents stay in their rings`() {
        show { TalentsSection(listOf(TalentLevel(25, "+150 к урону", "+70 к радиусу"))) }
        val digits = compose.text("25")
        assertFalse(digits.isCut)
        assertTrue("${digits.bounds}", digits.bounds.width <= 26)
    }

    @Test
    fun `too many abilities take two even rows`() {
        showBar(main = 3, extra = 10)
        val tabs = compose.onAllNodes(isSelectable())
        tabs.assertCountEquals(15)
        val rows = tabs.fetchSemanticsNodes().map { it.boundsInRoot }.groupBy { it.top }.toSortedMap().values.toList()
        assertEquals(listOf(8, 7), rows.map { it.size })
        assertTrue("an empty strip under the second row", rows[1].first().height < 45f)
    }

    @Test
    @Config(fontScale = 1.35f)
    fun `all the costs of an ability are seen with a large font`() {
        showPanel(Ability("Berserker's Call", cooldown = "18/16/14/12", mana = "90/100/110/120"))
        assertEquals(emptyList<String>(), compose.cutTexts())
    }

    @Test
    @Config(fontScale = 1.5f)
    fun `a long row of numbers goes under its name instead of breaking it`() {
        showPanel(Ability("Quas", params = listOf(AbilityParam("ВОССТ. ЗДОРОВЬЯ ЗА СФЕРУ", "1/2/3/4/5/6/7/8/9", talent = "2"), AbilityParam("ДЛИТЕЛЬНОСТЬ СУЩЕСТВОВАНИЯ ПРИЗВАННЫХ ДУХОВ", "20"))))
        assertEquals(emptyList<String>(), compose.cutTexts())
        val name = compose.text("Восст. здоровья за сферу").bounds
        assertTrue(compose.text("1 / 2 / 3 / 4 / 5 / 6 / 7 / 8 / 9").bounds.top >= name.bottom)
        assertTrue("a short one stays beside a long name", compose.text("20").bounds.top < compose.text("Длительность существования призванных духов").bounds.bottom)
    }

    @Test
    fun `a short name and its number stand in the middle of their line`() {
        show { LabelLine("Радиус", AppTheme.style.body, Modifier.height(40.dp)) { NumberText("315", fontSize = 18.sp) } }
        assertEquals(20f, compose.text("Радиус").bounds.center.y, 1f)
        assertEquals(20f, compose.text("315").bounds.center.y, 1f)
    }

    @Test
    fun `the lines of small texts stand close to each other`() {
        showPanel(Ability("Illuminate", behavior = listOf(AbilityBehavior.POINT_TARGET, AbilityBehavior.CHANNELLED, AbilityBehavior.AUTOCAST), damageType = DamageType.MAGICAL, dispellable = Dispellable.NO))
        val type = compose.text("На точку · Поддерживаемая · Автоприменение · магический урон").layout
        assertEquals(2, type.lineCount)
        assertTrue("${type.size.height}", type.size.height <= 36)
        assertTrue(compose.text("Развеивается: Нет").layout.size.height <= 18)
    }

    @Test
    @Config(fontScale = 1.35f)
    fun `the level of a talent does not touch its ring`() {
        showPanel(Ability("Illuminate"), talents = listOf(VOAbilityTalent(25, "+70 к радиусу")))
        val ring = compose.text("+70 к радиусу").bounds.left - RING_START - 8
        val digits = compose.text("25").bounds
        assertTrue("$digits in a ring of $ring", ring - digits.width >= 8)
    }
}

/** The edges of the card before the ring. */
private const val RING_START = 12 + 14
