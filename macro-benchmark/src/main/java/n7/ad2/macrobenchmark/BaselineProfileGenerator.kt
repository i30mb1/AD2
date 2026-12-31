package n7.ad2.macrobenchmark

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Walks through what people open most. A page that did not open fails the test: a profile without it would look fine and help less.
 *
 * The emulator speaks English, so the pages are found by the English texts. Nothing here waits for the network: with it the profile
 * would depend on whose computer it is taken on. So the news are opened, but their feed is not scrolled.
 */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {

    @get:Rule
    val rule = BaselineProfileRule()

    /** Only the start goes into the startup profile: the first dex has room for little more. */
    @Test
    fun start() = rule.collect(packageName = targetPackage, includeInStartupProfile = true) {
        startApp()
    }

    @Test
    fun pages() = rule.collect(packageName = targetPackage) {
        startApp()
        openPage(card = "Axe", sign = By.text("Guides"))
        scrollPage()
        goBack()
        openWide()
        scrollPage()
        goBack()

        openSection("Items")
        openPage(card = "Clarity", sign = By.text("PROPERTIES"))
        scrollPage()
        goBack()
        scrollPage()

        openSection("News")
        find(By.text("Press"))
    }

    private fun MacrobenchmarkScope.startApp() {
        pressHome()
        startActivityAndWait()
        find(By.text("Axe"))
    }

    private fun MacrobenchmarkScope.openSection(title: String) {
        find(By.text(title)).click()
        device.waitForIdle()
    }

    private fun MacrobenchmarkScope.openPage(card: String, sign: BySelector) {
        find(By.text(card)).click()
        find(sign)
    }

    /** The section lies beside the menu, a swipe puts it over the whole screen. */
    private fun MacrobenchmarkScope.openWide() {
        val y = device.displayHeight / 2
        device.swipe(device.displayWidth * 9 / 10, y, device.displayWidth / 10, y, SWIPE_STEPS)
        device.waitForIdle()
    }

    private fun MacrobenchmarkScope.goBack() {
        device.pressBack()
        device.waitForIdle()
    }

    private fun MacrobenchmarkScope.scrollPage() {
        val page = find(By.scrollable(true))
        page.setGestureMargin(device.displayWidth / 5)
        page.fling(Direction.DOWN)
        device.waitForIdle()
    }

    private fun MacrobenchmarkScope.find(selector: BySelector): UiObject2 = checkNotNull(device.wait(Until.findObject(selector), TIMEOUT)) { "not on the screen: $selector" }
}

private const val TIMEOUT = 15_000L
private const val SWIPE_STEPS = 20
