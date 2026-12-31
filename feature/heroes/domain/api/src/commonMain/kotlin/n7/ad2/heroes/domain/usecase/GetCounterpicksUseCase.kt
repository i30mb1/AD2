package n7.ad2.heroes.domain.usecase

import n7.ad2.heroes.domain.model.Counterpicks

interface GetCounterpicksUseCase {
    /** Only the heroes that win more often against all of [enemies] together than the strength of the heroes suggests. A pair with too few games says nothing. */
    suspend operator fun invoke(enemies: List<String>): Counterpicks
}
