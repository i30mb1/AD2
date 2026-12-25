package n7.ad2.sections.internal

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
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
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import n7.ad2.core.ui.compose.AppTheme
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
        BesideCutouts { OpenedPage(app, page) }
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
        Section.NEWS -> NewsList(app.feed, onPost = { route.open(Page.Article(it)) })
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
        is Page.Root -> Unit
        is Page.Hero -> HeroPage(
            heroName = page.name,
            viewModel = viewModel { HeroPageViewModel(page.name, app.heroes.getDescription, app.heroes.getGuide, app.heroes.getMatchups, phone.io) },
            onBack = route::back,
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
        is Page.Game -> when (page.id) {
            GameIds.XO -> Xo(viewModel { app.games.xo(page.mode) }, route::back)
            GameIds.INVOKER -> Invoker(viewModel { app.games.invoker(page.mode) }, route::back)
            GameIds.MID -> Mid(viewModel { app.games.mid(page.mode) }, route::back)
            else -> Show(viewModel { app.games.show(page.mode, page.isDaily) }, route::back, phone::share, online = false)
        }
    }
}

// Android marks in its database what was opened, nothing on the screen depends on it
private object OpenedHeroes : UpdateStateViewedForHeroUseCase {
    override suspend fun invoke(name: String) = Unit
}

private object OpenedItems : UpdateItemViewedForItemUseCase {
    override suspend fun invoke(name: String) = Unit
}
