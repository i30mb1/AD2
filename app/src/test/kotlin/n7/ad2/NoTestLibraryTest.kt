package n7.ad2

import org.junit.Assert.assertThrows
import org.junit.Test

/**
 * kotlinx-coroutines-test registers its own Main dispatcher, so an app that carries it starts through the wrapper of the tests.
 * The tests of this module do not ask for the library, here it can only come from the code of the app.
 */
class NoTestLibraryTest {

    @Test
    fun `the app does not carry the test library of coroutines`() {
        assertThrows(ClassNotFoundException::class.java) { Class.forName("kotlinx.coroutines.test.TestDispatcher", false, javaClass.classLoader) }
    }
}
