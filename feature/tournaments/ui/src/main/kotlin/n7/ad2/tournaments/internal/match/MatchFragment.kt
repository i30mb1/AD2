package n7.ad2.tournaments.internal.match

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import n7.ad2.android.findDependencies
import n7.ad2.core.ui.content
import n7.ad2.ktx.lazyUnsafe
import n7.ad2.ktx.viewModel
import n7.ad2.tournaments.api.MatchPage
import n7.ad2.tournaments.api.TournamentsDependencies
import n7.ad2.tournaments.api.matchViewModel
import n7.ad2.tournaments.domain.TournamentsData
import n7.ad2.tournaments.domain.httpGet

internal class MatchFragment : Fragment() {

    companion object {
        private const val URL = "URL"
        fun newInstance(url: String) = MatchFragment().apply { arguments = bundleOf(URL to url) }
    }

    private val url by lazyUnsafe { requireArguments().getString(URL)!! }
    private val dependencies: TournamentsDependencies by lazyUnsafe { findDependencies() }
    private val viewModel: MatchViewModel by viewModel {
        val data = TournamentsData(::httpGet, dependencies.dispatchersProvider.IO)
        // its own copy: the view model lives longer than the fragment
        val url = url
        matchViewModel { data.loadMatch(url) }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View = content {
        MatchPage(viewModel, onBack = { requireActivity().onBackPressedDispatcher.onBackPressed() }, onChannel = ::openChannel)
    }

    private fun openChannel(channel: String) = startActivity(dependencies.navigator.streamApi.getStreamIntent(requireContext(), channel))
}
