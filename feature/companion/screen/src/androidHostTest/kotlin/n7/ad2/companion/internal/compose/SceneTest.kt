package n7.ad2.companion.internal.compose

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import n7.ad2.companion.engine.HeroArt
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
internal class SceneTest {

    @get:Rule val compose = createComposeRule()

    @Test
    fun `a hero whose picture has not come yet is not drawn`() {
        val notLoaded = object : Painter() {
            override val intrinsicSize = Size.Unspecified
            override fun DrawScope.onDraw() = error("there is nothing to draw")
        }
        compose.setContent {
            Scene(Mood.entries.first(), Placement(DpOffset(200.dp, 200.dp), 300.dp, 200.dp..300.dp, 0.dp..50.dp), Figure(notLoaded, HeroArt(.5f, .2f, .12f)))
        }
        assertThat(compose.onRoot().captureToImage().width).isGreaterThan(0)
    }
}
