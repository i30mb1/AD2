package n7.ad2.drawer.menu

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.drawer.resources.*
import org.jetbrains.compose.resources.stringResource

/** Says where the small screen beside the menu goes: nobody would guess that it is to be pulled. */
@Composable
fun OpenArrow(onClick: () -> Unit, modifier: Modifier = Modifier) = Box(
    modifier = modifier
        .size(44.dp)
        .clip(CircleShape)
        .background(AppTheme.color.primary)
        .clickable(role = Role.Button, onClick = onClick),
    contentAlignment = Alignment.Center,
) {
    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = stringResource(Res.string.menu_open_section), tint = Color.White, modifier = Modifier.size(30.dp))
}

/** The edge of the opened screen the menu is behind. It is narrow: the tiles beside it are to be touched too. */
@Composable
fun MenuGrip(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val title = stringResource(Res.string.menu_show)
    Box(
        modifier = modifier
            .size(width = 16.dp, height = 88.dp)
            .clickable(interactionSource = null, indication = null, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = title }
            .padding(start = 3.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(Modifier.size(width = 4.dp, height = 44.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.4f)))
    }
}
