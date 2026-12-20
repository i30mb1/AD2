package n7.ad2.companion.internal

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import javax.inject.Inject
import kotlinx.coroutines.launch
import n7.ad2.android.findDependencies
import n7.ad2.companion.engine.Catalog
import n7.ad2.companion.internal.compose.CompanionScreen
import n7.ad2.companion.internal.di.DaggerCompanionComponent
import n7.ad2.core.ui.content
import n7.ad2.ktx.viewModel

internal class CompanionFragment :
    Fragment(),
    CompanionActions {

    @Inject lateinit var viewModelFactory: CompanionViewModel.Factory

    @Inject lateinit var catalog: Catalog

    private val viewModel: CompanionViewModel by viewModel { handle -> viewModelFactory.create(handle) }

    private val permissionRequest = registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
        // the system refuses without asking: only its settings can help now
        val isBlocked = !isGranted && !shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_LOCAL_NETWORK)
        viewModel.onPermission(isGranted, isBlocked)
    }

    override fun onAttach(context: Context) {
        super.onAttach(context)
        DaggerCompanionComponent.factory().create(findDependencies()).inject(this)
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View = content {
        val state by viewModel.state.collectAsStateWithLifecycle()
        // back leads out of connecting first, then out of the section
        BackHandler(enabled = state is CompanionState.Setup || state is CompanionState.Allow || state is CompanionState.NoNetwork || state is CompanionState.Ready || state is CompanionState.Loading) {
            if (!viewModel.leaveSetup()) parentFragmentManager.popBackStack()
        }
        CompanionScreen(state, actions = this, catalog)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) { viewModel.keepFresh() }
        }
    }

    override fun onStart() {
        super.onStart()
        // the player may have changed it in the settings of the system
        viewModel.onPermission(hasPermission())
    }

    override fun onStop() {
        super.onStop()
        viewModel.saveMatch()
    }

    override fun onBack() = requireActivity().onBackPressedDispatcher.onBackPressed()

    override fun onConnect() = viewModel.connect()

    override fun onAllow() {
        val state = viewModel.state.value
        if (state is CompanionState.Allow && state.isBlocked) {
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", requireContext().packageName, null)))
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.CINNAMON_BUN) {
            permissionRequest.launch(Manifest.permission.ACCESS_LOCAL_NETWORK)
        }
    }

    override fun onOpenNetworkSettings() = startActivity(Intent(Settings.ACTION_WIFI_SETTINGS))

    override fun onReadySeen() {
        viewModel.leaveSetup()
    }

    override fun onGoalPicked(valve: String) = viewModel.onGoalPicked(valve)
    override fun onUltimateSeen(valve: String) = viewModel.onUltimateSeen(valve)
    override fun onJustPlayedShown() = viewModel.onJustPlayedShown()
    override fun onMatchOpened(matchId: String) = viewModel.onMatchOpened(matchId)

    override fun onRemindersChanged(reminders: Reminders) = viewModel.onRemindersChanged(reminders)

    /** Android 17 closed the local network behind a permission. */
    private fun hasPermission(): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.CINNAMON_BUN ||
        ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_LOCAL_NETWORK) == PackageManager.PERMISSION_GRANTED
}
