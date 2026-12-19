package n7.ad2.companion.api

import androidx.fragment.app.Fragment
import n7.ad2.companion.internal.CompanionFragment
import n7.ad2.navigator.api.CompanionApi

class CompanionProvider : CompanionApi {
    override fun getFragment(): Fragment = CompanionFragment()
}
