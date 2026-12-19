package n7.ad2.navigator.api

import androidx.fragment.app.Fragment

interface CompanionApi {
    /** "My match": the phone as a second screen while Dota runs on the computer. */
    fun getFragment(): Fragment
}
