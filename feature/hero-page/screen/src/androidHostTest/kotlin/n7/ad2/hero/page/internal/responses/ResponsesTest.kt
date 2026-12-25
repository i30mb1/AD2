package n7.ad2.hero.page.internal.responses

import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import n7.ad2.hero.page.api.HeroResponse
import n7.ad2.hero.page.api.ResponseFiles
import n7.ad2.hero.page.api.ResponsesViewModel
import n7.ad2.hero.page.api.ResponsesViewModel.State
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

private const val RIVAL = "https://wiki/images/vo_juggernaut_jugg_rival_01.mp3/revision/latest?cb=1"

private const val LINES = """[
    {"category": "Rivals", "responses": [
        {"audio_url": "$RIVAL", "title": "It's not the size of the sword, Sven.", "icons": ["heroes/sven/minimap.webp"], "new": 1},
        {"audio_url": "https://wiki/vo_juggernaut_jugsc_arc_rival_01.mp3/revision/latest?cb=2", "title": "It's not the size of the sword, Sven.", "icons": ["heroes/sven/minimap.webp"], "isArcane": true}
    ]},
    {"category": "Nobody spoke", "responses": []},
    {"category": "Killing a rival", "responses": [{"audio_url": "$RIVAL", "title": "It's not the size of the sword, Sven."}]}
]"""

@OptIn(ExperimentalCoroutinesApi::class)
class ResponsesTest {

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    /** Every saved line waits for [end]. */
    private class FilesFake(var end: CompletableDeferred<String?> = CompletableDeferred()) : ResponseFiles {
        val files = mutableListOf<String>()
        val asked = mutableListOf<String>()
        override fun saved(heroName: String): List<String> = files.toList()
        override suspend fun save(response: HeroResponse): String? {
            asked += response.fileName
            return end.await()?.also { files += it }
        }
    }

    private val files = FilesFake()

    private fun viewModel(vararg assets: Pair<String, String>, heroName: String = "Juggernaut", language: String = "en") =
        ResponsesViewModel(heroName, language, assets.toMap()::getValue, assets.toMap()::containsKey, files, Dispatchers.Unconfined).apply { load() }

    private fun juggernaut() = viewModel("heroes/juggernaut/en/responses.json" to LINES)

    private val ResponsesViewModel.groups get() = (state.value as State.Data).groups
    private val ResponsesViewModel.lines get() = groups.flatMap { it.items }

    // the wiki has no voice lines of Kez and Largo in English, of Largo in Russian either
    @Test
    fun `a hero without voice lines in a language has none instead of an error`() = assertEquals(emptyList<ResponseGroup>(), viewModel(heroName = "Kez").groups)

    @Test
    fun `a broken file is an error and not a crash`() = assertTrue(viewModel("heroes/kez/en/responses.json" to "{", heroName = "Kez").state.value is State.Error)

    @Test
    fun `the arcana voice of a line is marked, the hero the line is about shows its icon`() {
        val lines = juggernaut().groups.first().items

        assertEquals(listOf(false, true), lines.map { it.isArcane })
        lines.forEach { line -> assertEquals(listOf("heroes/sven/minimap.webp"), line.icons) }
    }

    @Test
    fun `a category without lines is not shown`() = assertEquals(listOf("Rivals", "Killing a rival"), juggernaut().groups.map { it.title })

    @Test
    fun `a saved line is played from its file in every category that has it`() {
        files.files += "/Ringtones/Juggernaut/vo_juggernaut_jugg_rival_01.mp3"

        val lines = juggernaut().lines

        assertEquals(listOf(true, false, true), lines.map { it.isSaved })
        assertEquals("/Ringtones/Juggernaut/vo_juggernaut_jugg_rival_01.mp3", lines.last().address)
        assertEquals("https://wiki/vo_juggernaut_jugsc_arc_rival_01.mp3/revision/latest?cb=2", lines[1].address)
    }

    @Test
    fun `the lines can be heard in the other language`() {
        val viewModel = viewModel("heroes/bounty_hunter/ru/responses.json" to "[]", "heroes/bounty_hunter/en/responses.json" to LINES, heroName = "Bounty Hunter", language = "ru")
        assertEquals(0, viewModel.lines.size)

        viewModel.load("en")

        assertEquals("en", viewModel.language.value)
        assertEquals(3, viewModel.lines.size)

        viewModel.load()

        assertEquals("the tab is opened again", "en", viewModel.language.value)
    }

    @Test
    fun `a line is loaded once and is saved after it`() {
        val viewModel = juggernaut()
        val heard = mutableListOf<String>()

        viewModel.save(viewModel.lines.first(), heard::add)
        viewModel.save(viewModel.lines.first(), heard::add)

        assertEquals(listOf("vo_juggernaut_jugg_rival_01.mp3"), files.asked)
        assertEquals(setOf("vo_juggernaut_jugg_rival_01.mp3"), viewModel.saving.value)
        assertEquals(emptyList<String>(), heard)

        files.end.complete("/saved/vo_juggernaut_jugg_rival_01.mp3")

        assertEquals(emptySet<String>(), viewModel.saving.value)
        assertTrue(viewModel.lines.first().isSaved)
        assertEquals(listOf("/saved/vo_juggernaut_jugg_rival_01.mp3"), heard)

        viewModel.save(viewModel.lines.first(), heard::add)

        assertEquals("a saved one is not loaded again", 1, files.asked.size)
        assertEquals(2, heard.size)
    }

    @Test
    fun `without the internet the line is told about and can be asked for again`() = runTest {
        val viewModel = juggernaut()
        viewModel.save(viewModel.lines.first())

        files.end.completeExceptionally(IOException("no internet"))

        assertEquals("no internet", viewModel.errors.first().message)
        assertEquals(emptySet<String>(), viewModel.saving.value)
        assertEquals(false, viewModel.lines.first().isSaved)
    }

    @Test
    fun `a download the player has stopped is not an error`() {
        val viewModel = juggernaut()
        val heard = mutableListOf<String>()
        viewModel.save(viewModel.lines.first(), heard::add)

        files.end.complete(null)

        assertEquals(emptySet<String>(), viewModel.saving.value)
        assertEquals(emptyList<String>(), heard)
    }
}
