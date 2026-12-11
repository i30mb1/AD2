package n7.ad2.hero.page.internal.pager

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import n7.ad2.AppLocale
import n7.ad2.core.ui.compose.view.SegmentedTabs

/**
 * Language of the replies, switched in the banner next to the hero name. The replies tab is a fragment of its own,
 * it reports the language it shows and takes the picks, the same way the banner fold reaches the tabs.
 */
internal class ResponsesLanguage {
    var current by mutableStateOf<AppLocale?>(null)
    var onPick: (AppLocale) -> Unit by mutableStateOf({})
}

internal val LocalResponsesLanguage = staticCompositionLocalOf<ResponsesLanguage?> { null }

private val locales = listOf(AppLocale.Russian, AppLocale.English)

/** RU / EN over the hero art: dark under it, so it reads on any picture. */
@Composable
internal fun LocaleToggle(locale: AppLocale, onLocaleChange: (AppLocale) -> Unit, modifier: Modifier = Modifier) {
    SegmentedTabs(
        titles = locales.map { it.value.uppercase() },
        selected = locales.indexOf(locale),
        onSelect = { index -> if (locales[index] != locale) onLocaleChange(locales[index]) },
        modifier = modifier,
        role = Role.RadioButton,
        height = 32.dp,
        segmentWidth = 42.dp,
        background = Color.Black.copy(alpha = 0.55f),
    )
}
