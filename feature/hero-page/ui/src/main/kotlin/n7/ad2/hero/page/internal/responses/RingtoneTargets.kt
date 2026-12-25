package n7.ad2.hero.page.internal.responses

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.CircularProgressIndicator
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Phone
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.core.ui.compose.view.StyleKit
import n7.ad2.feature.hero.page.ui.R
import n7.ad2.hero.page.internal.responses.ResponseRingtoneSetter.Target

/** Makes a line the call / notification / alarm sound. [current] is being set right now. */
@Composable
internal fun RingtoneTargets(current: Target?, onSet: (target: Target) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.response_set_as).uppercase(),
            fontSize = 11.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 1.2.sp,
            color = AppTheme.color.textSecondaryColor,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TargetTile(Icons.Default.Phone, R.string.response_target_call, current == Target.CALL, Modifier.weight(1f)) { onSet(Target.CALL) }
            TargetTile(Icons.Default.Notifications, R.string.response_target_notification, current == Target.NOTIFICATION, Modifier.weight(1f)) { onSet(Target.NOTIFICATION) }
            TargetTile(Icons.Default.Alarm, R.string.response_target_alarm, current == Target.ALARM, Modifier.weight(1f)) { onSet(Target.ALARM) }
        }
        Text(text = stringResource(R.string.response_write_settings_hint), style = AppTheme.style.body, color = AppTheme.color.textSecondaryColor)
    }
}

@Composable
private fun TargetTile(icon: ImageVector, @StringRes label: Int, isInProgress: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier = modifier
            .height(78.dp)
            .clip(StyleKit.tileShape)
            .background(if (isInProgress) AppTheme.color.primary.copy(alpha = 0.10f) else AppTheme.color.background)
            .border(1.5.dp, if (isInProgress) AppTheme.color.primary else Color.Transparent, StyleKit.tileShape)
            .clickable(role = Role.Button, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (isInProgress) {
            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp, color = AppTheme.color.primary)
        } else {
            Icon(imageVector = icon, contentDescription = null, tint = AppTheme.color.textSecondaryColor)
        }
        Box(Modifier.height(6.dp).width(1.dp))
        Text(text = stringResource(label), style = AppTheme.style.body, fontWeight = FontWeight.Medium, color = AppTheme.color.textColor)
    }
}
