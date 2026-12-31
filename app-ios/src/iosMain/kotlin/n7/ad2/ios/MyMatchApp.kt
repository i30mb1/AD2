package n7.ad2.ios

import androidx.compose.ui.window.ComposeUIViewController
import kotlin.experimental.ExperimentalNativeApi
import n7.ad2.companion.api.MyMatchHost
import n7.ad2.companion.api.companionViewModel
import n7.ad2.core.ui.useAppLanguage
import n7.ad2.sections.api.Sections
import n7.ad2.sections.api.SectionsApp
import platform.Foundation.NSURL
import platform.Foundation.NSUserDefaults
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationOpenSettingsURLString
import platform.UIKit.UIViewController

/** The only thing Swift knows about the common code. */
object MyMatchApp {

    /** Lives as long as the app: the system may make the window anew in the middle of a match. */
    private val match by lazy { companionViewModel(phone::loadUnkept) }

    private var window: UIViewController? = null
    private val phone = Phone { window }
    private val sections by lazy { SectionsApp(phone).also(::openAsked) }
    private val host by lazy { Host(sections) }

    fun viewController(): UIViewController {
        useAppLanguage()
        return ComposeUIViewController { Sections(sections, match, host) }.also { window = it }
    }

    /** The simulator in the cloud has no fingers: the page is told at the start. An app from the store does not listen. */
    @OptIn(ExperimentalNativeApi::class)
    private fun openAsked(sections: SectionsApp) {
        if (Platform.isDebugBinary) NSUserDefaults.standardUserDefaults.stringForKey("open")?.let(sections::open)
    }
}

private class Host(private val sections: SectionsApp) : MyMatchHost {
    override val hasNetworkSettings = false

    /** The iPhone asks about the local network by itself, the answer is changed in its settings. */
    override fun onAllow(isBlocked: Boolean) = openSettings()

    /** There is no way to open the page of Wi-Fi itself. */
    override fun onOpenNetworkSettings() = openSettings()

    override fun onDraft() = sections.openDraft()

    private fun openSettings() {
        val url = NSURL.URLWithString(UIApplicationOpenSettingsURLString) ?: return
        UIApplication.sharedApplication.openURL(url, emptyMap<Any?, Any>(), null)
    }
}
