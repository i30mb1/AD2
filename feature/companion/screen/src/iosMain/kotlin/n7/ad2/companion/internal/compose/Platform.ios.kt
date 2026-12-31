package n7.ad2.companion.internal.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import n7.ad2.companion.engine.Signal
import platform.Foundation.NSProcessInfo
import platform.Foundation.isLowPowerModeEnabled
import platform.UIKit.UIAccessibilityIsReduceMotionEnabled
import platform.UIKit.UIApplication
import platform.UIKit.UIImpactFeedbackGenerator
import platform.UIKit.UIImpactFeedbackStyle

@Composable
internal actual fun KeepScreenOn(isOn: Boolean) = DisposableEffect(isOn) {
    UIApplication.sharedApplication.idleTimerDisabled = isOn
    onDispose { UIApplication.sharedApplication.idleTimerDisabled = false }
}

/** The app is dark as a whole, its status bar is light by itself; the light alert is short. */
@Composable
internal actual fun BarIcons(isLight: Boolean) = Unit

/** The iPhone has only short knocks for an app, so each signal is a few of them. */
@Composable
internal actual fun rememberShake(): (Signal) -> Unit = remember {
    val generator = UIImpactFeedbackGenerator(UIImpactFeedbackStyle.UIImpactFeedbackStyleHeavy);
    { signal ->
        CoroutineScope(Dispatchers.Main).launch {
            repeat(if (signal is Signal.Rune) 6 else 3) { knock ->
                generator.impactOccurred()
                delay(if (knock == 2) PAUSE else KNOCK)
            }
        }
    }
}

@Composable
internal actual fun rememberVoice(language: String): Voice = remember(language) { PhoneVoice(language) }

@Composable
internal actual fun rememberIsMotionWanted(): () -> Boolean =
    remember { { !UIAccessibilityIsReduceMotionEnabled() && !NSProcessInfo.processInfo.isLowPowerModeEnabled() } }

internal actual fun Modifier.systemGestureExclusion(): Modifier = this

private const val KNOCK = 60L
private const val PAUSE = 180L
