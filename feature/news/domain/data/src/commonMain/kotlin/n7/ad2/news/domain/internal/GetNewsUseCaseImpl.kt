package n7.ad2.news.domain.internal

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import n7.ad2.items.domain.model.News
import n7.ad2.items.domain.usecase.GetNewsUseCase

internal class GetNewsUseCaseImpl(private val loader: NewsLoader, private val io: CoroutineDispatcher) : GetNewsUseCase {

    override suspend operator fun invoke(page: Int): Flow<List<News>> = flow {
        emit(loader.page(loader.posts(page), page))
    }.flowOn(io)
}
