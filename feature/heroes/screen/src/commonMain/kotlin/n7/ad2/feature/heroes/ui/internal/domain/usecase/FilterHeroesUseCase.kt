package n7.ad2.feature.heroes.ui.internal.domain.usecase

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import n7.ad2.feature.heroes.ui.internal.domain.vo.VOHero

internal class FilterHeroesUseCase(private val io: CoroutineDispatcher) {

    /**
     * Оставляет героев, чьё имя содержит [filter], и заголовки только тех атрибутов, в которых кто-то нашёлся.
     * Дефисы, пробелы и апострофы не важны: "antimage" находит Anti-Mage
     */
    suspend operator fun invoke(list: List<VOHero>, filter: String): List<VOHero> = withContext(io) {
        if (filter.isBlank()) return@withContext list
        val query = filter.letters()
        buildList {
            var header: VOHero.Header? = null
            list.forEach { hero ->
                when (hero) {
                    is VOHero.Header -> header = hero
                    is VOHero.Body -> if (query in hero.name.letters()) {
                        header?.let(::add)
                        header = null
                        add(hero)
                    }
                }
            }
        }
    }
}

private fun String.letters() = lowercase().filter(Char::isLetterOrDigit)
