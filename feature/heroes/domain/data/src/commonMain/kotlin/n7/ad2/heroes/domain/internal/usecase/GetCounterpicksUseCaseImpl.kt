package n7.ad2.heroes.domain.internal.usecase

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import n7.ad2.heroes.domain.internal.data.parsePairs
import n7.ad2.heroes.domain.model.Counterpicks
import n7.ad2.heroes.domain.usecase.GetCounterpicksUseCase

internal class GetCounterpicksUseCaseImpl(private val readAsset: (path: String) -> String, private val io: CoroutineDispatcher) : GetCounterpicksUseCase {

    private val file by lazy { parsePairs(readAsset("pairs.json")) }

    override suspend fun invoke(enemies: List<String>): Counterpicks = withContext(io) { file.against(enemies) }
}
