package n7.ad2.games.internal

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import javax.inject.Inject
import n7.ad2.android.DependenciesMap
import n7.ad2.android.DrawerPercentListener
import n7.ad2.android.HasDependencies
import n7.ad2.android.findDependencies
import n7.ad2.android.getMainFragmentNavigator
import n7.ad2.core.ui.content
import n7.ad2.games.api.GameIds
import n7.ad2.games.api.Games
import n7.ad2.games.api.GamesFactory
import n7.ad2.games.internal.di.DaggerGamesComponent
import n7.ad2.games.internal.games.invoker.InvokerFragment
import n7.ad2.games.internal.games.mid.MidFragment
import n7.ad2.games.internal.games.show.ShowFragment
import n7.ad2.games.internal.games.xo.XoFragment
import n7.ad2.games.internal.party.PartyFactory
import n7.ad2.games.room.GameMode
import n7.ad2.ktx.viewModel

internal class GamesFragment @JvmOverloads constructor(override var dependenciesMap: DependenciesMap = emptyMap()) :
    Fragment(),
    HasDependencies {

    @Inject lateinit var gamesFactory: GamesFactory

    @Inject lateinit var partyFactory: PartyFactory

    private val viewModel: GamesViewModel by viewModel { gamesFactory.games(partyFactory::create) }

    private val permissionRequest = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        viewModel.onWifiDirectPermission(granted)
    }

    override fun onAttach(context: Context) {
        super.onAttach(context)
        DaggerGamesComponent.factory().create(findDependencies()).inject(this)
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View = content {
        val drawer = parentFragment as? DrawerPercentListener
        // without a menu (the demo) the screen is always open
        val percent = remember { mutableFloatStateOf(if (drawer == null) 1f else 0f) }
        DisposableEffect(drawer) {
            val listener: (Float) -> Unit = { percent.floatValue = it }
            drawer?.setDrawerPercentListener(listener)
            onDispose { drawer?.removeDrawerPercentListener(listener) }
        }
        Games(
            viewModel = viewModel,
            openPart = { percent.floatValue },
            onGame = { gameId, mode -> open(gameFragment(gameId, mode)) },
            onDaily = { open(ShowFragment.getInstance(GameMode.SOLO, daily = true)) },
        )
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.NEARBY_WIFI_DEVICES) == PackageManager.PERMISSION_GRANTED) {
            viewModel.onWifiDirectPermission(true)
        } else if (savedInstanceState == null) {
            permissionRequest.launch(Manifest.permission.NEARBY_WIFI_DEVICES)
        }
    }

    private fun gameFragment(gameId: String, mode: GameMode): Fragment = when (gameId) {
        GameIds.MID -> MidFragment.getInstance(mode)
        GameIds.INVOKER -> InvokerFragment.getInstance(mode)
        GameIds.XO -> XoFragment.getInstance(mode)
        else -> ShowFragment.getInstance(mode)
    }

    private fun open(fragment: Fragment) {
        getMainFragmentNavigator?.setMainFragment(fragment) {
            addToBackStack(null)
        }
    }
}
