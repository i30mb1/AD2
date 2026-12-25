package n7.ad2.sections.internal

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.core.ui.compose.view.SegmentedTabs
import n7.ad2.feature.heroes.ui.api.Heroes
import n7.ad2.feature.heroes.ui.api.heroesViewModel
import n7.ad2.games.api.GameIds
import n7.ad2.games.api.Games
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
import n7.ad2.items.domain.usecase.UpdateItemViewedForItemUseCase
import n7.ad2.news.api.ArticlePage
import n7.ad2.news.api.NewsList
import n7.ad2.news.api.articleViewModel
import n7.ad2.sections.api.SectionsApp
import n7.ad2.sections.resources.Res
import n7.ad2.sections.resources.section_news
import n7.ad2.sections.resources.section_streams
import n7.ad2.sections.resources.section_tournaments
import n7.ad2.streams.api.StreamPage
import n7.ad2.streams.api.StreamsList
import n7.ad2.tournaments.api.MatchPage
import n7.ad2.tournaments.api.MatchesPage
import n7.ad2.tournaments.api.matchViewModel
import n7.ad2.tournaments.api.tournamentsViewModel
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun SectionsScreen(app: SectionsApp, match: @Composable () -> Unit) = AppTheme(isDarkTheme = true) {
    val currentMatch by rememberUpdatedState(match)
    val route = app.route
    val saved = rememberSaveableStateHolder()
    // the sections change at once, only the pages over them slide
    key(route.section) {
        PageStack(route.pages(route.section), onBack = route::back, modifier = Modifier.fillMaxSize().background(AppTheme.color.background)) { page ->
            KeptPage(app, page, saved) { Page(app, page) { currentMatch() } }
        }
    }
}

/** What was typed and scrolled on a page waits for it under another page and in another section, until it is closed. */
@Composable
private fun KeptPage(app: SectionsApp, page: Page, saved: SaveableStateHolder, content: @Composable () -> Unit) {
    DisposableEffect(page) { onDispose { app.stores.clearClosed(app.route).forEach { saved.removeState(it.toString()) } } }
    saved.SaveableStateProvider(page.toString()) {
        CompositionLocalProvider(LocalViewModelStoreOwner provides app.stores.of(page), content)
    }
}

@Composable
private fun Page(app: SectionsApp, page: Page, match: @Composable () -> Unit) = Box(Modifier.fillMaxSize().background(AppTheme.color.background)) {
    if (page is Page.Root) {
        SectionFrame(page.section, app.route::pick) {
            // the match has its own distance from the edges
            if (page.section == Section.MATCH) match() else BesideCutouts { Root(app, page.section) }
        }
    } else {
        // the video takes the whole screen and keeps its buttons away from the edges by itself
        if (page is Page.Stream) Stream(app, page) else BesideCutouts { OpenedPage(app, page) }
    }
}

/** The lists and the pages keep only the bars of the phone in mind: on its side a part of them would be under the camera. */
@Composable
private fun BesideCutouts(content: @Composable () -> Unit) = Box(Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))) { content() }

@Composable
private fun Root(app: SectionsApp, section: Section) {
    val route = app.route
    when (section) {
        Section.HEROES -> Heroes(viewModel { heroesViewModel(app.heroes.getListedHeroes, OpenedHeroes, app.phone.io, app.phone::log) }, onHero = { route.open(Page.Hero(it)) })
        Section.ITEMS -> Items(viewModel { itemsViewModel(app.items.getListedItems, OpenedItems, app.phone.io, app.phone::log) }, onItem = { route.open(Page.Item(it)) })
        Section.MATCH -> Unit
        Section.NEWS -> NewsParts(route) { part ->
            when (part) {
                NewsPart.NEWS -> NewsList(app.feed, onPost = { route.open(Page.Article(it)) }, UnderTabs)
                NewsPart.TOURNAMENTS -> MatchesPage(viewModel { tournamentsViewModel(app.tournaments::loadMatches) }, onMatch = { route.open(Page.Match(it)) }, UnderTabs)
                NewsPart.STREAMS -> StreamsList(viewModel { app.streams.listViewModel() }, onStream = { route.open(Page.Stream(it)) }, UnderTabs)
            }
        }
        Section.GAMES -> Games(
            viewModel = viewModel { app.games.games() },
            openPart = { 1f },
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
        is Page.Root, is Page.Stream -> Unit
        is Page.Hero -> HeroPage(
            heroName = page.name,
            viewModel = viewModel { HeroPageViewModel(page.name, app.heroes.getDescription, app.heroes.getGuide, app.heroes.getMatchups, phone.io) },
            onBack = route::back,
            responses = HeroResponses(
                viewModel { ResponsesViewModel(page.name, phone.language, phone::read, phone::has, phone.responseFiles, phone.io) },
                phone.responsesPhone,
            ),
        )
        is Page.Item -> {
            val viewModel = viewModel { itemInfoViewModel(page.key, app.items.getListedItems, phone::read, phone::has, { phone.language }, phone.io) }
            DisposableEffect(viewModel) { onDispose { phone.stop() } }
            ItemPage(
                viewModel = viewModel,
                onBack = route::back,
                onItem = { route.open(Page.Item(it)) },
                onHero = { route.open(Page.Hero(it)) },
                onPlay = { url -> phone.play(url, viewModel::onEndPlaying) },
                onStop = phone::stop,
            )
        }
        is Page.Article -> ArticlePage(viewModel { articleViewModel({ app.feed.post(page.id) }, app.news.getArticle) }, onBack = route::back)
        is Page.Match -> MatchPage(viewModel { matchViewModel { app.tournaments.loadMatch(page.url) } }, onBack = route::back, onChannel = { route.open(Page.Stream(it)) })
        is Page.Game -> when (page.id) {
            GameIds.XO -> Xo(viewModel { app.games.xo(page.mode) }, route::back)
            GameIds.INVOKER -> Invoker(viewModel { app.games.invoker(page.mode) }, route::back)
            GameIds.MID -> Mid(viewModel { app.games.mid(page.mode) }, route::back)
            else -> Show(viewModel { app.games.show(page.mode, page.isDaily) }, route::back, phone::share, online = app.games.isOnline)
        }
    }
}

@Composable
private fun Stream(app: SectionsApp, page: Page.Stream) =
    StreamPage(page.login, viewModel { app.streams.pageViewModel() }, app.phone::streamPlayer, onBack = app.route::back)

/** The room for the clock is above the tabs, the list under them needs none. */
private val UnderTabs: () -> Float = { 0f }

/** Every part keeps its place in the list while the others are looked at. */
@Composable
private fun NewsParts(route: Route, content: @Composable (NewsPart) -> Unit) {
    val saved = rememberSaveableStateHolder()
    val titles = listOf(stringResource(Res.string.section_news), stringResource(Res.string.section_tournaments), stringResource(Res.string.section_streams))
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        SegmentedTabs(
            titles = titles,
            selected = route.newsPart.ordinal,
            onSelect = { route.newsPart = NewsPart.entries[it] },
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp).widthIn(max = 560.dp),
        )
        Box(Modifier.weight(1f)) { saved.SaveableStateProvider(route.newsPart.name) { content(route.newsPart) } }
    }
}

// Android marks in its database what was opened, nothing on the screen depends on it
private object OpenedHeroes : UpdateStateViewedForHeroUseCase {
    override suspend fun invoke(name: String) = Unit
}

private object OpenedItems : UpdateItemViewedForItemUseCase {
    override suspend fun invoke(name: String) = Unit
}
