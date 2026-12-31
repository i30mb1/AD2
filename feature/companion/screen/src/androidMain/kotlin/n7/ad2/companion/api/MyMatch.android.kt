package n7.ad2.companion.api

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import n7.ad2.companion.internal.CompanionViewModel
import n7.ad2.companion.internal.data.PreferencesSettings
import n7.ad2.companion.internal.data.httpGet
import okio.Path.Companion.toOkioPath

fun companionViewModel(context: Context, handle: SavedStateHandle): CompanionViewModel = companionViewModel(
    handle,
    PreferencesSettings(context.getSharedPreferences("companion", Context.MODE_PRIVATE)),
    context.filesDir.toOkioPath() / "companion",
    load = ::httpGet,
    listensUnseen = true,
)
