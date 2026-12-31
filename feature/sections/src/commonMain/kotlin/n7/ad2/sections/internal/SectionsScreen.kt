package n7.ad2.sections.internal

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.drawer.menu.DrawerMenu
import n7.ad2.drawer.menu.MenuBackground
import n7.ad2.drawer.menu.PerformanceMapper
import n7.ad2.drawer.menu.menuCardWidth
import n7.ad2.drawer.menu.menuEdge
import n7.ad2.feature.heroes.ui.api.DraftPage
import n7.ad2.feature.heroes.ui.api.Heroes
import n7.ad2.feature.heroes.ui.api.draftViewModel
import n7.ad2.feature.heroes.ui.api.heroesViewModel
import n7.ad2.games.api.GameIds
import n7.ad2.games.api.Games
import n7.ad2.games.api.Guess
import n7.ad2.games.api.Invoker
import n7.ad2.games.api.Mid
import n7.ad2.games.api.Show
import n7.ad2.games.api.Xo
import n7.ad2.games.room.GameMode
import n7.ad2.hero.page.api.HeroPage
import n7.ad2.hero.page.api.HeroPageViewModel
import n7.ad2.hero.page.api.HeroResponses
import n7.ad2.hero.page.api.ResponsesViewModel
import n7.ad2.heroes.domain.usecase.UpdateStateViewedForHeroUseCase
import n7.ad2.itempage.api.ItemPage
import n7.ad2.itempage.api.itemInfoViewModel
import n7.ad2.items.api.Items
import n7.ad2.items.api.itemsViewModel
import n7.ad2.items.domain.model.PatchTarget
import n7.ad2.items.domain.usecase.UpdateItemViewedForItemUseCase
import n7.ad2.items.domain.usecase.changing
import n7.ad2.news.api.ArticlePage
import n7.ad2.news.api.NewsList
import n7.ad2.news.api.PatchPage
import n7.ad2.news.api.articleViewModel
import n7.ad2.news.api.latestPatchViewModel
import n7.ad2.news.api.patchViewModel
import n7.ad2.sections.api.DeviceUsage
import n7.ad2.sections.api.SectionsApp
import n7.ad2.streams.api.StreamPage
import n7.ad2.streams.api.StreamsList
import n7.ad2.tournaments.api.MatchPage
import n7.ad2.tournaments.api.MatchesPage
import n7.ad2.tournaments.api.matchViewModel
import n7.ad2.tournaments.api.tournamentsViewModel

/** With large letters the cards grow with them, but the screen beside them must be seen too. */
private const val WIDEST_CARD = 1.35f

/** @param match has its own arrow back */
@Composable
internal fun SectionsScreen(app: SectionsApp, match: @Composable (onBack: () -> Unit) -> Unit) = AppTheme(isDarkTheme = true) {
    val currentMatch by rememberUpdatedState(match)
    val saved = rememberSaveableStateHolder()
    // the numbers of the menu are read again when the app is looked at again
    LifecycleStartEffect(app) {
        app.cards.load()
        onStopOrDispose { }
    }
    PageStack(app.route.pages, onBack = app.route::back, modifier = Modifier.fillMaxSize().background(AppTheme.color.background)) { page ->
        Kept(app, page, saved) {
            Box(Modifier.fillMaxSize().background(AppTheme.color.background)) {
                when (page) {
                    Page.Menu -> MenuPage(app, saved)
                    // these two take the whole screen and keep their buttons away from the edges by themselves
                    Page.MyMatch -> currentMatch(app.route::back)
                    is Page.Stream -> Stream(app, page)
                    // the picture of their header or their list reaches the edges, the text beside the camera is their own care
                    is Page.Item, is Page.Article, is Page.Patch, is Page.Match, Page.Draft -> OpenedPage(app, page)
                    else -> BesideCutouts { OpenedPage(app, page) }
                }
            }
        }
    }
}

