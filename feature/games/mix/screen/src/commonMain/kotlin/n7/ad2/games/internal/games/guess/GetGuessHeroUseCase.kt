package n7.ad2.games.internal.games.guess

import kotlin.math.roundToInt
import kotlinx.coroutines.flow.first
import n7.ad2.heroes.domain.model.Hero
import n7.ad2.heroes.domain.usecase.GetHeroDescriptionUseCase

/** Read one by one as they are named: the files of all the heroes are too many for a start. */
internal class GetGuessHeroUseCase(private val getHeroDescription: GetHeroDescriptionUseCase) {

    suspend operator fun invoke(hero: Hero): GuessHero {
        val description = getHeroDescription(hero.name).first()
        return GuessHero(
            name = hero.name,
            imageUrl = hero.avatarUrl,
            attribute = description.primaryAttribute,
            attackType = description.attackType,
            complexity = description.complexity,
            roles = description.roles.map { it.role }.toSet(),
            attackRange = description.stats.attackRange.roundToInt(),
        )
    }
}
