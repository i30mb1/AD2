package n7.ad2.hero.page.internal.pager

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import java.io.File
import n7.ad2.core.ui.compose.AppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The art is as small as a phone, a wide screen must not stretch it until only a forehead is left. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BannerArtTest {

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    @get:Rule val folder = TemporaryFolder()

    private var background = 0

    /** The forehead is red, the face under it is blue. */
    private fun show(): Bitmap {
        val file = File(folder.root, "full.png")
        val art = Bitmap.createBitmap(256, 144, Bitmap.Config.ARGB_8888)
        art.eraseColor(android.graphics.Color.BLUE)
        Canvas(art).drawRect(0f, 0f, 256f, 36f, Paint().apply { color = android.graphics.Color.RED })
        file.outputStream().use { art.compress(Bitmap.CompressFormat.PNG, 100, it) }
        compose.setContent {
            AppTheme(isDarkTheme = true) {
                background = AppTheme.color.background.toArgb()
                Box(Modifier.background(AppTheme.color.background)) { HeroBanner("", artUrl = file.toURI().toString(), description = null, collapse = { 0f }, onBack = {}) }
            }
        }
        compose.waitUntil(10_000) { picture().let { it.getPixel(it.width * 3 / 4, 30) } != background }
        return picture()
    }

    private fun picture() = compose.onRoot().captureToImage().asAndroidBitmap().copy(Bitmap.Config.ARGB_8888, false)

    @Test
    @Config(qualifiers = "w768dp-h1024dp-mdpi")
    fun `a wide screen shows the face and no edges of the art`() {
        val banner = show()
        val face = Color(banner.getPixel(banner.width - 200, 90))
        assertTrue("$face is not the face", face.blue > .5f && face.red < .3f)
        assertEquals("the left edge", background, banner.getPixel(banner.width - 455, 30))
        listOf(banner.width - 448, banner.width - 1).forEach { x ->
            val edge = Color(banner.getPixel(x, 30))
            assertEquals("the edge at $x", Color(background).red, edge.red, .04f)
        }
    }

    private fun assertReachesTheEdge() {
        val banner = show()
        assertTrue(Color(banner.getPixel(banner.width - 1, 30)).red > .5f)
    }

    @Test
    @Config(qualifiers = "w390dp-h763dp-mdpi")
    fun `on a phone the art fills the banner to its right edge`() = assertReachesTheEdge()

    @Test
    @Config(qualifiers = "w448dp-h956dp-mdpi")
    fun `on the largest phones too`() = assertReachesTheEdge()
}
