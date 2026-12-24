package n7.ad2.companion.api

import android.content.Context
import android.os.LocaleList
import androidx.lifecycle.SavedStateHandle
import n7.ad2.companion.internal.CompanionViewModel
import n7.ad2.companion.internal.data.PreferencesSettings
import okio.Path.Companion.toOkioPath

fun companionViewModel(context: Context, handle: SavedStateHandle): CompanionViewModel = companionViewModel(
    handle,
    PreferencesSettings(context.getSharedPreferences("companion", Context.MODE_PRIVATE)),
    context.filesDir.toOkioPath() / "companion",
    listensUnseen = true,
)

/**
 * The texts of the section are in the first language of the phone, and the system has chosen for the app the first one it has:
 * the second of a phone in Ukrainian and Russian. It is put first. Call it before the section is shown.
 */
fun useAppLanguage(context: Context) = LocaleList.setDefault(context.resources.configuration.locales)
