package n7.ad2.itempage.internal

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.media3.common.util.UnstableApi
import n7.ad2.android.findDependencies
import n7.ad2.android.getMainFragmentNavigator
import n7.ad2.core.ui.content
import n7.ad2.itempage.api.ItemPage
import n7.ad2.itempage.api.ItemPageDependencies
import n7.ad2.itempage.api.itemInfoViewModel
import n7.ad2.items.domain.model.PatchTarget
import n7.ad2.items.domain.usecase.changing
import n7.ad2.ktx.lazyUnsafe
import n7.ad2.ktx.viewModel
import n7.ad2.mediaplayer.AudioExoPlayer

@UnstableApi
internal class ItemInfoFragment : Fragment() {

    companion object {
        private const val ITEM_NAME = "ITEM_NAME"
        fun getInstance(itemName: String): ItemInfoFragment = ItemInfoFragment().apply {
            arguments = bundleOf(ITEM_NAME to itemName)
        }
    }

    private val audioExoPlayer: AudioExoPlayer by lazyUnsafe { AudioExoPlayer(requireActivity().application, viewLifecycleOwner.lifecycle) }
    private val itemName: String by lazyUnsafe { requireArguments().getString(ITEM_NAME)!! }

    private val dependencies by lazyUnsafe { findDependencies<ItemPageDependencies>() }

    private val viewModel: ItemInfoViewModel by viewModel {
        // the view model lives longer than the fragment and must not hold it
        val res = dependencies.res
        val appInfo = dependencies.appInfo
        itemInfoViewModel(
            itemName = itemName,
            getItems = dependencies.getItemsUseCase,
            readAsset = { path -> res.getAssets(path).bufferedReader().use { it.readText() } },
            hasAsset = { path -> runCatching { res.getAssets(path).close() }.isSuccess },
            language = { appInfo.appLocale.value },
            changedIn = dependencies.getLatestPatchUseCase.changing(PatchTarget.Item(itemName)),
            io = dependencies.dispatchersProvider.IO,
        )
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View = content {
        ItemPage(
            viewModel = viewModel,
            onBack = { requireActivity().onBackPressedDispatcher.onBackPressed() },
            onItem = ::openItem,
            onHero = ::openHero,
            onPatch = ::openPatch,
            onPlay = { url -> audioExoPlayer.play(url) },
            onStop = { audioExoPlayer.stop() },
        )
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        audioExoPlayer.playerStateListener = { state ->
            when (state) {
                AudioExoPlayer.PlayerState.Ended -> viewModel.onEndPlaying()
                is AudioExoPlayer.PlayerState.Error -> viewModel.onEndPlaying()
            }
        }
    }

    private fun openItem(key: String) = open(getInstance(key))

    private fun openHero(name: String) = open(dependencies.navigator.heroPageApi.getPagerFragment(name))

    private fun openPatch(version: String) = open(dependencies.navigator.newsApi.getPatchFragment(version, itemName = itemName))

    private fun open(page: Fragment) {
        getMainFragmentNavigator?.setMainFragment(page) {
            addToBackStack(null)
        }
    }
}
