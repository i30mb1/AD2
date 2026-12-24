package n7.ad2.core.ui

import platform.Foundation.NSArgumentDomain
import platform.Foundation.NSBundle
import platform.Foundation.NSUserDefaults

/**
 * The common texts are in the first language of the phone, and the system has chosen for the app the first one it has:
 * the second of a phone in Ukrainian and Russian. It is put first, only until the app is closed: the settings of the player stay.
 */
fun useAppLanguage() {
    val chosen = NSBundle.mainBundle.preferredLocalizations.firstOrNull() ?: return
    val settings = NSUserDefaults.standardUserDefaults
    settings.setVolatileDomain(settings.volatileDomainForName(NSArgumentDomain) + ("AppleLanguages" to listOf(chosen)), NSArgumentDomain)
}
