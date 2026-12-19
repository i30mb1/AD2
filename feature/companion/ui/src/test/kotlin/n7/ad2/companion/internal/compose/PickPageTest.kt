package n7.ad2.companion.internal.compose

import com.google.common.truth.Truth.assertThat
import org.junit.Test

internal class PickPageTest {

    @Test
    fun `one bought hammer closes one of two places`() {
        val desolator = get("desolator")

        assertThat(desolator.parts.count { it == "mithril_hammer" }).isEqualTo(2)
        assertThat(ownedParts(desolator, mapOf("mithril_hammer" to 1)).count { it }).isEqualTo(1)
        assertThat(ownedParts(desolator, mapOf("mithril_hammer" to 2)).count { it }).isEqualTo(2)
        assertThat(ownedParts(desolator, emptyMap())).doesNotContain(true)
    }
}
