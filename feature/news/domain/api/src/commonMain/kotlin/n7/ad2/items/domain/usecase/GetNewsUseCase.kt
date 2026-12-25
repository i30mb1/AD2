package n7.ad2.items.domain.usecase

import kotlinx.coroutines.flow.Flow
import n7.ad2.items.domain.model.News

/** Fails when a page could not be loaded: an empty one is after the last. */
interface GetNewsUseCase {
    suspend operator fun invoke(page: Int): Flow<List<News>>
}
