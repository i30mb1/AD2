package n7.ad2.companion.internal.compose

import android.animation.ValueAnimator
import android.os.PowerManager
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.VibratorManager
import android.text.format.DateFormat
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.systemGestureExclusion as excludeSystemGesture
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import coil.compose.AsyncImage
import coil.compose.AsyncImagePainter
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import coil.size.Size
import java.io.IOException
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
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
internal actual fun BackHandler(enabled: Boolean, onBack: () -> Unit) = androidx.activity.compose.BackHandler(enabled, onBack)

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
internal actual fun rememberIsMotionWanted(): () -> Boolean {
    val context = LocalContext.current
    return remember(context) {
        val power = context.getSystemService(PowerManager::class.java);
        { ValueAnimator.areAnimatorsEnabled() && !power.isPowerSaveMode }
    }
}

internal actual fun Modifier.systemGestureExclusion(): Modifier = excludeSystemGesture()

@Composable
internal actual fun AssetImage(path: String, contentDescription: String?, modifier: Modifier, contentScale: ContentScale, colorFilter: ColorFilter?) =
    AsyncImage("file:///android_asset/$path", contentDescription, modifier, contentScale = contentScale, colorFilter = colorFilter)

@Composable
internal actual fun rememberAssetReader(): (path: String) -> String? {
    val assets = LocalContext.current.assets
    return remember(assets) {
        { path ->
            try {
                assets.open(path).use { it.readBytes().decodeToString() }
            } catch (_: IOException) {
                null
            }
        }
    }
}

@Composable
internal actual fun rememberRender(url: String): Render {
    val context = LocalContext.current
    val request = remember(url) { ImageRequest.Builder(context).data(url).size(Size.ORIGINAL).build() }
    val painter = rememberAsyncImagePainter(request)
    return Render(painter, isLoaded = painter.state is AsyncImagePainter.State.Success)
}

@Composable
internal actual fun goldText(gold: Int): String {
    val locale = LocalConfiguration.current.locales[0]
    return remember(gold, locale) { NumberFormat.getIntegerInstance(locale).format(gold) }
}

internal actual fun daysSince(millis: Long): Int = ChronoUnit.DAYS.between(day(millis), LocalDate.now()).toInt()

@Composable
internal actual fun dateText(millis: Long): String {
    val locale = LocalConfiguration.current.locales[0]
    return DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "dMMMM"), locale).format(day(millis))
}

private fun day(millis: Long): LocalDate = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()

private const val PULSE = 220L
private const val PAUSE = 130L
private const val STRONGEST = 255
