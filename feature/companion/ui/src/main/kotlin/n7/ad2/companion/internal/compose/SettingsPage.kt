package n7.ad2.companion.internal.compose

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import n7.ad2.companion.internal.CompanionActions
import n7.ad2.companion.internal.Reminders
import n7.ad2.feature.companion.ui.R

@Composable
internal fun SettingsPage(reminders: Reminders, actions: CompanionActions, onBack: () -> Unit) {
    Page(header = { PageHeader(stringResource(R.string.companion_settings), onBack) }) { bottom ->
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, bottom = bottom)) {
            Heading(stringResource(R.string.companion_reminders), 24, Modifier.padding(top = 22.dp, bottom = 6.dp))
            Switch(R.drawable.companion_ic_rune, stringResource(R.string.companion_rune_power), stringResource(R.string.companion_reminder_rune), reminders.isRuneOn) {
                actions.onRemindersChanged(reminders.copy(isRuneOn = it))
            }
            HairLine()
            Switch(R.drawable.companion_ic_scroll, stringResource(R.string.companion_no_teleport), stringResource(R.string.companion_reminder_teleport), reminders.isTeleportOn) {
                actions.onRemindersChanged(reminders.copy(isTeleportOn = it))
            }
            HairLine()
            Switch(R.drawable.companion_ic_talent, stringResource(R.string.companion_keys), stringResource(R.string.companion_reminder_keys), reminders.areKeysOn) {
                actions.onRemindersChanged(reminders.copy(areKeysOn = it))
            }
            Heading(stringResource(R.string.companion_phone), 24, Modifier.padding(top = 24.dp, bottom = 6.dp))
            Option(R.drawable.companion_ic_again, stringResource(R.string.companion_connect_again), null, Modifier.tap(rowShape, onClick = actions::onConnect)) {
                Glyph(R.drawable.companion_ic_next, 24.dp, color = Palette.dim)
            }
        }
    }
}

@Composable
private fun Switch(@DrawableRes icon: Int, name: String, text: String, isOn: Boolean, onChange: (Boolean) -> Unit) {
    val interactions = remember { MutableInteractionSource() }
    val toggle = Modifier.pressFeedback(rowShape, interactions).toggleable(isOn, interactions, indication = null, role = Role.Switch, onValueChange = onChange)
    Option(icon, name, text, toggle) {
        val track = if (isOn) Modifier.background(Palette.green, CircleShape) else Modifier.background(Palette.track, CircleShape).border(1.dp, Palette.outline, CircleShape)
        Box(track.size(52.dp, 32.dp).padding(4.dp), if (isOn) Alignment.CenterEnd else Alignment.CenterStart) {
            Box(Modifier.size(24.dp).background(if (isOn) Palette.onGreen else Palette.dim, CircleShape))
        }
    }
}

@Composable
private fun Option(@DrawableRes icon: Int, name: String, text: String?, modifier: Modifier, end: @Composable () -> Unit) {
    Row(modifier.fillMaxWidth().heightIn(min = 74.dp).padding(vertical = 8.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
        Glyph(icon, 26.dp, color = Palette.dim)
        Column(Modifier.weight(1f)) {
            Body(name, 19, weight = FontWeight.Medium)
            if (text != null) Body(text, 16, color = Palette.dim)
        }
        end()
    }
}
