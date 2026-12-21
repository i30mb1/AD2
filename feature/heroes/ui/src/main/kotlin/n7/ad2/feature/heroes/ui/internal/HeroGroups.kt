package n7.ad2.feature.heroes.ui.internal

import n7.ad2.feature.heroes.ui.internal.domain.vo.VOHero
import n7.ad2.heroes.domain.model.HeroAttribute

internal data class HeroGroup(val attribute: HeroAttribute, val heroes: List<VOHero.Body>)

/** The flat list of headers and heroes as groups, a header without heroes is dropped. */
internal fun heroGroups(heroes: List<VOHero>): List<HeroGroup> {
    val groups = mutableListOf<HeroGroup>()
    var attribute: HeroAttribute? = null
    var bodies = mutableListOf<VOHero.Body>()
    fun close() {
        attribute?.let { if (bodies.isNotEmpty()) groups += HeroGroup(it, bodies) }
        bodies = mutableListOf()
    }
    heroes.forEach { hero ->
        when (hero) {
            is VOHero.Header -> {
                close()
                attribute = hero.attribute
            }

            is VOHero.Body -> bodies += hero
        }
    }
    close()
    return groups
}

/** The group of the [picked] attribute alone; all of them when nothing is picked or a search left nothing of the picked one. */
internal fun shownGroups(groups: List<HeroGroup>, picked: HeroAttribute?): List<HeroGroup> = groups.filter { it.attribute == picked }.ifEmpty { groups }
