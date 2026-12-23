import com.google.common.truth.Truth
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import n7.ad2.coroutines.DispatchersProvider
import n7.ad2.games.internal.games.mid.GetMidHeroesUseCase
import n7.ad2.games.internal.games.mid.flightMs
import n7.ad2.heroes.domain.model.AttackType
import n7.ad2.heroes.domain.model.Hero
import n7.ad2.heroes.domain.model.HeroDescription
import n7.ad2.heroes.domain.model.HeroStats
import n7.ad2.heroes.domain.usecase.GetHeroByNameUseCase
import n7.ad2.heroes.domain.usecase.GetHeroDescriptionUseCase
import org.junit.Test

internal class MidHeroesTest {

    private val getHero = object : GetHeroByNameUseCase {
        override suspend fun invoke(name: String) = Hero(name, avatarUrl = "", viewedByUser = false, mainAttr = "agility")
    }

    // the game gives a projectile speed to melee heroes too: 900 to Juggernaut since December 2026
    private val getDescription = object : GetHeroDescriptionUseCase {
        override fun invoke(name: String): Flow<HeroDescription> = flowOf(
            HeroDescription(
                attackType = if (name == "Juggernaut") AttackType.MELEE else AttackType.RANGED,
                stats = HeroStats(projectileSpeed = 900.0),
            ),
        )
    }

    @Test
    fun `a melee hero hits without a projectile whatever speed the game data gives, a ranged one keeps his`() = runBlocking {
        val heroes = GetMidHeroesUseCase(getHero, getDescription, DispatchersProvider())().associateBy { it.key }

        Truth.assertThat(heroes.getValue("Juggernaut").projectileSpeed).isEqualTo(0)
        Truth.assertThat(heroes.getValue("Juggernaut").flightMs(150f)).isEqualTo(0)
        Truth.assertThat(heroes.getValue("Sniper").projectileSpeed).isEqualTo(900)
    }
}
