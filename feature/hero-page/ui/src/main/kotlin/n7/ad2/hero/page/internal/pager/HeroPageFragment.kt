package n7.ad2.hero.page.internal.pager

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.fragment.compose.AndroidFragment
import n7.ad2.android.findDependencies
import n7.ad2.core.ui.content
import n7.ad2.feature.hero.page.ui.R
import n7.ad2.hero.page.api.HeroPage
import n7.ad2.hero.page.api.HeroPageDependencies
import n7.ad2.hero.page.api.HeroPageTab
import n7.ad2.hero.page.api.HeroPageViewModel
import n7.ad2.hero.page.internal.responses.ResponsesFragment
import n7.ad2.ktx.lazyUnsafe
import n7.ad2.ktx.viewModel

class HeroPageFragment : Fragment() {

    companion object {
        private const val HERO_NAME = "HERO_NAME"
        fun getInstance(heroName: String): HeroPageFragment = HeroPageFragment().apply {
            arguments = bundleOf(HERO_NAME to heroName)
        }
    }

    private val heroName by lazyUnsafe { requireArguments().getString(HERO_NAME)!! }
    private val viewModel: HeroPageViewModel by viewModel {
        val dependencies: HeroPageDependencies = findDependencies()
        dependencies.logger.log("HeroInfoLoaded", mapOf("Hero" to heroName))
        HeroPageViewModel(heroName, dependencies.getHeroDescriptionUseCase, dependencies.getGuideForHeroUseCase, dependencies.getMatchupsUseCase, dependencies.dispatchersProvider.IO)
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View = content {
        val language = remember { ResponsesLanguage() }
        HeroPage(
            heroName = heroName,
            viewModel = viewModel,
            onBack = { requireActivity().onBackPressedDispatcher.onBackPressed() },
            responses = HeroPageTab(
                title = stringResource(R.string.hero_sound),
                trailing = { language.current?.let { locale -> LocaleToggle(locale, language.onPick) } },
            ) { CompositionLocalProvider(LocalResponsesLanguage provides language) { Responses(heroName) } },
        )
    }
}

/**
 * Пейджер готовит соседнюю вкладку заранее и может сделать это, когда экран героя уже закрыт: фрагмент-хозяин
 * уничтожен, и AndroidFragment падает на поиске FragmentManager (Play vitals, 28.11.2026). Тогда вкладку не строим.
 */
@Composable
private fun Responses(heroName: String) {
    val view = LocalView.current
    val hostAlive = remember(view) { runCatching { FragmentManager.findFragmentManager(view) }.isSuccess }
    if (hostAlive) AndroidFragment<ResponsesFragment>(arguments = bundleOf("HERO_NAME" to heroName))
}
