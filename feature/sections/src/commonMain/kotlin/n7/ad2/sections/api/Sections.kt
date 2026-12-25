package n7.ad2.sections.api

import androidx.compose.runtime.Composable
import n7.ad2.companion.api.ListenToMatch
import n7.ad2.companion.api.MyMatchHost
import n7.ad2.companion.api.MyMatchScreen
import n7.ad2.companion.internal.CompanionViewModel
import n7.ad2.sections.internal.SectionsScreen

/** The whole app: the menu and the open section. The match is heard on every one of them. */
@Composable
fun Sections(app: SectionsApp, match: CompanionViewModel, host: MyMatchHost) {
    ListenToMatch(match)
    SectionsScreen(app) { onBack -> MyMatchScreen(match, host, onBack) }
}
