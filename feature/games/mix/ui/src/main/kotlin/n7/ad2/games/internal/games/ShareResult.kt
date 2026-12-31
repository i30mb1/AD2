package n7.ad2.games.internal.games

import android.content.Intent
import androidx.fragment.app.Fragment

/** The result of a day goes to a chat the player picks */
internal fun Fragment.shareResult(text: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    startActivity(Intent.createChooser(send, null))
}
