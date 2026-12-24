package n7.ad2.games.internal.games.invoker

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import javax.inject.Inject
import n7.ad2.android.findDependencies
import n7.ad2.core.ui.content
import n7.ad2.games.api.GamesFactory
import n7.ad2.games.api.Invoker
import n7.ad2.games.internal.di.DaggerGamesComponent
import n7.ad2.games.room.GameMode
import n7.ad2.ktx.viewModel

internal class InvokerFragment : Fragment() {

    companion object {
        private const val ARG_MODE = "mode"

        fun getInstance(mode: GameMode = GameMode.SOLO) = InvokerFragment().apply { arguments = bundleOf(ARG_MODE to mode.name) }
    }

    @Inject lateinit var gamesFactory: GamesFactory

    private val viewModel: InvokerViewModel by viewModel {
        gamesFactory.invoker(GameMode.valueOf(requireArguments().getString(ARG_MODE, GameMode.SOLO.name)))
    }

    override fun onAttach(context: Context) {
        super.onAttach(context)
        DaggerGamesComponent.factory().create(findDependencies()).inject(this)
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View = content {
        Invoker(viewModel, onExit = { parentFragmentManager.popBackStack() })
    }
}
