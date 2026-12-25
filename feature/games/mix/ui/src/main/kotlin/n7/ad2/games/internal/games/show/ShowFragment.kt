package n7.ad2.games.internal.games.show

import android.content.Context
import android.content.Intent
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
import n7.ad2.games.api.Show
import n7.ad2.games.internal.di.DaggerGamesComponent
import n7.ad2.games.room.GameMode
import n7.ad2.ktx.viewModel

internal class ShowFragment : Fragment() {

    companion object {
        private const val ARG_MODE = "mode"
        private const val ARG_DAILY = "daily"

        fun getInstance(mode: GameMode = GameMode.SOLO, daily: Boolean = false) = ShowFragment().apply { arguments = bundleOf(ARG_MODE to mode.name, ARG_DAILY to daily) }
    }

    @Inject lateinit var gamesFactory: GamesFactory

    private val viewModel: ShowViewModel by viewModel {
        gamesFactory.show(GameMode.valueOf(requireArguments().getString(ARG_MODE, GameMode.SOLO.name)), requireArguments().getBoolean(ARG_DAILY))
    }

    override fun onAttach(context: Context) {
        super.onAttach(context)
        DaggerGamesComponent.factory().create(findDependencies()).inject(this)
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View = content {
        Show(viewModel, onExit = { parentFragmentManager.popBackStack() }, onShare = ::share, online = gamesFactory.isOnline)
    }

    private fun share(text: String) {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        startActivity(Intent.createChooser(send, null))
    }
}
