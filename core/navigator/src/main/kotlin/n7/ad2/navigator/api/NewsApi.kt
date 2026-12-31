package n7.ad2.navigator.api

import androidx.fragment.app.Fragment

interface NewsApi {

    fun getFragment(): Class<out Fragment>

    /**
     * What has changed in the patch [version], "7.42a".
     *
     * @param heroName the hero the page opens at
     * @param itemName the item the page opens at, by its key in the assets
     */
    fun getPatchFragment(version: String, heroName: String? = null, itemName: String? = null): Fragment
}
