package n7.ad2.drawer.internal.survey

import javax.inject.Inject

/** Keeps an answer first and sends it then: without a network it waits for the next time. */
internal class Survey @Inject constructor(private val store: SurveyStore, private val form: SurveyForm, private val phone: SurveyPhone) {

    internal companion object {
        const val LONGEST = 1000
        const val IDEA = "Идея"
        private const val QUEUE = 50

        /** The menu and the page of the survey have the same store: one sends at a time, nobody writes over an answer of the other. */
        private val sending = Any()
        private val writing = Any()
    }

    val votes: Map<String, Vote> get() = store.votes
    val isClosed: Boolean get() = store.isClosed

    /** The same vote once more is not one more vote. */
    fun vote(section: String, vote: Vote, text: String = "") = synchronized(writing) {
        if (store.votes[section] == vote && text.isBlank()) return@synchronized
        store.votes += section to vote
        // a changed mind: the first vote has not left the phone yet
        store.queue = store.queue.filter { it.section != section }
        add(SurveyAnswer(section, vote, text.cut, phone.version))
    }

    fun suggest(idea: String) = synchronized(writing) {
        if (idea.isNotBlank()) add(SurveyAnswer(IDEA, vote = null, idea.cut, phone.version))
    }

    /** The owner closes and opens the form when they like. */
    fun check() = onReply(form.check())

    /** Stops at the first answer that did not go. */
    fun send() = synchronized(sending) {
        while (true) {
            val answer = store.queue.firstOrNull() ?: break
            val reply = form.send(answer)
            onReply(reply)
            if (reply != SurveyForm.Reply.TAKEN && reply != SurveyForm.Reply.REFUSED) break
            synchronized(writing) { store.queue -= answer }
        }
    }

    private fun onReply(reply: SurveyForm.Reply) = synchronized(writing) {
        when (reply) {
            SurveyForm.Reply.TAKEN -> store.isClosed = false
            SurveyForm.Reply.CLOSED -> {
                store.isClosed = true
                // nobody has got these votes, they can be given again
                store.votes -= store.queue.map(SurveyAnswer::section).toSet()
                store.queue = emptyList()
            }
            SurveyForm.Reply.REFUSED, SurveyForm.Reply.UNKNOWN -> Unit
        }
    }

    private fun add(answer: SurveyAnswer) {
        if (!phone.isRobot) store.queue = (store.queue + answer).takeLast(QUEUE)
    }

    private val String.cut get() = trim().take(LONGEST)
}
