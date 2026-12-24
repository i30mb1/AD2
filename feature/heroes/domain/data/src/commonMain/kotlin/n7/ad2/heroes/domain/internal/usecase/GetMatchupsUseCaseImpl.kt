package n7.ad2.heroes.domain.internal.usecase

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import n7.ad2.heroes.domain.internal.data.parseMatchups
import n7.ad2.heroes.domain.model.Matchups
import n7.ad2.heroes.domain.usecase.GetMatchupsUseCase

internal class GetMatchupsUseCaseImpl(private val readAsset: (path: String) -> String, private val io: CoroutineDispatcher) : GetMatchupsUseCase {

    private val file by lazy { parseMatchups(readAsset("matchups.json")) }

    override suspend fun invoke(heroName: String): Matchups? = withContext(io) { file.of(heroName) }
}
