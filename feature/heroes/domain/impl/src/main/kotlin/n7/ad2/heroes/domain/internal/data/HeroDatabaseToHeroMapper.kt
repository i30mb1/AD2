package n7.ad2.heroes.domain.internal.data

import n7.ad2.heroes.domain.internal.data.db.HeroDatabase
import n7.ad2.heroes.domain.model.Hero

internal object HeroDatabaseToHeroMapper : (HeroDatabase) -> Hero {

    override operator fun invoke(from: HeroDatabase) = Hero(
        from.name,
        heroArtUrl(from.name),
        from.viewedByUser,
        from.mainAttr,
    )
}
