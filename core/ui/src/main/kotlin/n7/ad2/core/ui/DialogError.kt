package n7.ad2.core.ui

import android.graphics.Color as AndroidColor
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.os.bundleOf
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import n7.ad2.core.ui.compose.AppTheme
import n7.ad2.core.ui.compose.view.StyleKit

fun Fragment.showDialogError(throwable: Throwable) = showDialogError(throwable.toString())

fun Fragment.showDialogError(title: String) {
    val dialogError = DialogError.newInstance(title)
    dialogError.show(childFragmentManager, null)
}

fun FragmentActivity.showDialogError(throwable: Throwable) = showDialogError(throwable.toString())

fun FragmentActivity.showDialogError(title: String) {
    val dialogError = DialogError.newInstance(title)
    dialogError.show(supportFragmentManager, null)
}

class DialogError : DialogFragment() {

    companion object {
        const val BODY_KEY = "BODY_KEY"
        fun newInstance(title: String): DialogError = DialogError().apply {
            arguments = bundleOf(BODY_KEY to title)
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View = content {
        ErrorDialogContent(requireArguments().getString(BODY_KEY).orEmpty(), onCloseClicked = ::dismiss)
    }

    override fun onStart() {
        super.onStart()
        // the card draws its own rounded background, the window around it is only the dim
        dialog?.window?.apply {
            setBackgroundDrawable(ColorDrawable(AndroidColor.TRANSPARENT))
            setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
    }
}

/** What happened in plain words on top, the technical [message] under it for a bug report. */
@Composable
internal fun ErrorDialogContent(message: String, onCloseClicked: () -> Unit) {
    Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(StyleKit.tile)
                .padding(20.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(StyleKit.tileShape)
                        .background(AppTheme.color.primary.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Default.Warning, contentDescription = null, tint = AppTheme.color.primary, modifier = Modifier.size(24.dp))
                }
                Text(
                    text = stringResource(R.string.ui_error_title),
                    fontSize = 20.sp,
                    lineHeight = 24.sp,
                    fontWeight = FontWeight.Black,
                    color = AppTheme.color.textColor,
                    modifier = Modifier
                        .padding(start = 12.dp)
                        .semantics { heading() },
                )
            }
            if (message.isNotBlank()) {
                Text(
                    text = message,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    fontFamily = FontFamily.Monospace,
                    color = StyleKit.faint,
                    modifier = Modifier
                        .padding(top = 14.dp)
                        .fillMaxWidth()
                        .heightIn(max = 160.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(AppTheme.color.background)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                )
            }
            Box(
                modifier = Modifier
                    .padding(top = 18.dp)
                    .fillMaxWidth()
                    .heightIn(min = 46.dp)
                    .clip(StyleKit.tileShape)
                    .background(AppTheme.color.primary)
                    .clickable(role = Role.Button, onClick = onCloseClicked),
                contentAlignment = Alignment.Center,
            ) {
                Text(text = stringResource(R.string.ui_close), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
        }
    }
}

@Preview
@Composable
private fun ErrorDialogPreview() {
    AppTheme(isDarkTheme = true) { ErrorDialogContent("java.net.UnknownHostException: Unable to resolve host", onCloseClicked = {}) }
}
