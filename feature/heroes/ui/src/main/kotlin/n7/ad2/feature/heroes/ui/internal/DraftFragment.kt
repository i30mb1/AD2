package n7.ad2.feature.heroes.ui.internal

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import n7.ad2.android.findDependencies
import n7.ad2.android.getMainFragmentNavigator
import n7.ad2.core.ui.content
import n7.ad2.feature.heroes.ui.api.DraftPage
import n7.ad2.feature.heroes.ui.api.HeroesDependencies
import n7.ad2.feature.heroes.ui.api.draftViewModel
import n7.ad2.feature.heroes.ui.internal.draft.DraftViewModel
import n7.ad2.ktx.lazyUnsafe
import n7.ad2.ktx.viewModel

internal class DraftFragment : Fragment() {

    private val dependencies: HeroesDependencies by lazyUnsafe { findDependencies() }
    private val viewModel: DraftViewModel by viewModel {
        // the view model lives longer than the fragment and must not hold it
        val logger = dependencies.logger
        draftViewModel(dependencies.getHeroesUseCase, dependencies.getCounterpicksUseCase, dependencies.dispatchersProvider.IO) { text -> logger.log(text) }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View = content {
        DraftPage(viewModel, onBack = { requireActivity().onBackPressedDispatcher.onBackPressed() }, onHero = ::openHero)
    }

    private fun openHero(name: String) {
        getMainFragmentNavigator?.setMainFragment(dependencies.navigator.heroPageApi.getPagerFragment(name)) {
            addToBackStack(null)
        }
    }
}
