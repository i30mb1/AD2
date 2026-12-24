package n7.ad2.companion.engine

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class GoalChooserTest {

    private val chooser = GoalChooser(FakeCatalog)
    private val legion = FakeCatalog.all("phase_boots", "blink", "blade_mail", "black_king_bar", "heavens_halberd", "assault", "desolator")
    private var now = 0L

    private fun see(vararg owned: String, candidates: List<Item> = legion, after: Int = 1, isStarted: Boolean = true, isAtRest: Boolean = false, hasScepter: Boolean = false, hasShard: Boolean = false, undone: Set<String> = emptySet()): Plate.Question? {
        now += after * 1000L
        return chooser.update(GoalChooser.Facts(FakeCatalog.hero(LEGION), candidates.filter { it.valve !in owned }, bag(*owned), isStarted, isAtRest, hasScepter, hasShard, undone), now)
    }

    private val goal get() = chooser.goal?.valve

    @Test
    fun `the first of the recommended is the goal, the next one when it is bought`() {
        see()
        assertThat(goal).isEqualTo("phase_boots")
        see("phase_boots")
        assertThat(goal).isEqualTo("blink")
    }

    @Test
    fun `a goal stays when something earlier in the list becomes possible`() {
        see(candidates = FakeCatalog.all("ultimate_scepter"))
        see(candidates = FakeCatalog.all("aghanims_shard", "ultimate_scepter"))

        assertThat(goal).isEqualTo("ultimate_scepter")
    }

    @Test
    fun `another item is bought instead of the goal - the advice begins anew`() {
        see(candidates = FakeCatalog.all("blade_mail", "assault"))
        see("heavens_halberd", candidates = FakeCatalog.all("assault", "blade_mail"))
        assertThat(goal).isEqualTo("assault")
    }

    @Test
    fun `another item is bought, but the goal is begun`() {
        see("broadsword", candidates = FakeCatalog.all("blade_mail", "assault"))
        see("broadsword", "heavens_halberd", candidates = FakeCatalog.all("assault", "blade_mail"))
        assertThat(goal).isEqualTo("blade_mail")
    }

    @Test
    fun `a cheap thing of the lane does not begin a goal`() {
        see("circlet", candidates = FakeCatalog.all("assault", "phase_boots", "blade_mail"))
        assertThat(goal).isEqualTo("assault")
        see("circlet", "boots", candidates = FakeCatalog.all("assault", "phase_boots", "blade_mail"))
        assertThat(goal).isEqualTo("phase_boots")
        see("circlet", "phase_boots", candidates = FakeCatalog.all("blade_mail", "assault"))
        assertThat(goal).isEqualTo("blade_mail")
    }

    @Test
    fun `a part of a usual item says nothing about a rare one`() {
        val usual = listOf("phase_boots", "blink", "blade_mail", "assault", "lotus", "travel_boots", "desolator", "swift_blink", "buckler", "bracer", "aghanims_shard", "black_king_bar")
        val candidates = (usual + "heavens_halberd").map(FakeCatalog::get)
        see("ogre_axe", candidates = candidates)
        assertThat(see("ogre_axe", candidates = candidates, after = 10, isAtRest = true)).isNull()
        assertThat(goal).isEqualTo("black_king_bar")

        // and this one is for the rare item only
        see("helm_of_iron_will", candidates = candidates)
        see("helm_of_iron_will", candidates = candidates, after = 10)
        assertThat(goal).isEqualTo("heavens_halberd")
    }

    @Test
    fun `nothing recommended - no goal`() {
        assertThat(see(candidates = emptyList())).isNull()
        assertThat(goal).isNull()
    }

    @Test
    fun `before the horn it asks what to build`() {
        assertThat(see(isStarted = false)).isEqualTo(Plate.Question(legion.take(3), null))
        assertThat(see(isStarted = true)).isNull()
        assertThat(goal).isEqualTo("phase_boots")
    }

    @Test
    fun `an answer before the horn is the goal`() {
        see(isStarted = false)
        chooser.pick(FakeCatalog.get("blink"))

        assertThat(see(isStarted = false)).isNull()
        assertThat(goal).isEqualTo("blink")
    }

    @Test
    fun `a picked shard is done when the hero has eaten it`() {
        see()
        chooser.pick(FakeCatalog.get("aghanims_shard"))
        see()
        assertThat(goal).isEqualTo("aghanims_shard")
        see(hasShard = true)
        assertThat(goal).isEqualTo("phase_boots")
    }

    @Test
    fun `a picked blessing is done when the scepter is eaten`() {
        see("ultimate_scepter", hasScepter = true)
        chooser.pick(FakeCatalog.get("ultimate_scepter_2"))
        see("ultimate_scepter", hasScepter = true)
        assertThat(goal).isEqualTo("ultimate_scepter_2")
        see(hasScepter = true)
        assertThat(goal).isEqualTo("phase_boots")
    }

    @Test
    fun `a pick from before the app was closed goes on, and is done if it was bought meanwhile`() {
        chooser.restore(FakeCatalog.get("assault"), had = 0)
        see("phase_boots")
        assertThat(goal).isEqualTo("assault")
        see("phase_boots", "assault")
        assertThat(goal).isEqualTo("blink")
    }

    @Test
    fun `one option is not a question`() {
        assertThat(see(candidates = legion.take(1), isStarted = false)).isNull()
        assertThat(goal).isEqualTo("phase_boots")
    }

    @Test
    fun `a recipe turns the goal at once, and the old goal comes back after it`() {
        see()
        see("recipe_assault")
        assertThat(goal).isEqualTo("assault")
        see("assault")
        assertThat(goal).isEqualTo("phase_boots")
    }

    @Test
    fun `two recipes - the last one is the goal, then the one before it`() {
        see("recipe_assault")
        see("recipe_assault", "recipe_desolator")
        assertThat(goal).isEqualTo("desolator")
        see("recipe_assault", "desolator")
        assertThat(goal).isEqualTo("assault")
    }

    @Test
    fun `the same recipe makes the next level of the boots`() {
        see("boots", "recipe_travel_boots")
        assertThat(goal).isEqualTo("travel_boots")
        see("travel_boots")
        see("travel_boots", "recipe_travel_boots")
        assertThat(goal).isEqualTo("travel_boots_2")
        see("travel_boots_2")
        assertThat(goal).isEqualTo("phase_boots")
    }

    @Test
    fun `a sold recipe is not a goal`() {
        see("recipe_assault")
        see()
        assertThat(goal).isEqualTo("phase_boots")
    }

    @Test
    fun `a recipe of a small item changes nothing`() {
        see("recipe_bracer")
        assertThat(goal).isEqualTo("phase_boots")
    }

    @Test
    fun `a part of one recommended item turns the goal after 10 seconds`() {
        see("platemail")
        see("platemail", after = 9)
        assertThat(goal).isEqualTo("phase_boots")
        see("platemail", after = 1)
        assertThat(goal).isEqualTo("assault")
    }

    @Test
    fun `a cheap part, a part of the goal and a part of nothing change nothing`() {
        val candidates = FakeCatalog.all("black_king_bar", "assault", "ultimate_scepter")
        see("circlet", "ogre_axe", "helm_of_iron_will", candidates = candidates)
        assertThat(see("circlet", "ogre_axe", "helm_of_iron_will", candidates = candidates, after = 20, isAtRest = true)).isNull()
        assertThat(goal).isEqualTo("black_king_bar")
    }

    @Test
    fun `bought boots are built at once when the goal is not begun`() {
        val candidates = FakeCatalog.all("black_king_bar", "phase_boots", "travel_boots")
        see(candidates = candidates)
        see("boots", candidates = candidates)
        assertThat(goal).isEqualTo("phase_boots")

        see(candidates = candidates)
        assertThat(goal).isEqualTo("black_king_bar")
    }

    @Test
    fun `boots wait for a goal that is begun or picked by hand`() {
        val candidates = FakeCatalog.all("black_king_bar", "phase_boots")
        see("ogre_axe", candidates = candidates)
        see("ogre_axe", "boots", candidates = candidates)
        assertThat(goal).isEqualTo("black_king_bar")
    }

    @Test
    fun `boots do not move a pick by hand`() {
        val candidates = FakeCatalog.all("black_king_bar", "phase_boots")
        see(candidates = candidates)
        chooser.pick(FakeCatalog.get("black_king_bar"))
        see("boots", candidates = candidates)
        assertThat(goal).isEqualTo("black_king_bar")
    }

    @Test
    fun `a bought recommended item is not a part`() {
        val hero = FakeCatalog.hero(LEGION)!!.copy(builds = Builds(listOf(listOf("blink", "phase_boots", "swift_blink"))))
        val facts = GoalChooser.Facts(hero, FakeCatalog.all("phase_boots", "swift_blink"), bag("blink"), isStarted = true, isAtRest = false, hasScepter = false, hasShard = false, undone = emptySet())
        chooser.update(facts, 0)
        chooser.update(facts, 20_000)

        assertThat(goal).isEqualTo("phase_boots")
    }

    @Test
    fun `the goal does not jump between two begun items`() {
        val candidates = FakeCatalog.all("black_king_bar", "assault", "blade_mail")
        see("ogre_axe", candidates = candidates)
        see("ogre_axe", "platemail", candidates = candidates, after = 20)
        see("ogre_axe", "platemail", candidates = candidates, after = 20)
        assertThat(goal).isEqualTo("assault")
        see("ogre_axe", "platemail", candidates = candidates, after = 20)
        assertThat(goal).isEqualTo("assault")
        see("ogre_axe", "assault", candidates = candidates)
        assertThat(goal).isEqualTo("black_king_bar")
    }

    @Test
    fun `an item begun before comes back when the other one is built`() {
        val candidates = FakeCatalog.all("phase_boots", "black_king_bar", "assault")
        see("ogre_axe", candidates = candidates)
        see("ogre_axe", candidates = candidates, after = 10)
        assertThat(goal).isEqualTo("black_king_bar")
        see("ogre_axe", "recipe_assault", "platemail", candidates = candidates)
        assertThat(goal).isEqualTo("assault")
        see("ogre_axe", "assault", candidates = candidates)
        assertThat(goal).isEqualTo("black_king_bar")
    }

    @Test
    fun `a sold part gives the goal back`() {
        see("platemail")
        see("platemail", after = 10)
        see()
        assertThat(goal).isEqualTo("phase_boots")
    }

    @Test
    fun `a part of two items is asked about only at rest`() {
        see("ogre_axe")
        assertThat(see("ogre_axe", after = 20)).isNull()
        val question = Plate.Question(FakeCatalog.all("black_king_bar", "heavens_halberd"), FakeCatalog.get("ogre_axe"))
        assertThat(see("ogre_axe", isAtRest = true)).isEqualTo(question)
        assertThat(see("ogre_axe", isAtRest = false)).isNull()
        assertThat(goal).isEqualTo("phase_boots")
    }

    @Test
    fun `no answer for 20 seconds - the first option, and never asked again`() {
        see("ogre_axe")
        see("ogre_axe", after = 10, isAtRest = true)
        assertThat(see("ogre_axe", after = 19, isAtRest = true)).isNotNull()
        assertThat(see("ogre_axe", after = 1, isAtRest = true)).isNull()
        assertThat(goal).isEqualTo("black_king_bar")

        see()
        see("ogre_axe")
        assertThat(see("ogre_axe", after = 20, isAtRest = true)).isNull()
        assertThat(goal).isEqualTo("phase_boots")
    }

    @Test
    fun `an answer closes the question`() {
        see("ogre_axe")
        see("ogre_axe", after = 10, isAtRest = true)
        chooser.pick(FakeCatalog.get("heavens_halberd"))

        assertThat(see("ogre_axe", after = 30, isAtRest = true)).isNull()
        assertThat(goal).isEqualTo("heavens_halberd")
    }

    @Test
    fun `at most three options`() {
        val candidates = FakeCatalog.all("phase_boots", "black_king_bar", "heavens_halberd", "ultimate_scepter", "odd_thing")
        see("ogre_axe", candidates = candidates)

        assertThat(see("ogre_axe", candidates = candidates, after = 10, isAtRest = true)?.options).isEqualTo(candidates.drop(1).take(3))
    }

    @Test
    fun `a pick by hand yields only to a recipe`() {
        see()
        chooser.pick(FakeCatalog.get("desolator"))
        see("platemail")
        see("platemail", after = 20, isAtRest = true)
        assertThat(goal).isEqualTo("desolator")
        see("platemail", "recipe_assault")
        assertThat(goal).isEqualTo("assault")
        see("assault")
        assertThat(goal).isEqualTo("desolator")
        see("assault", "desolator")
        assertThat(goal).isEqualTo("phase_boots")
    }

    @Test
    fun `a pick by hand after a recipe wins`() {
        see("recipe_assault")
        chooser.pick(FakeCatalog.get("desolator"))
        see("recipe_assault")

        assertThat(goal).isEqualTo("desolator")
    }

    @Test
    fun `the second one of an item can be picked by hand`() {
        see("desolator")
        chooser.pick(FakeCatalog.get("desolator"))
        see("desolator")
        assertThat(goal).isEqualTo("desolator")
        see("desolator", "desolator")
        assertThat(goal).isEqualTo("phase_boots")
    }

    @Test
    fun `another hero has another first goal`() {
        see(isStarted = false)
        val candidates = FakeCatalog.all("ultimate_scepter", "phase_boots")
        chooser.update(GoalChooser.Facts(FakeCatalog.hero(SNIPER), candidates, emptyMap(), isStarted = true, isAtRest = false, hasScepter = false, hasShard = false, undone = emptySet()), 5000)

        assertThat(goal).isEqualTo("ultimate_scepter")
    }

    @Test
    fun `two parts of one item turn the goal in the field`() {
        see("ogre_axe")
        see("ogre_axe", "mithril_hammer")
        assertThat(goal).isEqualTo("phase_boots")
        assertThat(see("ogre_axe", "mithril_hammer", after = 10)).isNull()
        assertThat(goal).isEqualTo("black_king_bar")
    }

    @Test
    fun `two hammers are not for one who needs a single hammer`() {
        see("mithril_hammer")
        see("mithril_hammer", "mithril_hammer")
        see("mithril_hammer", "mithril_hammer", after = 10)
        assertThat(goal).isEqualTo("desolator")
    }

    @Test
    fun `cheap parts count together`() {
        val candidates = FakeCatalog.all("travel_boots", "phase_boots", "blink")
        see("boots", candidates = candidates)
        assertThat(goal).isEqualTo("travel_boots")
        see("boots", "chainmail", "blades_of_attack", candidates = candidates)
        see("boots", "chainmail", "blades_of_attack", candidates = candidates, after = 10)
        assertThat(goal).isEqualTo("phase_boots")
    }

    @Test
    fun `things of the lane decide nothing`() {
        val candidates = FakeCatalog.all("phase_boots", "assault", "lotus")
        see("platemail", "circlet", candidates = candidates)
        see("platemail", "circlet", candidates = candidates, after = 10)
        assertThat(goal).isEqualTo("phase_boots")
        assertThat(see("platemail", "circlet", candidates = candidates, isAtRest = true)?.options).isEqualTo(FakeCatalog.all("assault", "lotus"))
    }

    @Test
    fun `the parts of the goal hold it`() {
        val candidates = FakeCatalog.all("black_king_bar", "heavens_halberd")
        see("mithril_hammer", "ogre_axe", candidates = candidates)
        see("mithril_hammer", "ogre_axe", "helm_of_iron_will", candidates = candidates)
        see("mithril_hammer", "ogre_axe", "helm_of_iron_will", candidates = candidates, after = 10)
        assertThat(goal).isEqualTo("black_king_bar")
    }

    @Test
    fun `an item goes before the one that is built of it`() {
        val candidates = FakeCatalog.all("phase_boots", "ultimate_scepter_2", "ultimate_scepter")
        see("ogre_axe", candidates = candidates)
        see("ogre_axe", candidates = candidates, after = 10)
        assertThat(goal).isEqualTo("ultimate_scepter")
    }

    @Test
    fun `an undone purchase returns the goal`() {
        val candidates = FakeCatalog.all("blink", "blade_mail", "phase_boots")
        see(candidates = candidates)
        see("blink", candidates = candidates)
        assertThat(goal).isEqualTo("blade_mail")
        see(candidates = FakeCatalog.all("blade_mail", "blink", "phase_boots"), undone = setOf("blink"))
        assertThat(goal).isEqualTo("blink")

        chooser.pick(FakeCatalog.get("phase_boots"))
        see("phase_boots", candidates = candidates)
        assertThat(goal).isEqualTo("blink")
        see(candidates = candidates, undone = setOf("phase_boots"))
        assertThat(goal).isEqualTo("phase_boots")
        assertThat(chooser.byHand).isNotNull()
    }

    @Test
    fun `a thing bought by mistake does not become the goal`() {
        val candidates = FakeCatalog.all("blink", "blade_mail", "aghanims_shard")
        see(candidates = candidates)
        see("aghanims_shard", candidates = candidates)
        see(candidates = candidates, undone = setOf("aghanims_shard"))
        assertThat(goal).isEqualTo("blink")
    }
}
