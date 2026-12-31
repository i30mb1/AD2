package n7.ad2.companion.api

import n7.ad2.dagger.Dependencies
import n7.ad2.navigator.Navigator

interface CompanionDependencies : Dependencies {
    val navigator: Navigator
}
