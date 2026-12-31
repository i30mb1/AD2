package n7.ad2.navigator.api

import androidx.fragment.app.Fragment

interface HeroesApi {

    fun getFragment(): Class<out Fragment>

    /** Whom to pick against the enemies of a match. */
    fun getDraftFragment(): Fragment
}
