package n7.ad2.heroes.domain.internal.usecase

import n7.ad2.heroes.domain.internal.data.heroArtUrl
import n7.ad2.heroes.domain.model.Hero
import n7.ad2.heroes.domain.usecase.GetHeroByNameUseCase

internal class GetHeroByNameUseCaseImpl : GetHeroByNameUseCase {

    override suspend fun invoke(name: String): Hero {
        return Hero(
            name = name,
            avatarUrl = heroArtUrl(name),
            viewedByUser = false,
            mainAttr = "",
        )
    }
}
