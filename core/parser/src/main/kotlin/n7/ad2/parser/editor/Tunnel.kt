package n7.ad2.parser.editor

import java.io.File

/**
 * A Cloudflare quick tunnel: an https address for the panel on this computer, without an account and router settings.
 * The address is new after every start.
 */
internal class Tunnel(private val port: () -> Int) {

    @Volatile var url: String? = null
        private set

    @Volatile var error: String? = null
        private set

    @Volatile private var process: Process? = null

    val isOn: Boolean get() = process != null

    @Synchronized
    fun start() {
        if (isOn) return
        error = null
        val started = try {
            ProcessBuilder(executable(), "tunnel", "--no-autoupdate", "--url", "http://127.0.0.1:${port()}").redirectErrorStream(true).start()
        } catch (e: Exception) {
            error = "Не запустился cloudflared. Установите его: winget install Cloudflare.cloudflared"
            return
        }
        process = started
        Thread {
            started.inputStream.bufferedReader().forEachLine { line ->
                if (url == null) address.find(line)?.let {
                    url = it.value
                    println("Адрес в интернете: ${it.value}")
                }
            }
            if (process == started) {
                error = "Связь с Cloudflare оборвалась, включите доступ ещё раз"
                process = null
                url = null
            }
        }.apply { isDaemon = true }.start()
    }

    @Synchronized
    fun stop() {
        val running = process
        process = null
        url = null
        running?.destroy()
    }

    private fun executable(): String = listOf("C:/Program Files (x86)/cloudflared/cloudflared.exe", "C:/Program Files/cloudflared/cloudflared.exe")
        .firstOrNull { File(it).exists() } ?: "cloudflared"

    private val address = Regex("""https://(?!api\.)[a-z0-9-]+\.trycloudflare\.com""")
}