/** What was typed and scrolled waits under another page and in another section, until the page is closed. */
@Composable
private fun Kept(app: SectionsApp, place: Place, saved: SaveableStateHolder, content: @Composable () -> Unit) {
    DisposableEffect(place) { onDispose { app.stores.clearClosed(app.route).forEach { saved.removeState(it.toString()) } } }
    saved.SaveableStateProvider(place.toString()) {
        CompositionLocalProvider(LocalViewModelStoreOwner provides app.stores.of(place), content)
    }
}

@Composable
private fun MenuPage(app: SectionsApp, saved: SaveableStateHolder) {
    val camera = WindowInsets.safeDrawing.asPaddingValues().calculateStartPadding(LocalLayoutDirection.current)
    // the letters of the iPhone are wider than on Android: "My match" stands beside its mark
    val cardWidth = (menuCardWidth + 12.dp) * LocalDensity.current.fontScale.coerceIn(1f, WIDEST_CARD)
    SlidingMenu(app.menu, menuWidth = camera + menuEdge + cardWidth + menuEdge, menu = { Menu(app, cardWidth) }) {
        val section = app.route.section
        // the sections change at once, only the pages over them slide
        key(section) {
            Kept(app, section, saved) { Box(Modifier.fillMaxSize().background(AppTheme.color.background)) { BesideCutouts { SectionContent(app, section) } } }
        }
    }
}

@Composable
private fun Menu(app: SectionsApp, cardWidth: Dp) {
    val cards by app.cards.menu.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var usage by remember { mutableStateOf(emptyList<DeviceUsage>()) }
    // the device is not measured for nobody
    if (app.menu.isMenuSeen) {
        LifecycleStartEffect(app) {
            val measuring = lifecycleScope.launch { app.phone.usage.collect { usage = (usage + it).takeLast(PerformanceMapper.SAMPLES) } }
            onStopOrDispose { measuring.cancel() }
        }
    }
    MenuBackground()
    DrawerMenu(
        menu = cards,
        performance = remember(usage) { PerformanceMapper.map(usage.map { it.resources }) },
        isJank = usage.lastOrNull()?.isJank,
        version = "v${app.phone.version}",
        // the first tap shows the section beside the menu, the second one opens it
        onMenuClicked = { if (it.isSelected) app.menu.slide(scope, isOpened = true) else app.openCard(it.type) },
        modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Start)),
        cardWidth = cardWidth,
    )
}

/** The lists and the pages keep only the bars of the phone in mind: on its side a part of them would be under the camera. */
@Composable
private fun BesideCutouts(content: @Composable () -> Unit) = Box(Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))) { content() }

@Composable
private fun SectionContent(app: SectionsApp, section: Section) {
    val route = app.route
    val openPart = { app.menu.openPart }
    when (section) {
        Section.HEROES -> Heroes(viewModel { heroesViewModel(app.heroes.getListedHeroes, OpenedHeroes, app.phone.io, app.phone::log) }, onHero = { route.open(Page.Hero(it)) }, onDraft = app::openDraft, openPart)
        Section.ITEMS -> Items(viewModel { itemsViewModel(app.items.getListedItems, OpenedItems, app.phone.io, app.phone::log) }, onItem = { route.open(Page.Item(it)) }, openPart)
        Section.NEWS -> NewsList(
            viewModel = app.feed,
            onPost = { route.open(Page.Article(it)) },
            patch = viewModel { latestPatchViewModel(app.patches.getLatestPatch) },
            onPatch = { route.open(Page.Patch(it)) },
            openPart = openPart,
        )
        Section.TOURNAMENTS -> MatchesPage(viewModel { tournamentsViewModel(app.tournaments::loadMatches) }, onMatch = { route.open(Page.Match(it)) }, openPart)
        Section.STREAMS -> StreamsList(viewModel { app.streams.listViewModel() }, onStream = { route.open(Page.Stream(it)) }, openPart)
        Section.GAMES -> Games(
            viewModel = viewModel { app.games.games() },
            openPart = openPart,
            onGame = { id, mode -> route.openGame(id, mode) },
            onDaily = { route.openGame(GameIds.SHOW, GameMode.SOLO, isDaily = true) },
        )
    }
}

