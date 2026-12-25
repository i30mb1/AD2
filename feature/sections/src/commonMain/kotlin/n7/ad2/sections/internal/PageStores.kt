package n7.ad2.sections.internal

import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner

/** The view models of every page. They live until the page is closed, not until the window is gone. */
internal class PageStores {

    private class Owner : ViewModelStoreOwner {
        override val viewModelStore = ViewModelStore()
    }

    private val owners = mutableMapOf<Page, Owner>()

    fun of(page: Page): ViewModelStoreOwner = owners.getOrPut(page, ::Owner)

    /** The page stays where it is, its view models begin anew when it is shown again. */
    fun reset(page: Page) {
        owners.remove(page)?.viewModelStore?.clear()
    }

    /** @return the pages that are not in [route] any more */
    fun clearClosed(route: Route): List<Page> {
        val opened = Section.entries.flatMap(route::pages)
        val closed = owners.keys - opened.toSet()
        closed.forEach { page -> owners.remove(page)?.viewModelStore?.clear() }
        return closed.toList()
    }
}
