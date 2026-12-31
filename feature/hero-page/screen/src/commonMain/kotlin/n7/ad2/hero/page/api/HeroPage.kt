package n7.ad2.hero.page.api

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import n7.ad2.hero.page.internal.pager.HeroPageScreen
import n7.ad2.hero.page.internal.pager.LocalBannerCollapse

/**
 * The page of a hero: the banner that folds and the tabs under it.
 *
 * @param onPatch opens what the patch, "7.42a", has done to the hero
 * @param isGuideFirst the page opens on the guide, not on the description
 */
@Composable
fun HeroPage(heroName: String, viewModel: HeroPageViewModel, onBack: () -> Unit, onPatch: (version: String) -> Unit, responses: HeroResponses? = null, isGuideFirst: Boolean = false) =
    HeroPageScreen(heroName, viewModel, onBack, onPatch, responses, isGuideFirst)

/** Put on the scrolling list of a tab so the hero banner folds with it. */
@Composable
internal fun Modifier.foldsHeroBanner(): Modifier = LocalBannerCollapse.current?.let { nestedScroll(it) } ?: this
