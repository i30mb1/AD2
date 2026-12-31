package n7.ad2.companion.internal.compose

import android.animation.ValueAnimator
import android.os.PowerManager
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.VibratorManager
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.systemGestureExclusion as excludeSystemGesture
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import n7.ad2.companion.engine.Signal

@Composable
internal actual fun KeepScreenOn(isOn: Boolean) {
    val view = LocalView.current
    DisposableEffect(view, isOn) {
        view.keepScreenOn = isOn
        onDispose { view.keepScreenOn = false }
    }
}

@Composable
internal actual fun BarIcons(isLight: Boolean) {
    val window = LocalActivity.current?.window ?: return
    DisposableEffect(window, isLight) {
        val bars = WindowCompat.getInsetsController(window, window.decorView)
        val (status, navigation) = bars.isAppearanceLightStatusBars to bars.isAppearanceLightNavigationBars
        bars.isAppearanceLightStatusBars = isLight
        bars.isAppearanceLightNavigationBars = isLight
        onDispose {
            bars.isAppearanceLightStatusBars = status
            bars.isAppearanceLightNavigationBars = navigation
        }
    }
}

@Composable
internal actual fun rememberShake(): (Signal) -> Unit {
    val context = LocalContext.current
    return remember(context) {
        { signal ->
            val effect = when (signal) {
                is Signal.Rune -> VibrationEffect.createWaveform(longArrayOf(0, PULSE, PAUSE, PULSE), intArrayOf(0, STRONGEST, 0, STRONGEST), -1)
                is Signal.NoTeleport -> VibrationEffect.createOneShot(PULSE, STRONGEST)
            }
            // the phone of a player is often silent: a notification would not shake it then
            context.getSystemService(VibratorManager::class.java).defaultVibrator.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_MEDIA))
        }
    }
}

@Composable
internal actual fun rememberVoice(language: String): Voice {
    val context = LocalContext.current
    return remember(context, language) { PhoneVoice(context, language) }
}

@Composable
internal actual fun rememberIsMotionWanted(): () -> Boolean {
    val context = LocalContext.current
    return remember(context) {
        val power = context.getSystemService(PowerManager::class.java);
        { ValueAnimator.areAnimatorsEnabled() && !power.isPowerSaveMode }
    }
}

internal actual fun Modifier.systemGestureExclusion(): Modifier = excludeSystemGesture()

private const val PULSE = 220L
private const val PAUSE = 130L
private const val STRONGEST = 255
