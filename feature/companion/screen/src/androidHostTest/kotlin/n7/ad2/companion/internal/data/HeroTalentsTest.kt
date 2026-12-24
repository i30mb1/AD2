package n7.ad2.companion.internal.data

import com.google.common.truth.Truth.assertThat
import java.io.File
import n7.ad2.companion.engine.Skill
import org.junit.Test

class HeroTalentsTest {

    private val heroes = File("../../../core/database/src/main/assets/heroes")

    private fun talents(hero: String, language: String) = HeroTalents.parse(heroes.resolve("$hero/$language/description.json").readText())

    @Test
    fun `a talent by its level and side in the language of the phone`() {
        assertThat(talents("hoodwink", "en").text(Skill.Talent(10, Skill.Side.LEFT))).isEqualTo("+200 Health")
        assertThat(talents("hoodwink", "ru").text(Skill.Talent(15, Skill.Side.RIGHT))).isEqualTo("+1 к числу зарядов Scurry")
        assertThat(talents("hoodwink", "en").text(Skill.Talent(20, null))).isNull()
    }

    @Test
    fun `every hero has all of them`() {
        val files = heroes.listFiles().orEmpty().filter(File::isDirectory)
        val sides = listOf(10, 15, 20, 25).flatMap { level -> Skill.Side.entries.map { Skill.Talent(level, it) } }
        val poor = files.filter { hero -> listOf("en", "ru").any { language -> sides.any { talents(hero.name, language).text(it).isNullOrBlank() } } }
        assertThat(poor.map(File::getName)).isEmpty()
    }
}
