package n7.ad2.news.domain.internal

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import n7.ad2.items.domain.model.News
import n7.ad2.items.domain.usecase.GetNewsUseCase

internal class GetNewsUseCaseImpl(private val loader: NewsLoader, private val io: CoroutineDispatcher, private val log: (text: String) -> Unit) : GetNewsUseCase {

    override suspend operator fun invoke(page: Int): Flow<List<News>> = flow {
        emit(loader.page(loader.posts(page), page))
    }.catch {
        log("could not load news page $page: ${it.message}")
        emit(emptyList())
    }.flowOn(io)
}
