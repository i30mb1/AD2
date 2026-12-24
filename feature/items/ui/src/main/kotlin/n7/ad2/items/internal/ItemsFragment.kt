package n7.ad2.items.internal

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
import n7.ad2.items.api.Items
import n7.ad2.items.api.ItemsDependencies
import n7.ad2.items.api.itemsViewModel
import n7.ad2.ktx.viewModel

internal class ItemsFragment @JvmOverloads constructor(override var dependenciesMap: DependenciesMap = emptyMap()) :
    Fragment(),
    HasDependencies {

    private val dependencies by lazy { findDependencies<ItemsDependencies>() }

    private val viewModel: ItemsViewModel by viewModel {
        // the view model lives longer than the fragment and must not hold it
        val logger = dependencies.logger
        itemsViewModel(dependencies.getItemsUseCase, dependencies.updateItemViewedForItemUseCase, dependencies.dispatchersProvider.IO) { text -> logger.log(text) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        postponeEnterUntil { viewModel.awaitItems() }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View = content {
        val openPart = rememberDrawerPercent(parentFragment as? DrawerPercentListener)
        Items(viewModel, ::openItem, openPart = { openPart.value })
    }

    private fun openItem(name: String) {
        getMainFragmentNavigator?.setMainFragment(dependencies.navigator.itemPageApi.getItemPageFragment(name)) {
            addToBackStack(null)
        }
    }
}
