package n7.ad2.hero.page.internal.pager

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import n7.ad2.android.findDependencies
import n7.ad2.android.getMainFragmentNavigator
import n7.ad2.core.ui.content
import n7.ad2.hero.page.api.HeroPage
import n7.ad2.hero.page.api.HeroPageDependencies
import n7.ad2.hero.page.api.HeroPageViewModel
import n7.ad2.hero.page.api.HeroResponses
import n7.ad2.hero.page.api.ResponsesViewModel
import n7.ad2.hero.page.internal.responses.ResponseRingtone
import n7.ad2.hero.page.internal.responses.ResponseSound
import n7.ad2.hero.page.internal.responses.RingtoneTargets
import n7.ad2.hero.page.internal.responses.SavedResponses
import n7.ad2.items.domain.model.PatchTarget
import n7.ad2.items.domain.usecase.changing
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
        HeroPageViewModel(
            heroName = heroName,
            getDescription = dependencies.getHeroDescriptionUseCase,
            getGuide = dependencies.getGuideForHeroUseCase,
            getMatchups = dependencies.getMatchupsUseCase,
            changedIn = dependencies.getLatestPatchUseCase.changing(PatchTarget.Hero(heroName)),
            io = dependencies.dispatchersProvider.IO,
        )
    }
    private val responsesViewModel: ResponsesViewModel by viewModel {
        // the view model lives longer than the fragment and must not hold it
        val dependencies: HeroPageDependencies = findDependencies()
        val resources = dependencies.resources
        val io = dependencies.dispatchersProvider.IO
        ResponsesViewModel(
            heroName = heroName,
            language = dependencies.appInformation.appLocale.value,
            readAsset = { path -> resources.getAssets(path).bufferedReader().use { it.readText() } },
            hasAsset = { path -> runCatching { resources.getAssets(path).close() }.isSuccess },
            files = SavedResponses(dependencies.application, io),
            io = io,
        )
    }
    private val ringtone = ResponseRingtone(this)
    private val responses by lazyUnsafe {
        HeroResponses(responsesViewModel, ResponseSound(this)) { response ->
            RingtoneTargets(ringtone.target, onSet = { target -> ringtone.set(response, target) })
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View = content {
        HeroPage(
            heroName = heroName,
            viewModel = viewModel,
            onBack = { requireActivity().onBackPressedDispatcher.onBackPressed() },
            onPatch = ::openPatch,
            responses = responses,
        )
    }

    private fun openPatch(version: String) {
        val navigator = findDependencies<HeroPageDependencies>().navigator
        getMainFragmentNavigator?.setMainFragment(navigator.newsApi.getPatchFragment(version, heroName = heroName)) {
            addToBackStack(null)
        }
    }

    override fun onResume() {
        super.onResume()
        ringtone.onResume()
    }
}
