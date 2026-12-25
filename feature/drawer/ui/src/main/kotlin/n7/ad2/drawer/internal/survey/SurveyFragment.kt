package n7.ad2.drawer.internal.survey

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.getValue
import androidx.fragment.app.Fragment
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import javax.inject.Inject
import n7.ad2.android.findDependencies
import n7.ad2.core.ui.content
import n7.ad2.drawer.internal.di.DaggerDrawerComponent
import n7.ad2.ktx.viewModel

internal class SurveyFragment : Fragment() {

    @Inject lateinit var viewModelFactory: SurveyViewModel.Factory

    private val viewModel: SurveyViewModel by viewModel { viewModelFactory.create() }

    override fun onAttach(context: Context) {
        super.onAttach(context)
        DaggerDrawerComponent.factory().create(findDependencies()).inject(this)
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View = content {
        val state by viewModel.state.collectAsStateWithLifecycle()
        SurveyPage(state, viewModel::onVote, viewModel::onIdea, onBack = parentFragmentManager::popBackStack)
    }
}
