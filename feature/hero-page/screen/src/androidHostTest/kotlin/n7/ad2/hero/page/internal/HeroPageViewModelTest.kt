package n7.ad2.hero.page.internal

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import n7.ad2.hero.page.api.HeroPageViewModel
import n7.ad2.hero.page.internal.guides.GuideState
import n7.ad2.hero.page.internal.info.InfoState
import n7.ad2.heroes.domain.model.Guide
import n7.ad2.heroes.domain.model.HeroDescription
import n7.ad2.heroes.domain.model.Matchup
import n7.ad2.heroes.domain.model.Matchups
import n7.ad2.heroes.domain.model.PatchChange
import n7.ad2.heroes.domain.usecase.GetGuideForHeroUseCase
import n7.ad2.heroes.domain.usecase.GetHeroDescriptionUseCase
import n7.ad2.heroes.domain.usecase.GetMatchupsUseCase
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/** The texts come with the app, the guide comes from the internet: the page never waits for it. */
@OptIn(ExperimentalCoroutinesApi::class)
class HeroPageViewModelTest {

    private val enemy = Matchup("Lina", "", 3.0, 53.0)
    private var matchupsAsked = 0

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun guide(winrate: String) = Guide("Axe", winrate, "10", 0, 0, 0, emptyList(), emptyList(), emptyList(), emptyList(), emptyList())

    private fun viewModel(
        guides: Flow<List<Guide>>,
        description: Flow<HeroDescription> = flowOf(HeroDescription(name = "Axe")),
        matchups: Matchups? = Matchups("2026-12-24", 50.0, listOf(enemy), emptyList()),
        changedIn: Flow<String> = emptyFlow(),
    ) = HeroPageViewModel(
        heroName = "Axe",
        getDescription = object : GetHeroDescriptionUseCase { override fun invoke(name: String) = description },
        getGuide = object : GetGuideForHeroUseCase { override fun invoke(name: String) = guides },
        getMatchups = object : GetMatchupsUseCase {
            override suspend fun invoke(heroName: String): Matchups? {
                matchupsAsked++
                return matchups
            }
        },
        changedIn = changedIn,
        io = Dispatchers.Unconfined,
    )

    private val HeroPageViewModel.data get() = info.value as InfoState.Data

    @Test
    fun `the description is on the screen while the guide is on its way`() {
        val internet = CompletableDeferred<List<Guide>>()
        val viewModel = viewModel(flow { emit(internet.await()) })

        assertEquals("Axe", viewModel.data.info.description.name)
        assertNull(viewModel.data.guide)
        assertEquals(GuideState.Loading, viewModel.guide.value)

        internet.complete(listOf(guide("51")))

        assertNotNull(viewModel.data.guide)
        assertEquals(viewModel.data.guide, (viewModel.guide.value as GuideState.Data).guide)
    }

    @Test
    fun `a hero nobody wrote a guide for has an empty tab and a whole page`() {
        val viewModel = viewModel(flowOf(emptyList()))

        assertEquals(GuideState.Empty, viewModel.guide.value)
        assertNull(viewModel.data.guide)
    }

    @Test
    fun `without the internet only the guide is broken`() {
        val error = IllegalStateException("no internet")
        val viewModel = viewModel(flow { throw error })

        assertEquals(error.message, (viewModel.guide.value as GuideState.Error).error.message)
        assertEquals("Axe", viewModel.data.info.description.name)
    }

    @Test
    fun `the enemies are read once for both tabs`() {
        val viewModel = viewModel(flowOf(listOf(guide("51"))))

        assertEquals(1, matchupsAsked)
        assertNotNull(viewModel.data.matchups)
        assertEquals(viewModel.data.matchups, (viewModel.guide.value as GuideState.Data).matchups)
    }

    @Test
    fun `a hero newer than the numbers has no enemies`() = assertNull(viewModel(flowOf(emptyList()), matchups = null).data.matchups)

    private val heroOf742 = flowOf(HeroDescription(name = "Axe", changes = listOf(PatchChange("7.42", 0, emptyList(), emptyList(), emptyList()))))

    @Test
    fun `a patch newer than the page is told about, whenever it comes`() {
        val internet = CompletableDeferred<String>()
        val viewModel = viewModel(flowOf(emptyList()), heroOf742, changedIn = flow { emit(internet.await()) })
        assertNull(viewModel.data.newerPatch)

        internet.complete("7.43")

        assertEquals("7.43", viewModel.data.newerPatch)
    }

    /** Its changes are already in the list of the page. */
    @Test
    fun `a patch the page knows is not told about`() = assertNull(viewModel(flowOf(emptyList()), heroOf742, changedIn = flowOf("7.42")).data.newerPatch)

    @Test
    fun `a patch that did not come breaks nothing`() {
        val viewModel = viewModel(flowOf(emptyList()), changedIn = flow { throw IllegalStateException("no internet") })
        assertEquals("Axe", viewModel.data.info.description.name)
        assertNull(viewModel.data.newerPatch)
    }

    @Test
    fun `a description that is not there is an error`() {
        val error = IllegalStateException("no file")

        assertEquals(error.message, (viewModel(flowOf(emptyList()), description = flow { throw error }).info.value as InfoState.Error).error.message)
    }
}
