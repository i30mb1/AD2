package n7.ad2.core.ui.compose.view

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.WindowInsets
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.WindowInsetsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import n7.ad2.core.ui.compose.AppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
internal class StatusBarScrimTest {

    @get:Rule val compose = createComposeRule()

    private val isShown = mutableStateOf(false)
    private val openPart = mutableFloatStateOf(1f)
    private lateinit var padding: PaddingValues

    private fun show() {
        val insets = WindowInsetsCompat.Builder().setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, BAR, 0, 0)).build()
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.WindowInsets(insets)) {
                AppTheme(isDarkTheme = true) {
                    padding = rememberMenuPadding({ openPart.floatValue })
                    Box(Modifier.fillMaxSize().background(Color.Red)) { StatusBarScrim({ isShown.value }, { openPart.floatValue }) }
                }
            }
        }
    }

    private fun pixel(y: Int): Int = compose.onRoot().captureToImage().asAndroidBitmap().copy(Bitmap.Config.ARGB_8888, false).getPixel(5, y)

    @Test
    fun `what is scrolled under the clock is not seen`() {
        show()
        assertEquals(android.graphics.Color.RED, pixel(BAR / 2))
        isShown.value = true
        compose.waitForIdle()
        assertNotEquals(android.graphics.Color.RED, pixel(BAR / 2))
        assertEquals("only the bar is covered", android.graphics.Color.RED, pixel(BAR + 2))
    }

    @Test
    fun `under the open menu the list has no clock over it`() {
        show()
        isShown.value = true
        openPart.floatValue = .5f
        compose.waitForIdle()
        assertNotEquals(android.graphics.Color.RED, pixel(BAR / 2 - 2))
        assertEquals(android.graphics.Color.RED, pixel(BAR / 2 + 2))
    }

    @Test
    fun `the last tile can be scrolled from under the round button`() {
        show()
        compose.waitForIdle()
        assertEquals(68.dp, padding.calculateBottomPadding())
        assertEquals((6 + BAR).dp, padding.calculateTopPadding())
    }
}

private const val BAR = 40