@Composable
private fun OpenedPage(app: SectionsApp, page: Page) {
    val route = app.route
    val phone = app.phone
    when (page) {
        Page.Menu, Page.MyMatch, is Page.Stream -> Unit
        is Page.Hero -> HeroPage(
            heroName = page.name,
            viewModel = viewModel { HeroPageViewModel(page.name, app.heroes.getDescription, app.heroes.getGuide, app.heroes.getMatchups, app.patches.getLatestPatch.changing(PatchTarget.Hero(page.name)), phone.io) },
            onBack = route::back,
            onPatch = { route.open(Page.Patch(it, PatchTarget.Hero(page.name))) },
            responses = HeroResponses(
                viewModel { ResponsesViewModel(page.name, phone.language, phone::read, phone::has, phone.responseFiles, phone.io) },
                phone.responsesPhone,
            ),
            isGuideFirst = page.isGuideFirst,
        )
        Page.Draft -> DraftPage(
            viewModel = viewModel { draftViewModel(app.heroes.getListedHeroes, app.heroes.getCounterpicks, phone.io, phone::log) },
            onBack = route::back,
            onHero = { route.open(Page.Hero(it)) },
        )
        is Page.Item -> {
            val viewModel = viewModel {
                val changedIn = app.patches.getLatestPatch.changing(PatchTarget.Item(page.key))
                itemInfoViewModel(page.key, app.items.getListedItems, phone::read, phone::has, { phone.language }, changedIn, phone.io)
            }
            DisposableEffect(viewModel) { onDispose { phone.stop() } }
            ItemPage(
                viewModel = viewModel,
                onBack = route::back,
                onItem = { route.open(Page.Item(it)) },
                onHero = { route.open(Page.Hero(it)) },
                onPatch = { route.open(Page.Patch(it, PatchTarget.Item(page.key))) },
                onPlay = { url -> phone.play(url, viewModel::onEndPlaying) },
                onStop = phone::stop,
            )
        }
        is Page.Article -> ArticlePage(viewModel { articleViewModel({ app.feed.post(page.id) }, app.news.getArticle) }, onBack = route::back)
        is Page.Patch -> PatchPage(
            viewModel = viewModel { patchViewModel(page.version, page.target, app.patches.getPatches, app.patches.getPatch) },
            onBack = route::back,
            onHero = { route.open(Page.Hero(it)) },
            onItem = { route.open(Page.Item(it)) },
        )
        is Page.Match -> MatchPage(viewModel { matchViewModel { app.tournaments.loadMatch(page.url) } }, onBack = route::back, onChannel = { route.open(Page.Stream(it)) })
        is Page.Game -> when (page.id) {
            GameIds.XO -> Xo(viewModel { app.games.xo(page.mode) }, route::back)
            GameIds.INVOKER -> Invoker(viewModel { app.games.invoker(page.mode) }, route::back)
            GameIds.MID -> Mid(viewModel { app.games.mid(page.mode) }, route::back)
            GameIds.GUESS -> Guess(viewModel { app.games.guess() }, route::back, phone::share)
            else -> Show(viewModel { app.games.show(page.mode, page.isDaily) }, route::back, phone::share, online = app.games.isOnline)
        }
    }
}

@Composable
private fun Stream(app: SectionsApp, page: Page.Stream) =
    StreamPage(page.login, viewModel { app.streams.pageViewModel() }, app.phone::streamPlayer, onBack = app.route::back)

// Android marks in its database what was opened, nothing on the screen depends on it
private object OpenedHeroes : UpdateStateViewedForHeroUseCase {
    override suspend fun invoke(name: String) = Unit
}

private object OpenedItems : UpdateItemViewedForItemUseCase {
    override suspend fun invoke(name: String) = Unit
}
