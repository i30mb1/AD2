package n7.ad2.drawer.internal.survey

import com.google.common.truth.Truth.assertThat
import n7.ad2.drawer.internal.survey.SurveyForm.Reply
import org.junit.Test

internal class SurveyTest {

    private val store = SurveyStoreFake()
    private val form = SurveyFormFake()
    private val survey = survey()

    private fun survey(isRobot: Boolean = false) = Survey(store, form, SurveyPhone("1.0.22", isRobot))

    @Test
    fun `a vote is remembered and sent once`() {
        survey.vote("Игры", Vote.REDO, "  больше игр ")
        assertThat(survey.votes).containsExactly("Игры", Vote.REDO)
        survey.send()
        survey.send()
        assertThat(form.taken).containsExactly(SurveyAnswer("Игры", Vote.REDO, "больше игр", "1.0.22"))
        assertThat(survey.votes).containsExactly("Игры", Vote.REDO)
    }

    @Test
    fun `without a network the answers wait in their order`() {
        form.reply = Reply.UNKNOWN
        survey.vote("Игры", Vote.KEEP)
        survey.suggest("тёмная тема")
        survey.send()
        assertThat(form.taken).isEmpty()
        assertThat(form.asked).isEqualTo(1)
        form.reply = Reply.TAKEN
        survey.send()
        assertThat(form.taken.map { it.section to it.vote }).containsExactly("Игры" to Vote.KEEP, Survey.IDEA to null).inOrder()
    }

    @Test
    fun `a changed mind is one vote, two ideas are two`() {
        survey.vote("Игры", Vote.REMOVE)
        survey.vote("Герои", Vote.KEEP)
        survey.vote("Игры", Vote.KEEP)
        survey.suggest("раз")
        survey.suggest("два")
        survey.send()
        assertThat(form.taken.map { it.section to it.vote }).containsExactly("Герои" to Vote.KEEP, "Игры" to Vote.KEEP, Survey.IDEA to null, Survey.IDEA to null).inOrder()
    }

    @Test
    fun `an answer that came while the others were sent is not lost`() {
        survey.vote("Игры", Vote.REMOVE)
        form.onSend = {
            form.onSend = {}
            survey.vote("Игры", Vote.KEEP)
        }
        survey.send()
        assertThat(form.taken.map(SurveyAnswer::vote)).containsExactly(Vote.REMOVE, Vote.KEEP).inOrder()
        assertThat(store.queue).isEmpty()
    }

    @Test
    fun `a refused answer does not hold the others`() {
        survey.suggest("раз")
        survey.vote("Игры", Vote.KEEP)
        form.refused = Survey.IDEA
        survey.send()
        assertThat(form.taken.map(SurveyAnswer::section)).containsExactly("Игры")
        assertThat(store.queue).isEmpty()
    }

    @Test
    fun `a closed form takes nothing until it is open again`() {
        form.reply = Reply.CLOSED
        survey.vote("Игры", Vote.KEEP)
        survey.send()
        assertThat(survey.isClosed).isTrue()
        assertThat(store.queue).isEmpty()
        // no network - what was known stays
        form.reply = Reply.UNKNOWN
        survey.check()
        assertThat(survey.isClosed).isTrue()
        form.reply = Reply.TAKEN
        survey.check()
        assertThat(survey.isClosed).isFalse()
        form.reply = Reply.CLOSED
        survey.check()
        assertThat(survey.isClosed).isTrue()
    }

    @Test
    fun `a vote that a closed form did not take can be given again`() {
        survey.vote("Герои", Vote.KEEP)
        survey.send()
        survey.vote("Игры", Vote.KEEP)
        form.reply = Reply.CLOSED
        survey.send()
        assertThat(survey.votes).containsExactly("Герои", Vote.KEEP)
    }

    @Test
    fun `the same vote again is sent only with new words`() {
        survey.vote("Игры", Vote.REDO)
        survey.send()
        survey.vote("Игры", Vote.REDO, " ")
        survey.send()
        assertThat(form.taken).hasSize(1)
        survey.vote("Игры", Vote.REDO, "быстрее")
        survey.send()
        assertThat(form.taken.map(SurveyAnswer::text)).containsExactly("", "быстрее").inOrder()
    }

    @Test
    fun `an empty idea is nothing, a very long text is cut, the queue does not grow without end`() {
        survey.suggest("  \n ")
        assertThat(store.queue).isEmpty()
        survey.suggest("я".repeat(5000))
        assertThat(store.queue.single().text).hasLength(Survey.LONGEST)
        repeat(200) { survey.suggest("$it") }
        assertThat(store.queue.size).isAtMost(50)
        assertThat(store.queue.last().text).isEqualTo("199")
    }

    @Test
    fun `a robot sees its vote and nobody else does`() {
        val survey = survey(isRobot = true)
        survey.vote("Игры", Vote.REMOVE)
        survey.suggest("x")
        survey.send()
        assertThat(survey.votes).containsExactly("Игры", Vote.REMOVE)
        assertThat(form.asked).isEqualTo(0)
    }

    @Test
    fun `what Google says`() {
        assertThat(GoogleForm.reply(200, null)).isEqualTo(Reply.TAKEN)
        assertThat(GoogleForm.reply(302, "https://docs.google.com/forms/d/e/x/closedform")).isEqualTo(Reply.CLOSED)
        assertThat(GoogleForm.reply(302, "https://accounts.google.com/")).isEqualTo(Reply.UNKNOWN)
        assertThat(GoogleForm.reply(404, null)).isEqualTo(Reply.CLOSED)
        assertThat(GoogleForm.reply(400, null)).isEqualTo(Reply.REFUSED)
        assertThat(GoogleForm.reply(429, null)).isEqualTo(Reply.UNKNOWN)
        assertThat(GoogleForm.reply(503, null)).isEqualTo(Reply.UNKNOWN)
    }
}

internal class SurveyStoreFake : SurveyStore {
    override var votes: Map<String, Vote> = emptyMap()
    override var queue: List<SurveyAnswer> = emptyList()
    override var isClosed: Boolean = false
}

internal class SurveyFormFake : SurveyForm {
    var reply = Reply.TAKEN
    var refused: String? = null
    var onSend: () -> Unit = {}
    var asked = 0
    val taken = mutableListOf<SurveyAnswer>()

    override fun check(): Reply = reply

    override fun send(answer: SurveyAnswer): Reply {
        asked++
        onSend()
        if (answer.section == refused) return Reply.REFUSED
        if (reply == Reply.TAKEN) taken += answer
        return reply
    }
}
