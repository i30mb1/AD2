package n7.ad2.heroes.domain.internal.data

import kotlinx.serialization.json.Json
import n7.ad2.heroes.domain.internal.data.model.HeroDescriptionJson
import n7.ad2.heroes.domain.internal.usecase.toHeroDescription
import n7.ad2.heroes.domain.model.HeroDescription
import n7.ad2.heroes.domain.model.WikiBlock
import org.junit.Assert.assertEquals
import org.junit.Test

/** The editor panel of core/parser writes into "verified" the paths of texts a person checked. */
class HeroDescriptionMapperTest {

    private fun description(json: String): HeroDescription =
        Json { ignoreUnknownKeys = true }.decodeFromString<HeroDescriptionJson>(json).toHeroDescription()

    private val abilities = """[{"key":"fire_blast","name":"Fire Blast"},{"key":"ignite","name":"Ignite"}]"""

    @Test
    fun `blocks checked by a person are marked`() {
        val description = description(
            """{"abilities":$abilities,"verified":["bio","guide","items","counters","tips","talent/10/left","ability/ignite/wikiNotes","ability/fire_blast/description"]}""",
        )

        assertEquals(setOf(WikiBlock.PLAYSTYLE, WikiBlock.ITEMS, WikiBlock.COUNTERS, WikiBlock.TIPS), description.wiki.verified)
        assertEquals(listOf("Ignite"), description.abilities.filter { it.isWikiVerified }.map { it.name })
    }

    @Test
    fun `nothing is marked in a file nobody checked`() {
        val description = description("""{"abilities":$abilities}""")

        assertEquals(emptySet<WikiBlock>(), description.wiki.verified)
        assertEquals(0, description.abilities.count { it.isWikiVerified })
    }
}
