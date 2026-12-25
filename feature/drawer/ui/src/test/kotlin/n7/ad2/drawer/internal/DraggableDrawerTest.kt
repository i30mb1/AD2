package n7.ad2.drawer.internal

import android.app.Application
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import n7.ad2.feature.drawer.ui.R
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
internal class DraggableDrawerTest {

    private val context = ContextThemeWrapper(ApplicationProvider.getApplicationContext<Application>(), com.google.android.material.R.style.Theme_MaterialComponents)
    private val drawer = LayoutInflater.from(context).inflate(R.layout.fragment_drawer, null) as DraggableDrawer
    private val gear = drawer.findViewById<View>(R.id.iv_settings)
    private var gearTouches = 0

    @Before
    fun setUp() {
        // the menu composes only in a window
        listOf(R.id.compose_background, R.id.compose_menu).forEach { drawer.removeView(drawer.findViewById(it)) }
        gear.setOnTouchListener { _, _ ->
            gearTouches++
            true
        }
        drawer.measure(View.MeasureSpec.makeMeasureSpec(WIDTH, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(HEIGHT, View.MeasureSpec.EXACTLY))
        drawer.layout(0, 0, WIDTH, HEIGHT)
    }

    private fun touch(action: Int, x: Float, y: Float) {
        val event = MotionEvent.obtain(0, 0, action, x, y, 0)
        drawer.dispatchTouchEvent(event)
        event.recycle()
    }

    private fun tapGear() {
        touch(MotionEvent.ACTION_DOWN, gear.x + gear.width / 2, gear.y + gear.height / 2)
        touch(MotionEvent.ACTION_UP, gear.x + gear.width / 2, gear.y + gear.height / 2)
    }

    @Test
    fun `the gear of the menu takes a tap`() {
        tapGear()
        assertThat(gearTouches).isGreaterThan(0)
    }

    @Test
    fun `an empty place of the opened screen can be dragged and does not let taps through to the gear`() {
        touch(MotionEvent.ACTION_DOWN, WIDTH - 10f, HEIGHT / 2f)
        for (x in WIDTH - 10 downTo 0 step 20) touch(MotionEvent.ACTION_MOVE, x.toFloat(), HEIGHT / 2f)
        touch(MotionEvent.ACTION_UP, 0f, HEIGHT / 2f)
        assertThat(drawer.isOpen).isTrue()
        tapGear()
        assertThat(gearTouches).isEqualTo(0)
    }

    private companion object {
        const val WIDTH = 480
        const val HEIGHT = 900
    }
}
