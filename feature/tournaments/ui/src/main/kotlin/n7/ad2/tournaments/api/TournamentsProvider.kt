package n7.ad2.tournaments.api

import androidx.fragment.app.Fragment
import kotlinx.coroutines.Dispatchers
import n7.ad2.navigator.api.TournamentsApi
import n7.ad2.tournaments.domain.TournamentsData
import n7.ad2.tournaments.domain.httpGet
import n7.ad2.tournaments.internal.TournamentsFragment

class TournamentsProvider : TournamentsApi {

    override fun getFragment(): Class<out Fragment> = TournamentsFragment::class.java

    override suspend fun getLiveMatchesCount(): Int = TournamentsData(::httpGet, Dispatchers.IO).countLiveMatches()
}
