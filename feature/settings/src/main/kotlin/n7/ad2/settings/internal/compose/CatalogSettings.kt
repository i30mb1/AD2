package n7.ad2.settings.internal.compose

import android.text.format.Formatter
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.Button
import androidx.compose.material.Card
import androidx.compose.material.Switch
import androidx.compose.material.Text
import androidx.compose.material.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.launch
import n7.ad2.catalog.CatalogUpdates
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.feature.settings.R

@Composable
internal fun CatalogSettings() {
    val context = LocalContext.current.applicationContext
    val state by CatalogUpdates.status.collectAsState()
    val scope = rememberCoroutineScope()
    Card(Modifier.fillMaxWidth().padding(12.dp)) {
        Column(Modifier.padding(16.dp)) {
            Text(stringResource(R.string.catalog_title), style = AppTheme.style.H3)
            val info = state.patch?.let {
                stringResource(R.string.catalog_patch, it, Formatter.formatShortFileSize(context, state.bytes))
            } ?: stringResource(R.string.catalog_builtin)
            Text(info, Modifier.padding(vertical = 8.dp), color = AppTheme.color.textSecondaryColor)
            if (!state.available) {
                Text(stringResource(R.string.catalog_offline))
                return@Column
            }
            if (state.lastCheck > 0) {
                Text(stringResource(R.string.catalog_checked, DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(state.lastCheck))))
            }
            if (state.pending) Text(stringResource(R.string.catalog_restart))
            if (state.failed) Text(stringResource(R.string.catalog_failed), color = AppTheme.color.textSecondaryColor)
            Toggle(stringResource(R.string.catalog_auto), state.automatic) { CatalogUpdates.configure(context, it, state.wifiOnly) }
            Toggle(stringResource(R.string.catalog_wifi), state.wifiOnly) { CatalogUpdates.configure(context, state.automatic, it) }
            Button(
                onClick = { scope.launch { CatalogUpdates.check(context) } },
                enabled = !state.checking,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(if (state.checking) R.string.catalog_checking else R.string.catalog_check))
            }
            if (state.patch != null) {
                TextButton(onClick = { scope.launch { CatalogUpdates.restore(context) } }, enabled = !state.checking) {
                    Text(stringResource(R.string.catalog_restore))
                }
            }
        }
    }
}

@Composable
private fun Toggle(label: String, checked: Boolean, change: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(checked, role = Role.Switch, onValueChange = change).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = null)
    }
}
