package n7.ad2.companion.api

import androidx.lifecycle.SavedStateHandle
import n7.ad2.companion.internal.CompanionViewModel
import n7.ad2.companion.internal.data.DefaultsSettings
import okio.Path.Companion.toPath
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSArgumentDomain
import platform.Foundation.NSBundle
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSUserDefaults
import platform.Foundation.NSUserDomainMask

fun companionViewModel(): CompanionViewModel = companionViewModel(
    SavedStateHandle(),
    DefaultsSettings(NSUserDefaults.standardUserDefaults),
    (NSSearchPathForDirectoriesInDomains(NSApplicationSupportDirectory, NSUserDomainMask, true).first() as String).toPath() / "companion",
    listensUnseen = false,
)

/**
 * The texts of the section are in the first language of the phone, and the system has chosen for the app the first one it has:
 * the second of a phone in Ukrainian and Russian. It is put first, only until the app is closed: the settings of the player stay.
 */
fun useAppLanguage() {
    val chosen = NSBundle.mainBundle.preferredLocalizations.firstOrNull() ?: return
    val settings = NSUserDefaults.standardUserDefaults
    settings.setVolatileDomain(settings.volatileDomainForName(NSArgumentDomain) + ("AppleLanguages" to listOf(chosen)), NSArgumentDomain)
}
