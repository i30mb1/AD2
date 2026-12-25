package n7.ad2.games.internal

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import javax.inject.Inject
import n7.ad2.android.DependenciesMap
import n7.ad2.android.DrawerPercentListener
import n7.ad2.android.HasDependencies
import n7.ad2.android.findDependencies
import n7.ad2.android.getMainFragmentNavigator
import n7.ad2.android.rememberDrawerPercent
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

    private val permissionRequest = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { tellPermissions() }

    /** One question of the system: both are "nearby devices" for it. Android 17 closed the local network behind its own permission. */
    private val permissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.CINNAMON_BUN) {
        arrayOf(Manifest.permission.NEARBY_WIFI_DEVICES, Manifest.permission.ACCESS_LOCAL_NETWORK)
    } else {
        arrayOf(Manifest.permission.NEARBY_WIFI_DEVICES)
    }

    override fun onAttach(context: Context) {
        super.onAttach(context)
        DaggerGamesComponent.factory().create(findDependencies()).inject(this)
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View = content {
        val openPart = rememberDrawerPercent(parentFragment as? DrawerPercentListener)
        Games(
            viewModel = viewModel,
            openPart = { openPart.value },
            onGame = { gameId, mode -> open(gameFragment(gameId, mode)) },
            onDaily = { open(ShowFragment.getInstance(GameMode.SOLO, daily = true)) },
        )
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        tellPermissions()
        if (savedInstanceState == null && !permissions.all(::isGranted)) permissionRequest.launch(permissions)
    }

    private fun tellPermissions() = viewModel.onPermissions(
        wifiDirect = isGranted(Manifest.permission.NEARBY_WIFI_DEVICES),
        localNetwork = Build.VERSION.SDK_INT < Build.VERSION_CODES.CINNAMON_BUN || isGranted(Manifest.permission.ACCESS_LOCAL_NETWORK),
    )

    private fun isGranted(permission: String) = ContextCompat.checkSelfPermission(requireContext(), permission) == PackageManager.PERMISSION_GRANTED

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
