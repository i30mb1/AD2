package n7.ad2.feature.heroes.ui.internal

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import n7.ad2.android.DependenciesMap
import n7.ad2.android.DrawerPercentListener
import n7.ad2.android.HasDependencies
import n7.ad2.android.extension.postponeEnterUntil
import n7.ad2.android.findDependencies
import n7.ad2.android.getMainFragmentNavigator
import n7.ad2.android.rememberDrawerPercent
import n7.ad2.core.ui.content
import n7.ad2.feature.heroes.ui.api.Heroes
import n7.ad2.feature.heroes.ui.api.HeroesDependencies
import n7.ad2.feature.heroes.ui.api.heroesViewModel
import n7.ad2.ktx.viewModel

/**
 * @JvmOverloads - нужен для запуска этого фрагмента когда фарбирка для HeroesFragment не будет предоставлена
 * обычно она будет предоставлена в тестах, в проде зависимости берутся из Application
 */
internal class HeroesFragment @JvmOverloads constructor(override var dependenciesMap: DependenciesMap = emptyMap()) :
    Fragment(),
    HasDependencies {

    private val dependencies: HeroesDependencies by lazy { findDependencies() }

    private val viewModel: HeroesViewModel by viewModel {
        heroesViewModel(dependencies.getHeroesUseCase, dependencies.updateStateViewedForHeroUseCase, dependencies.dispatchersProvider.IO) { text -> dependencies.logger.log(text) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        postponeEnterUntil { viewModel.awaitHeroes() }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View = content {
        val openPart = rememberDrawerPercent(parentFragment as? DrawerPercentListener)
        Heroes(viewModel, ::onHeroClicked, ::onDraftClicked, openPart = { openPart.value })
    }

    private fun onHeroClicked(name: String) = open(dependencies.navigator.heroPageApi.getPagerFragment(name))

    private fun onDraftClicked() = open(dependencies.navigator.heroesApi.getDraftFragment())

    private fun open(page: Fragment) {
        getMainFragmentNavigator?.setMainFragment(page) {
            addToBackStack(null)
        }
    }
}
