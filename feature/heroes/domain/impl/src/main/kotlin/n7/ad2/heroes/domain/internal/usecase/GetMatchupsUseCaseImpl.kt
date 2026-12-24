package n7.ad2.heroes.domain.internal.usecase

import android.app.Application
import kotlinx.coroutines.withContext
import n7.ad2.coroutines.DispatchersProvider
import n7.ad2.heroes.domain.internal.data.parseMatchups
import n7.ad2.heroes.domain.model.Matchups
import n7.ad2.heroes.domain.usecase.GetMatchupsUseCase

internal class GetMatchupsUseCaseImpl(private val application: Application, private val dispatcher: DispatchersProvider) : GetMatchupsUseCase {

    private val file by lazy { parseMatchups(application.assets.open("matchups.json").bufferedReader().use { it.readText() }) }

    override suspend fun invoke(heroName: String): Matchups? = withContext(dispatcher.IO) { file.of(heroName) }
}
