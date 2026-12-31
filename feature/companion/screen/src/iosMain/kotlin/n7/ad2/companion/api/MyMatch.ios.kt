package n7.ad2.companion.api

import androidx.lifecycle.SavedStateHandle
import n7.ad2.companion.internal.CompanionViewModel
import n7.ad2.companion.internal.data.DefaultsSettings
import okio.Path.Companion.toPath
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSUserDefaults
import platform.Foundation.NSUserDomainMask

/** @param load the text behind an address of the internet, it fails with [BadAnswer] when the server refuses */
fun companionViewModel(load: suspend (url: String) -> String): CompanionViewModel = companionViewModel(
    SavedStateHandle(),
    DefaultsSettings(NSUserDefaults.standardUserDefaults),
    (NSSearchPathForDirectoriesInDomains(NSApplicationSupportDirectory, NSUserDomainMask, true).first() as String).toPath() / "companion",
    load = load,
    listensUnseen = false,
)
