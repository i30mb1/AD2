package n7.ad2.companion.internal.compose

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import n7.ad2.companion.engine.Signal

// What the screens ask of the phone, each system does it in its own way.

@Composable
internal expect fun KeepScreenOn(isOn: Boolean)

/** The screens are dark in both themes of the app, so are the bars: [isLight] only under the light alert. */
@Composable
internal expect fun BarIcons(isLight: Boolean)

/** Shakes the phone, each kind of a signal in its own way. */
@Composable
internal expect fun rememberShake(): (Signal) -> Unit

/** False when the phone saves the battery or its owner has switched the animations off. */
@Composable
internal expect fun rememberIsMotionWanted(): () -> Boolean

/** The edge of the phone belongs to this place, a drag from it does not go back. */
internal expect fun Modifier.systemGestureExclusion(): Modifier
