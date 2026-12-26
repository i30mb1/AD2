package n7.ad2.core.ui

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertTrue
import okio.FileSystem
import okio.SYSTEM
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.Color
import org.jetbrains.skia.Image
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import platform.posix.usleep

@OptIn(ExperimentalComposeUiApi::class)
class PictureTest {

    /** Black and white stripes of one pixel: a picture that was kept smaller than it is shown is grey. */
    private fun stripes(): String {
        val bitmap = Bitmap().apply { allocN32Pixels(SIDE, SIDE) }
        val canvas = Canvas(bitmap)
        repeat(SIDE) { x -> canvas.drawRect(Rect.makeXYWH(x.toFloat(), 0f, 1f, SIDE.toFloat()), Paint().apply { color = if (x % 2 == 0) Color.WHITE else Color.BLACK }) }
        val file = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "stripes.png"
        FileSystem.SYSTEM.write(file) { write(checkNotNull(Image.makeFromBitmap(bitmap).encodeToData()).bytes) }
        return "file://$file"
    }

    @Test
    fun `a picture is sharp after its place has grown`() {
        val source = stripes()
        var side by mutableStateOf(40.dp)
        val scene = ImageComposeScene(SIDE, SIDE, Density(1f)) { Picture(source, contentDescription = null, modifier = Modifier.size(side)) }

        assertTrue(scene.waitsFor { light(it, 0) != light(it, SIDE - 1) }, "it is not shown at all")
        // the phone is turned on its side
        side = SIDE.dp
        assertTrue(scene.waitsFor { light(it, 200) > 200 && light(it, 201) < 50 }, "the stripes are not seen")
        scene.close()
    }

    private fun light(image: Bitmap, x: Int) = Color.getR(image.getColor(x, 20))

    private fun ImageComposeScene.waitsFor(condition: (Bitmap) -> Boolean): Boolean {
        repeat(100) { frame ->
            if (condition(Bitmap.makeFromImage(render(frame * 16_000_000L)))) return true
            usleep(20_000u)
        }
        return false
    }
}

private const val SIDE = 400
