package n7.ad2.drawer.internal.survey

import dagger.Lazy
import java.io.IOException
import javax.inject.Inject
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request

/** The place the answers go to. The calls block. */
internal interface SurveyForm {

    /** [REFUSED] - this very answer is never going to be taken, [UNKNOWN] - no network or nobody understands what it was. */
    enum class Reply { TAKEN, REFUSED, CLOSED, UNKNOWN }

    fun check(): Reply
    fun send(answer: SurveyAnswer): Reply
}

/** The Google form of the owner: docs/survey-form.md. */
internal class GoogleForm @Inject constructor(client: Lazy<OkHttpClient>) : SurveyForm {

    internal companion object {
        private const val ADDRESS = "https://docs.google.com/forms/d/e/1FAIpQLScTxBNU4RpoFfvoyY9IF8XToynwAOdA_kYFIZIiiwtts2FFyw"
        private const val SECTION = "entry.1817597503"
        private const val VOTE = "entry.608366246"
        private const val TEXT = "entry.114515400"
        private const val VERSION = "entry.1390413112"

        /** An open form answers 200, a closed one sends to ".../closedform", a deleted one is not found. */
        fun reply(code: Int, location: String?): SurveyForm.Reply = when (code) {
            200 -> SurveyForm.Reply.TAKEN
            in 300..<400 -> if (location.orEmpty().contains("closedform")) SurveyForm.Reply.CLOSED else SurveyForm.Reply.UNKNOWN
            404, 410 -> SurveyForm.Reply.CLOSED
            400 -> SurveyForm.Reply.REFUSED
            else -> SurveyForm.Reply.UNKNOWN
        }
    }

    // a closed form must not look like a taken answer; the log does not need what people write
    private val client by lazy { client.get().newBuilder().apply { interceptors().clear() }.followRedirects(false).build() }

    override fun check(): SurveyForm.Reply = ask(Request.Builder().url("$ADDRESS/viewform").build())

    override fun send(answer: SurveyAnswer): SurveyForm.Reply {
        val body = FormBody.Builder(Charsets.UTF_8).add(SECTION, answer.section).add(TEXT, answer.text).add(VERSION, answer.version)
        if (answer.vote != null) body.add(VOTE, answer.vote.answer)
        return ask(Request.Builder().url("$ADDRESS/formResponse").post(body.build()).build())
    }

    private fun ask(request: Request): SurveyForm.Reply = try {
        client.newCall(request).execute().use { response -> reply(response.code, response.header("Location")) }
    } catch (_: IOException) {
        SurveyForm.Reply.UNKNOWN
    }
}
