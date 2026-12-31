package n7.ad2.news.ui.internal.screen.patch

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import n7.ad2.android.findDependencies
import n7.ad2.android.getMainFragmentNavigator
import n7.ad2.core.ui.content
import n7.ad2.items.domain.model.PatchTarget
import n7.ad2.ktx.lazyUnsafe
import n7.ad2.ktx.viewModel
import n7.ad2.news.api.PatchPage
import n7.ad2.news.api.patchViewModel
import n7.ad2.news.internal.PatchViewModel
import n7.ad2.news.ui.api.NewsDependencies

internal class PatchFragment : Fragment() {

    companion object {
        private const val VERSION = "VERSION"
        private const val HERO_NAME = "HERO_NAME"
        private const val ITEM_NAME = "ITEM_NAME"

        fun getInstance(version: String, heroName: String? = null, itemName: String? = null) = PatchFragment().apply {
            arguments = bundleOf(
                VERSION to version,
                HERO_NAME to heroName,
                ITEM_NAME to itemName,
            )
        }
    }

    private val dependencies: NewsDependencies by lazyUnsafe { findDependencies() }
    private val viewModel: PatchViewModel by viewModel {
        val arguments = requireArguments()
        val target = arguments.getString(HERO_NAME)?.let { PatchTarget.Hero(it) } ?: arguments.getString(ITEM_NAME)?.let { PatchTarget.Item(it) }
        patchViewModel(arguments.getString(VERSION)!!, target, dependencies.getPatchesUseCase, dependencies.getPatchUseCase)
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View = content {
        PatchPage(
            viewModel = viewModel,
            onBack = { requireActivity().onBackPressedDispatcher.onBackPressed() },
            onHero = { name -> open(dependencies.navigator.heroPageApi.getPagerFragment(name)) },
            onItem = { key -> open(dependencies.navigator.itemPageApi.getItemPageFragment(key)) },
        )
    }

    private fun open(page: Fragment) {
        getMainFragmentNavigator?.setMainFragment(page) {
            addToBackStack(null)
        }
    }
}
