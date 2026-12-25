package n7.ad2.sections.internal

import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner

/** The view models of every section and page. They live until the page is closed, not until the window is gone. */
internal class PageStores {

    private class Owner : ViewModelStoreOwner {
        override val viewModelStore = ViewModelStore()
    }

    private val owners = mutableMapOf<Place, Owner>()

    fun of(place: Place): ViewModelStoreOwner = owners.getOrPut(place, ::Owner)

    /** The section stays in the menu, its view models begin anew when it is shown again. */
    fun reset(section: Section) {
        owners.remove(section)?.viewModelStore?.clear()
    }

    /** @return the pages that are not in [route] any more */
    fun clearClosed(route: Route): List<Place> {
        val closed = owners.keys - Section.entries.toSet() - route.pages.toSet()
        closed.forEach { page -> owners.remove(page)?.viewModelStore?.clear() }
        return closed.toList()
    }
}
