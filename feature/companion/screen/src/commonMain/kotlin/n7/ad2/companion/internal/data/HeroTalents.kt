package n7.ad2.companion.internal.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import n7.ad2.companion.engine.Skill

/** What the talents of a hero give, in the words of the hero page. */
@Serializable
internal class HeroTalents(private val talents: List<Row> = emptyList()) {

    @Serializable
    class Row(val level: Int, val left: String? = null, val right: String? = null)

    /** @return null when the side is not known */
    fun text(talent: Skill.Talent): String? = talents.firstOrNull { it.level == talent.level }?.run {
        when (talent.side) {
            Skill.Side.LEFT -> left
            Skill.Side.RIGHT -> right
            null -> null
        }
    }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        /** @param description the file of the hero from the assets */
        fun parse(description: String): HeroTalents = json.decodeFromString(description)
    }
}
