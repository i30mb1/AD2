package n7.ad2.games.internal.games.guess

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import javax.inject.Inject
import n7.ad2.android.findDependencies
import n7.ad2.core.ui.content
import n7.ad2.games.api.GamesFactory
import n7.ad2.games.api.Guess
import n7.ad2.games.internal.di.DaggerGamesComponent
import n7.ad2.games.internal.games.shareResult
import n7.ad2.ktx.viewModel

/** Only alone: there is no mode to open it with */
internal class GuessFragment : Fragment() {

    @Inject lateinit var gamesFactory: GamesFactory

    private val viewModel: GuessViewModel by viewModel { gamesFactory.guess() }

    override fun onAttach(context: Context) {
        super.onAttach(context)
        DaggerGamesComponent.factory().create(findDependencies()).inject(this)
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View = content {
        Guess(viewModel, onExit = { parentFragmentManager.popBackStack() }, onShare = ::shareResult)
    }
}
