package n7.ad2.tournaments.internal.match

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.collectAsState
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import javax.inject.Inject
import kotlinx.coroutines.launch
import n7.ad2.android.findDependencies
import n7.ad2.core.ui.content
import n7.ad2.ktx.lazyUnsafe
import n7.ad2.ktx.viewModel
import n7.ad2.navigator.Navigator
import n7.ad2.tournaments.internal.di.DaggerTournamentsComponent

internal class MatchFragment : Fragment() {

    companion object {
        private const val URL = "URL"
        fun newInstance(url: String) = MatchFragment().apply { arguments = bundleOf(URL to url) }
    }

    @Inject lateinit var matchViewModelFactory: MatchViewModel.Factory

    @Inject lateinit var navigator: Navigator

    private val url by lazyUnsafe { requireArguments().getString(URL)!! }
    private val viewModel: MatchViewModel by viewModel { matchViewModelFactory.create(url) }

    override fun onAttach(context: Context) {
        super.onAttach(context)
        DaggerTournamentsComponent.factory().create(findDependencies()).inject(this)
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View = content {
        val state = viewModel.state.collectAsState().value
        MatchScreen(state, onBackClicked = { requireActivity().onBackPressedDispatcher.onBackPressed() }, viewModel::load, ::onWatchClicked)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) { viewModel.keepFresh() }
        }
    }

    private fun onWatchClicked(details: MatchDetails) {
        val channel = details.twitchChannel
        val intent = when {
            channel != null -> navigator.streamApi.getStreamIntent(requireContext(), channel)
            else -> Intent(Intent.ACTION_VIEW, Uri.parse(details.streamUrl))
        }
        startActivity(intent)
    }
}
