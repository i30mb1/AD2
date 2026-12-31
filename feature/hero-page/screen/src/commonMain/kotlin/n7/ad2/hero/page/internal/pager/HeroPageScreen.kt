package n7.ad2.hero.page.internal.pager

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.rememberScrollableState
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import n7.ad2.hero.page.api.HeroPageViewModel
import n7.ad2.hero.page.api.HeroResponses
import n7.ad2.hero.page.api.ResponsesViewModel
import n7.ad2.hero.page.internal.guides.HeroGuideScreen
import n7.ad2.hero.page.internal.info.HeroInfoScreen
import n7.ad2.hero.page.internal.info.InfoState
import n7.ad2.hero.page.internal.responses.ResponsesScreen
import n7.ad2.hero.page.resources.*
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun HeroPageScreen(
    heroName: String,
    viewModel: HeroPageViewModel,
    onBack: () -> Unit,
    onPatch: (version: String) -> Unit,
    responses: HeroResponses?,
    isGuideFirst: Boolean,
) {
    val info by viewModel.info.collectAsStateWithLifecycle()
    val guide by viewModel.guide.collectAsStateWithLifecycle()
    // without the description the banner shows only the name and the art
    val description = (info as? InfoState.Data)?.info?.description
    val tabTitles = listOfNotNull(stringResource(Res.string.hero_info), responses?.let { stringResource(Res.string.hero_sound) }, stringResource(Res.string.hero_guide))
    val pagerState = rememberPagerState(initialPage = if (isGuideFirst) tabTitles.lastIndex else 0, pageCount = { tabTitles.size })
    val scope = rememberCoroutineScope()
    val rangePx = with(LocalDensity.current) { (BANNER_HEIGHT - TOOLBAR_HEIGHT).toPx() }
    val collapse = remember(rangePx) { BannerCollapse(rangePx) }

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
        // on a lying phone these two are in the middle of the screen: the page must move under a finger there too
        Column(Modifier.scrollable(rememberScrollableState(collapse::consume), Orientation.Vertical)) {
            HeroBanner(
                heroName = description?.name?.ifEmpty { null } ?: heroName,
                artUrl = heroArt(heroName),
                description = description,
                collapse = { collapse.fraction },
                onBack = onBack,
                trailing = if (responses != null && pagerState.currentPage == RESPONSES_PAGE) ({ ResponsesLanguage(responses.viewModel) }) else null,
            )
            HeroPageTabs(
                titles = tabTitles,
                selected = pagerState.currentPage,
                onSelect = { index -> scope.launch { pagerState.animateScrollToPage(index) } },
            )
        }
        CompositionLocalProvider(LocalBannerCollapse provides collapse) {
            HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
                when {
                    page == 0 -> HeroInfoScreen(info, onPatch)
                    page == RESPONSES_PAGE && responses != null -> ResponsesScreen(responses)
                    else -> HeroGuideScreen(guide)
                }
            }
        }
    }
}

@Composable
private fun ResponsesLanguage(viewModel: ResponsesViewModel) {
    val language by viewModel.language.collectAsStateWithLifecycle()
    LocaleToggle(language, onLanguage = { viewModel.load(it) })
}

/** The files of a hero are kept under its name in small letters. */
private fun heroArt(heroName: String) = "heroes/${heroName.lowercase().replace(' ', '_')}/full.webp"

private const val RESPONSES_PAGE = 1
