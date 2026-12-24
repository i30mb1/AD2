package n7.ad2.games.internal.games.mid

import n7.ad2.games.room.GameMode

private val sampleHeroes = listOf(
    MidHero("Juggernaut", "Juggernaut", "", damage = 55, attackPointMs = 330, attackRateMs = 1_400, projectileSpeed = 0),
    MidHero("Sniper", "Sniper", "", damage = 43, attackPointMs = 170, attackRateMs = 1_700, projectileSpeed = 3_000),
    MidHero("Shadow Fiend", "Shadow Fiend", "", damage = 44, attackPointMs = 500, attackRateMs = 1_600, projectileSpeed = 1_200),
    MidHero("Lina", "Lina", "", damage = 53, attackPointMs = 750, attackRateMs = 1_600, projectileSpeed = 1_000),
)

/** A game in the middle: a creep is taken by each side, a swing is on, the last hit was early */
internal fun midSample(phase: MidViewModel.State.Phase): MidViewModel.State {
    val sim = LaneSim(seed = 4)
    val dire = sim.creeps.filter { it.side == Side.DIRE && it.wave == 0 }
    val radiant = sim.creeps.filter { it.side == Side.RADIANT && it.wave == 0 }
    return MidViewModel.State.start(GameMode.SOLO, Side.RADIANT, peerName = "Pixel 8").copy(
        phase = phase,
        heroes = sampleHeroes,
        myHero = sampleHeroes[0],
        botHero = sampleHeroes[1],
        match = MidMatch().claim(dire[0], Side.RADIANT, 9_000).claim(radiant[1], Side.DIRE, 9_500),
        myAttack = Attack(dire[2].id, startAt = 11_800, releaseAt = 12_130, landAt = 12_130),
        feedback = Feedback.Early(byMs = 120, hp = 78),
        stats = MidStats(attacks = 20, taken = 13, early = 4, late = 3, errorMs = 1_400),
    )
}
