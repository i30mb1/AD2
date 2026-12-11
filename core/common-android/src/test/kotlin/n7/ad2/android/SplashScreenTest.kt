package n7.ad2.android

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The splash is taken off by the menu screen. A page opened over it (a hero, an item, a match) destroys the view of
 * the menu, so after a rotation nobody took the splash off: the screen stayed black until "the app is not responding".
 */
class SplashScreenTest {

    @Test
    fun `a fresh start waits behind the splash for the menu`() {
        assertTrue(SplashScreen.waitsForMenu(isRestored = false))
    }

    @Test
    fun `an activity restored after a rotation does not wait - the menu may not be on the screen to take the splash off`() {
        assertFalse(SplashScreen.waitsForMenu(isRestored = true))
    }
}
