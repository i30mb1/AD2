package n7.ad2.companion.server

import com.google.common.truth.Truth.assertThat
import org.junit.Test

internal class GsiConfigTest {

    @Test
    fun `the whole file`() {
        val expected = """
            "About Dota"
            {
                "uri" "http://192.168.1.15:3000/"
                "timeout" "5.0"
                "buffer" "0.1"
                "throttle" "0.5"
                "heartbeat" "5.0"
                "auth"
                {
                    "token" "abc123"
                }
                "data"
                {
                    "provider" "1"
                    "map" "1"
                    "player" "1"
                    "hero" "1"
                    "abilities" "1"
                    "items" "1"
                    "buildings" "1"
                    "events" "1"
                    "minimap" "1"
                    "roshan" "1"
                    "neutralitems" "1"
                }
            }

        """.trimIndent().replace("\n", "\r\n")

        assertThat(gsiConfig(uri = "http://192.168.1.15:3000/", token = "abc123")).isEqualTo(expected)
    }
}
