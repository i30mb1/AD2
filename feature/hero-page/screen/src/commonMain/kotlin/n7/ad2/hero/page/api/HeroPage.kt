package n7.ad2.hero.page.api

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import n7.ad2.hero.page.internal.pager.HeroPageScreen
import n7.ad2.hero.page.internal.pager.LocalBannerCollapse

/** A tab only one of the systems has. [trailing] stands in the banner next to the name while the tab is open. */
class HeroPageTab(val title: String, val trailing: @Composable () -> Unit = {}, val content: @Composable () -> Unit)

/** The page of a hero: the banner that folds and the tabs under it. */
@Composable
fun HeroPage(heroName: String, viewModel: HeroPageViewModel, onBack: () -> Unit, responses: HeroPageTab? = null) =
    HeroPageScreen(heroName, viewModel, onBack, responses)

/** Put on the scrolling list of a tab so the hero banner folds with it. */
@Composable
fun Modifier.foldsHeroBanner(): Modifier = LocalBannerCollapse.current?.let { nestedScroll(it) } ?: this
