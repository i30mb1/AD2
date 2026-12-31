package n7.ad2

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.io.File

/**
 * The profile in the repository is a file with names of classes: after a rename or a move it goes on being packed, but no longer helps.
 * If a test falls, take the profile again: `./gradlew :app:generateReleaseBaselineProfile`
 */
class BaselineProfileTest {

    private val folder = File("src/release/generated/baselineProfiles")
    private val start = listOf(
        "n7.ad2.ui.MyApplication",
        "n7.ad2.ui.MainActivity",
        "n7.ad2.drawer.internal.DrawerFragment",
        "n7.ad2.drawer.menu.DrawerMenuKt",
        "n7.ad2.feature.heroes.ui.internal.HeroesFragment",
        "n7.ad2.feature.heroes.ui.internal.HeroesScreenKt",
    )
    private val pages = listOf(
        "n7.ad2.hero.page.internal.pager.HeroPageFragment",
        "n7.ad2.hero.page.internal.pager.HeroPageScreenKt",
        "n7.ad2.items.internal.ItemsFragment",
        "n7.ad2.items.internal.ItemsScreenKt",
        "n7.ad2.itempage.internal.ItemInfoFragment",
        "n7.ad2.itempage.internal.compose.ItemPageScreenKt",
        "n7.ad2.news.ui.internal.screen.news.NewsFragment",
        "n7.ad2.news.internal.compose.NewsScreenKt",
    )

    @Test
    fun `the start of the app is in both profiles`() {
        assertThat(classesOf("startup-prof.txt")).containsAtLeastElementsIn(start.map(::existing))
        assertThat(classesOf("baseline-prof.txt")).containsAtLeastElementsIn(start.map(::existing))
    }

    @Test
    fun `the pages people open most are in the baseline profile`() {
        assertThat(classesOf("baseline-prof.txt")).containsAtLeastElementsIn(pages.map(::existing))
    }

    /** A line is "HSPLn7/ad2/ui/MainActivity;->onCreate(Landroid/os/Bundle;)V" for a method and "Ln7/ad2/ui/MainActivity;" for a class. */
    private fun classesOf(name: String): Set<String> = File(folder, name).readLines()
        .map { line -> line.substringAfter('L').substringBefore(';').replace('/', '.') }
        .toSet()

    private fun existing(name: String): String = Class.forName(name, false, javaClass.classLoader).name
}
