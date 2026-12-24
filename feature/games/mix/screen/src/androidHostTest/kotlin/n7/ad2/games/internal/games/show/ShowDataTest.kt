package n7.ad2.games.internal.games.show

import com.google.common.truth.Truth
import java.util.Locale
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import n7.ad2.games.internal.data.Assets
import n7.ad2.heroes.domain.model.Hero
import n7.ad2.heroes.domain.model.HeroDescription
import n7.ad2.heroes.domain.usecase.GetHeroDescriptionUseCase
import n7.ad2.heroes.domain.usecase.GetHeroesUseCase
import org.junit.After
import org.junit.Assert.assertThrows
import org.junit.Test

/** The files of the database the show reads its questions from */
internal class ShowDataTest {

    private val locale = Locale.getDefault()

    @After
    fun tearDown() = Locale.setDefault(locale)

    private class Files(private vararg val files: Pair<String, String>) : Assets {
        override fun read(path: String): String? = files.toMap()[path]
        override fun list(folder: String): List<String> = files.map { it.first }.filter { it.startsWith("$folder/") }.map { it.removePrefix("$folder/").substringBefore('/') }.distinct()
    }

    @Test
    fun `an item has its price written as a number or as a text and may have no parts`() {
        val blink = recipeItem("blink", """{"name":"Blink Dagger","cost":"2250","lore":"","consistFrom":null}""")
        val phase = recipeItem("phase_boots", """{"name":"Phase Boots","cost":1500,"consistFrom":["boots","chainmail"]}""")
        val nameless = recipeItem("tango", "{}")

        Truth.assertThat(blink).isEqualTo(RecipeItem("blink", "Blink Dagger", 2_250, emptyList()))
        Truth.assertThat(phase).isEqualTo(RecipeItem("phase_boots", "Phase Boots", 1_500, listOf("boots", "chainmail")))
        Truth.assertThat(nameless).isEqualTo(RecipeItem("tango", "tango", 0, emptyList()))
        Truth.assertThat(blink.imageUrl).isEqualTo("file:///android_asset/items/blink/full.webp")
    }

    @Test
    fun `an item without a Russian file has the English name, a broken file is left out`() {
        val files = Files(
            "items/tango/en/description.json" to """{"name":"Tango"}""",
            "items/tango/ru/description.json" to """{"name":"Танго"}""",
            "items/blink/en/description.json" to """{"name":"Blink Dagger"}""",
            "items/broken/en/description.json" to "{",
        )

        Truth.assertThat(ItemRecipes(files) { "ru" }.load().map { it.title }).containsExactly("Blink Dagger", "Танго").inOrder()
        Truth.assertThat(ItemRecipes(files) { "en" }.load().map { it.title }).containsExactly("Blink Dagger", "Tango").inOrder()
    }

    @Test
    fun `the voice question takes a line of the hero, a hero without lines gives the turn to the next attempt`() {
        val lines = """[{"category":"Attack","responses":[{"title":"Fresh meat!","audio_url":"https://a/meat.mp3","icons":[]}]}]"""
        val withVoice = questions(Files("heroes/lone_druid/en/responses.json" to lines), "Lone Druid")

        val question = runBlocking { withVoice.load(ShowKind.VOICE, Random(1)) } as ShowQuestion.Pick

        Truth.assertThat(question.voice).isEqualTo(VoiceLine("Fresh meat!", "https://a/meat.mp3"))
        Truth.assertThat(question.options.single { it.isRight }.label).isEqualTo("Lone Druid")
        assertThrows(IllegalArgumentException::class.java) { runBlocking { questions(Files(), "Lone Druid").load(ShowKind.VOICE, Random(1)) } }
    }

    @Test
    fun `the armor has a comma in Russian and a point in English`() {
        Locale.setDefault(Locale.forLanguageTag("ru"))
        Truth.assertThat(CompareStat.ARMOR.format(3.46)).isEqualTo("3,5")
        Locale.setDefault(Locale.US)
        Truth.assertThat(CompareStat.ARMOR.format(3.46)).isEqualTo("3.5")
    }

    private fun questions(files: Assets, hero: String): ShowQuestions {
        val heroes = object : GetHeroesUseCase {
            override fun invoke(): Flow<List<Hero>> = flowOf(listOf(Hero(hero, avatarUrl = "", viewedByUser = false, mainAttr = "")))
        }
        val descriptions = object : GetHeroDescriptionUseCase {
            override fun invoke(name: String): Flow<HeroDescription> = error("not needed")
        }
        return ShowQuestions(files, heroes, descriptions, ItemRecipes(files) { "en" }, Dispatchers.Unconfined)
    }
}
