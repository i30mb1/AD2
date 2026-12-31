package n7.ad2.itempage.api

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import n7.ad2.itempage.internal.ItemInfoViewModel
import n7.ad2.itempage.internal.compose.ItemPageScreen
import n7.ad2.itempage.internal.domain.usecase.GetItemInfoUseCase
import n7.ad2.items.domain.usecase.GetItemsUseCase

/**
 * The page of an item.
 *
 * @param onItem opens another item by its key in the assets
 * @param onPatch opens what the patch, "7.42a", has done to the item
 * @param onPlay plays the sound of an ability, [ItemInfoViewModel.onEndPlaying] is waited for when it is over
 * @param onStop silences the sound that is playing
 */
@Composable
fun ItemPage(
    viewModel: ItemInfoViewModel,
    onBack: () -> Unit,
    onItem: (key: String) -> Unit,
    onHero: (name: String) -> Unit,
    onPatch: (version: String) -> Unit,
    onPlay: (url: String) -> Unit,
    onStop: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val playingUrl by viewModel.playingUrl.collectAsStateWithLifecycle()
    val changedIn by viewModel.changedIn.collectAsStateWithLifecycle()
    ItemPageScreen(
        state = state,
        playingUrl = playingUrl,
        onBackClicked = onBack,
        onRetryClicked = viewModel::load,
        onItemClicked = onItem,
        onHeroClicked = onHero,
        onPlayClicked = { url ->
            if (viewModel.playingUrl.value == url) {
                onStop()
                viewModel.onEndPlaying()
            } else {
                viewModel.onStartPlaying(url)
                onPlay(url)
            }
        },
        changedIn = changedIn,
        onPatchClicked = onPatch,
    )
}

/**
 * @param itemName the key of the item in the assets
 * @param readAsset the text of a file that comes with the app, it fails when there is no such file
 * @param hasAsset tells it without reading the file
 * @param language of the texts, "ru" or "en"
 * @param changedIn the newest patch when it has touched the item, null when it has not. It may never come
 */
fun itemInfoViewModel(
    itemName: String,
    getItems: GetItemsUseCase,
    readAsset: (path: String) -> String,
    hasAsset: (path: String) -> Boolean,
    language: () -> String,
    changedIn: Flow<String?>,
    io: CoroutineDispatcher,
): ItemInfoViewModel = ItemInfoViewModel(GetItemInfoUseCase(readAsset, hasAsset, getItems, io), language, itemName, changedIn)
