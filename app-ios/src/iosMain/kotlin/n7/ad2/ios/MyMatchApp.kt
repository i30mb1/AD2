package n7.ad2.ios

import androidx.compose.ui.window.ComposeUIViewController
import n7.ad2.companion.api.MyMatch
import n7.ad2.companion.api.MyMatchHost
import n7.ad2.companion.api.companionViewModel
import n7.ad2.companion.api.useAppLanguage
import platform.Foundation.NSURL
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationOpenSettingsURLString
import platform.UIKit.UIViewController

/** The only thing Swift knows about the common code. */
object MyMatchApp {

    /** Lives as long as the app: the system may make the window anew in the middle of a match. */
    private val viewModel by lazy { companionViewModel() }

    fun viewController(): UIViewController {
        useAppLanguage()
        return ComposeUIViewController { MyMatch(viewModel, Host) }
    }
}

private object Host : MyMatchHost {
    override val hasBack = false
    override val hasNetworkSettings = false
    override fun onBack() = Unit

    /** The iPhone asks about the local network by itself, the answer is changed in its settings. */
    override fun onAllow(isBlocked: Boolean) = openSettings()

    /** There is no way to open the page of Wi-Fi itself. */
    override fun onOpenNetworkSettings() = openSettings()

    private fun openSettings() {
        val url = NSURL.URLWithString(UIApplicationOpenSettingsURLString) ?: return
        UIApplication.sharedApplication.openURL(url, emptyMap<Any?, Any>(), null)
    }
}
