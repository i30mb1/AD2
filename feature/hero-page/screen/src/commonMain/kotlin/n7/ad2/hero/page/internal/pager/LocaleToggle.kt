package n7.ad2.hero.page.internal.pager

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import n7.ad2.core.ui.compose.view.SegmentedTabs

private val languages = listOf("ru", "en")

/** RU / EN over the hero art: dark under it, so it reads on any picture. */
@Composable
internal fun LocaleToggle(language: String, onLanguage: (language: String) -> Unit, modifier: Modifier = Modifier) {
    SegmentedTabs(
        titles = languages.map { it.uppercase() },
        selected = languages.indexOf(language),
        onSelect = { index -> if (languages[index] != language) onLanguage(languages[index]) },
        modifier = modifier,
        role = Role.RadioButton,
        height = 32.dp,
        segmentWidth = 42.dp,
        background = Color.Black.copy(alpha = 0.55f),
    )
}
