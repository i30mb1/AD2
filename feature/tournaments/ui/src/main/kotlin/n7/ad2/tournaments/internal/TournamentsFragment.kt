package n7.ad2.tournaments.internal

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import n7.ad2.android.DrawerPercentListener
import n7.ad2.android.findDependencies
import n7.ad2.android.getMainFragmentNavigator
import n7.ad2.android.rememberDrawerPercent
import n7.ad2.core.ui.content
import n7.ad2.ktx.lazyUnsafe
import n7.ad2.ktx.viewModel
import n7.ad2.tournaments.api.MatchesPage
import n7.ad2.tournaments.api.TournamentsDependencies
import n7.ad2.tournaments.api.tournamentsViewModel
import n7.ad2.tournaments.domain.TournamentsData
import n7.ad2.tournaments.domain.httpGet
import n7.ad2.tournaments.internal.match.MatchFragment

class TournamentsFragment : Fragment() {

    private val dependencies: TournamentsDependencies by lazyUnsafe { findDependencies() }
    private val viewModel: TournamentsViewModel by viewModel {
        tournamentsViewModel(TournamentsData(::httpGet, dependencies.dispatchersProvider.IO)::loadMatches)
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View = content {
        val openPart = rememberDrawerPercent(parentFragment as? DrawerPercentListener)
        MatchesPage(viewModel, ::onMatchClicked, openPart = { openPart.value })
    }

    private fun onMatchClicked(url: String) {
        getMainFragmentNavigator?.setMainFragment(MatchFragment.newInstance(url)) {
            addToBackStack(null)
        }
    }
}
