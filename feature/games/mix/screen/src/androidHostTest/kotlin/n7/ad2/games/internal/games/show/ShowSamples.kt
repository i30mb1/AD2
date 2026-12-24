package n7.ad2.games.internal.games.show

import n7.ad2.games.room.GameMode

private val sampleHeroes = listOf("Pudge", "Axe", "Lion", "Zeus").map { ShowOption(it, imageUrl = "", isRight = it == "Axe") }

/** The third round of a show for two: whose voice it is */
internal fun showSample(phase: ShowViewModel.State.Phase = ShowViewModel.State.Phase.QUESTION): ShowViewModel.State {
    val answers = mapOf(
        0 to mapOf("me" to RoundAnswer(true, 180), "p" to RoundAnswer(true, 150)),
        1 to mapOf("me" to RoundAnswer(true, 300), "p" to RoundAnswer(false, 0)),
        2 to mapOf("p" to RoundAnswer(true, 160)),
    )
    val match = ShowMatch(listOf(ShowPlayer("me", "Me"), ShowPlayer("p", "Pixel 8")), ShowPlan.create(1), round = 2, answers = answers)
    return ShowViewModel.State.start(GameMode.VERSUS, "me", match).copy(
        phase = phase,
        question = ShowQuestion.Pick(ShowKind.VOICE, spellImage = null, spellLevel = 0, voice = null, options = sampleHeroes),
        voice = Voice.READY,
        fuse = Fuse(startedAt = 0, lengthMs = 12_000),
        bet = true,
    )
}
