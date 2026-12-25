package n7.ad2.streams.internal

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.compose.ReportDrawnWhen
import androidx.compose.runtime.getValue
import androidx.fragment.app.Fragment
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import n7.ad2.android.DrawerPercentListener
import n7.ad2.android.findDependencies
import n7.ad2.android.rememberDrawerPercent
import n7.ad2.core.ui.content
import n7.ad2.ktx.viewModel
import n7.ad2.streams.api.StreamsDependencies
import n7.ad2.streams.api.StreamsList
import n7.ad2.streams.api.streams

internal class StreamsFragment : Fragment() {

    private val viewModel: StreamsViewModel by viewModel { findDependencies<StreamsDependencies>().streams().listViewModel() }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View = content {
        val openPart = rememberDrawerPercent(parentFragment as? DrawerPercentListener)
        val hasStreams by viewModel.hasStreams.collectAsStateWithLifecycle(false)
        StreamsList(viewModel, onStream = { login -> startActivity(StreamActivity.newInstance(requireContext(), login)) }, openPart = { openPart.value })
        ReportDrawnWhen { hasStreams }
    }
}
