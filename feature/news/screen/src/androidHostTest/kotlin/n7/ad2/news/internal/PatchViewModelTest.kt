package n7.ad2.news.internal

import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import n7.ad2.items.domain.model.Patch
import n7.ad2.items.domain.model.PatchEntry
import n7.ad2.items.domain.model.PatchNote
import n7.ad2.items.domain.model.PatchPart
import n7.ad2.items.domain.model.PatchSection
import n7.ad2.items.domain.model.PatchSectionKind
import n7.ad2.items.domain.model.PatchTarget
import n7.ad2.items.domain.model.PatchVersion
import n7.ad2.items.domain.usecase.GetLatestPatchUseCase
import n7.ad2.items.domain.usecase.GetPatchUseCase
import n7.ad2.items.domain.usecase.GetPatchesUseCase
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
internal class PatchViewModelTest {

    private var versions: Flow<List<PatchVersion>> = flowOf(listOf(PatchVersion("7.42a", 2), PatchVersion("7.42", 1)))
    private var answer: (version: String) -> Flow<Patch> = { flowOf(patch.copy(version = it)) }

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(target: PatchTarget? = null) = PatchViewModel(
        version = "7.42a",
        target = target,
        getPatches = object : GetPatchesUseCase { override fun invoke() = versions },
        getPatch = object : GetPatchUseCase { override fun invoke(version: String) = answer(version) },
    )

    private val PatchViewModel.now get() = state.value
    private fun PatchViewModel.titles() = now.rows.filterIsInstance<PatchRow.Entry>().map { it.entry.title }

    @Test
    fun `the patch is cut into lines in the order it is read`() {
        val rows = viewModel().now.rows.map { row ->
            when (row) {
                is PatchRow.Section -> "${row.kind} ${row.count}"
                is PatchRow.Entry -> row.entry.title
                is PatchRow.Part -> row.part.title ?: "talents"
                is PatchRow.Note -> "- ${row.note.text}"
            }
        }
        assertEquals(
            listOf(
                "HEROES 2", "Abaddon", "- Armor decreased by 1",
                "Axe", "- Strength increased", "Berserker's Call", "- Radius decreased", "- With the talent too", "talents", "- Level 10 talent is gone",
                "ITEMS 2", "Upgrades", "Nemesis Curse", "- Costs 900 gold", "Eye of Skadi", "- All attributes decreased",
                "GENERAL null", "Global mechanics", "- Gold", "- Less gold",
            ),
            rows,
        )
    }

    @Test
    fun `changes without a title over them have no empty line there`() {
        val entry = PatchEntry("", isHeading = true, parts = listOf(PatchPart(listOf(PatchNote("The map is larger")))))
        answer = { flowOf(patch.copy(sections = listOf(PatchSection(PatchSectionKind.GENERAL, listOf(entry))))) }
        assertEquals(listOf("7.42a/GENERAL", "7.42a/GENERAL/0/0/0"), viewModel().now.rows.map { it.key })
    }

    /** A list with two equal keys falls. */
    @Test
    fun `every line has a key of its own`() {
        val keys = viewModel().now.rows.map { it.key }
        assertTrue(keys.isNotEmpty())
        assertEquals(keys.size, keys.toSet().size)
    }

    @Test
    fun `a section leaves only its lines and the others stay to be picked`() {
        val viewModel = viewModel()
        viewModel.setSection(PatchSectionKind.ITEMS)
        assertEquals(listOf("Upgrades", "Nemesis Curse", "Eye of Skadi"), viewModel.titles())
        assertEquals(listOf(PatchSectionKind.HEROES to 2, PatchSectionKind.ITEMS to 2, PatchSectionKind.GENERAL to null), viewModel.now.sections.map { it.kind to it.count })
        viewModel.setSection(null)
        assertEquals(6, viewModel.titles().size)
    }

    @Test
    fun `the page opens at the hero it was asked for`() {
        assertEquals(3, viewModel(PatchTarget.Hero("Axe")).now.start)
        assertNull(viewModel().now.start)
        assertNull(viewModel(PatchTarget.Hero("Zeus")).now.start)
    }

    @Test
    fun `another patch begins from the top with all its sections`() {
        val viewModel = viewModel(PatchTarget.Hero("Axe"))
        viewModel.setSection(PatchSectionKind.ITEMS)
        viewModel.open("7.42")
        assertEquals("7.42", viewModel.now.version)
        assertNull(viewModel.now.section)
        assertNull(viewModel.now.start)
        assertEquals(6, viewModel.titles().size)
        assertEquals(listOf("7.42a", "7.42"), viewModel.now.versions)
    }

    @Test
    fun `the patch that is late does not cover the one picked after it`() {
        val late = CompletableDeferred<Patch>()
        answer = { version -> if (version == "7.42a") flow { emit(late.await()) } else flowOf(patch.copy(version = version)) }
        val viewModel = viewModel()
        assertTrue(viewModel.now.isLoading)
        viewModel.open("7.42")
        late.complete(patch.copy(sections = emptyList()))
        assertEquals(6, viewModel.titles().size)
        assertFalse(viewModel.now.isLoading)
    }

    @Test
    fun `corrected words come into the picked section`() {
        val corrected = CompletableDeferred<Patch>()
        answer = {
            flow {
                emit(patch)
                emit(corrected.await())
            }
        }
        val viewModel = viewModel()
        viewModel.setSection(PatchSectionKind.HEROES)
        corrected.complete(patch.copy(sections = patch.sections.map { section -> section.copy(entries = section.entries.take(1)) }))
        assertEquals(listOf("Abaddon"), viewModel.titles())
    }

    @Test
    fun `without the internet the page tells about it and asks again for everything`() {
        versions = flow { throw IOException("no internet") }
        answer = { flow { throw IOException("no internet") } }
        val viewModel = viewModel()
        assertTrue(viewModel.now.isError)
        assertFalse(viewModel.now.isLoading)

        versions = flowOf(listOf(PatchVersion("7.42a", 2)))
        answer = { flowOf(patch) }
        viewModel.retry()
        assertFalse(viewModel.now.isError)
        assertEquals(6, viewModel.titles().size)
        assertEquals(listOf("7.42a"), viewModel.now.versions)
    }

    // ---- the card over the news

    private fun card(vararg patches: Patch): PatchCard? {
        val viewModel = LatestPatchViewModel(object : GetLatestPatchUseCase { override fun invoke() = flowOf(*patches) })
        viewModel.refresh()
        return viewModel.card.value
    }

    @Test
    fun `the card counts what was touched, a heading is not an item`() = assertEquals(PatchCard("7.42a", formatShortNewsDate(patch.date), heroes = 2, items = 2), card(patch))

    @Test
    fun `there is no card until a patch is known`() = assertNull(card())
}
