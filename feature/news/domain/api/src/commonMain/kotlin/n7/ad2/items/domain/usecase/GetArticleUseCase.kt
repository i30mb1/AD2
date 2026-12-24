package n7.ad2.items.domain.usecase

import kotlinx.coroutines.flow.Flow
import n7.ad2.items.domain.model.Article

interface GetArticleUseCase {
    /** @param url the address of the post, see [n7.ad2.items.domain.model.News.articleUrl] */
    operator fun invoke(url: String): Flow<Article>
}
