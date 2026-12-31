package n7.ad2.companion.internal.compose

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import n7.ad2.companion.engine.Signal

// What the screens ask of the phone, each system does it in its own way.

@Composable
internal fun KeepScreenOn(isOn: Boolean) = n7.ad2.core.ui.KeepScreenOn(isOn)

/** The screens are dark in both themes of the app, so are the bars: [isLight] only under the light alert. */
@Composable
internal expect fun BarIcons(isLight: Boolean)

/** Shakes the phone, each kind of a signal in its own way. */
@Composable
internal expect fun rememberShake(): (Signal) -> Unit

/** The voice of the phone. It is there between [start] and [stop]; when the phone has none for the language, it is silent. */
internal interface Voice {

    /** TalkBack or VoiceOver: it says every signal by itself. */
    val isScreenReaderOn: Boolean
    fun start()
    fun say(words: String)
    fun stop()
}

/** @param language of the words, "ru-RU" */
@Composable
internal expect fun rememberVoice(language: String): Voice

/** False when the phone saves the battery or its owner has switched the animations off. */
@Composable
internal expect fun rememberIsMotionWanted(): () -> Boolean

/** The edge of the phone belongs to this place, a drag from it does not go back. */
internal expect fun Modifier.systemGestureExclusion(): Modifier
