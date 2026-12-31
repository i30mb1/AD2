package n7.ad2.companion.internal

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import n7.ad2.android.findDependencies
import n7.ad2.android.getMainFragmentNavigator
import n7.ad2.companion.api.CompanionDependencies
import n7.ad2.companion.api.MyMatch
import n7.ad2.companion.api.MyMatchHost
import n7.ad2.companion.api.companionViewModel
import n7.ad2.core.ui.content
import n7.ad2.ktx.viewModel

internal class CompanionFragment :
    Fragment(),
    MyMatchHost {

    private val viewModel: CompanionViewModel by viewModel { handle -> companionViewModel(requireContext().applicationContext, handle) }

    private val permissionRequest = registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
        // the system refuses without asking: only its settings can help now
        val isBlocked = !isGranted && !shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_LOCAL_NETWORK)
        viewModel.onPermission(isGranted, isBlocked)
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View = content { MyMatch(viewModel, host = this, onBack = parentFragmentManager::popBackStack) }

    override fun onStart() {
        super.onStart()
        // the player may have changed it in the settings of the system
        viewModel.onPermission(hasPermission())
    }

    override val hasNetworkSettings = true

    override fun onAllow(isBlocked: Boolean) {
        if (isBlocked) {
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", requireContext().packageName, null)))
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.CINNAMON_BUN) {
            permissionRequest.launch(Manifest.permission.ACCESS_LOCAL_NETWORK)
        }
    }

    override fun onOpenNetworkSettings() = startActivity(Intent(Settings.ACTION_WIFI_SETTINGS))

    /** This fragment waits under the page and its view model goes on listening. */
    override fun onDraft() {
        getMainFragmentNavigator?.setMainFragment(findDependencies<CompanionDependencies>().navigator.heroesApi.getDraftFragment()) {
            addToBackStack(null)
        }
    }

    /** Android 17 closed the local network behind a permission. */
    private fun hasPermission(): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.CINNAMON_BUN ||
        ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_LOCAL_NETWORK) == PackageManager.PERMISSION_GRANTED
}
