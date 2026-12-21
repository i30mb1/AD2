package n7.ad2.core.ui.compose.view

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import n7.ad2.core.ui.R
import n7.ad2.core.ui.compose.AppTheme

/** A screen that failed to load: what happened in plain words, the technical text small under it and the way out. */
@Preview
@Composable
fun ErrorScreen(error: Throwable? = null, onRetryClicked: () -> Unit = {}) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(StyleKit.cardShape)
                .background(AppTheme.color.primary.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Default.Warning, contentDescription = null, tint = AppTheme.color.primary, modifier = Modifier.size(28.dp))
        }
        Text(
            text = stringResource(R.string.ui_error_title),
            fontSize = 22.sp,
            fontWeight = FontWeight.Black,
            color = AppTheme.color.textColor,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .padding(top = 16.dp)
                .semantics { heading() },
        )
        error?.message?.takeIf { it.isNotBlank() }?.let { message ->
            Text(
                text = message,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                fontFamily = FontFamily.Monospace,
                color = StyleKit.faint,
                textAlign = TextAlign.Center,
                maxLines = 4,
                modifier = Modifier
                    .padding(top = 12.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(StyleKit.tile)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            )
        }
        Box(
            modifier = Modifier
                .padding(top = 20.dp)
                .widthIn(max = 280.dp)
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(StyleKit.tileShape)
                .background(AppTheme.color.primary)
                .clickable(role = Role.Button, onClick = onRetryClicked),
            contentAlignment = Alignment.Center,
        ) {
            Text(text = stringResource(R.string.ui_retry), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White)
        }
    }
}
