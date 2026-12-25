package n7.ad2.tournaments.api

import n7.ad2.coroutines.DispatchersProvider
import n7.ad2.dagger.Dependencies
import n7.ad2.navigator.Navigator

interface TournamentsDependencies : Dependencies {
    val dispatchersProvider: DispatchersProvider
    val navigator: Navigator
}
