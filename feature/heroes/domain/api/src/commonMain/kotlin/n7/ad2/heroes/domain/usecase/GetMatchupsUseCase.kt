package n7.ad2.heroes.domain.usecase

import n7.ad2.heroes.domain.model.Matchups

interface GetMatchupsUseCase {
    /** Null for a hero that is newer than the numbers in the app. */
    suspend operator fun invoke(heroName: String): Matchups?
}
