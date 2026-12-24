package n7.ad2.companion.engine

/** What a death takes of the gold the buyback needs: a share of the worth from the unreliable gold only, and the buyback takes the reliable first. */
internal fun deathLoss(cost: Int, reliableGold: Int, worth: Int): Int = if (reliableGold >= cost) 0 else worth / DEATH_SHARE

private const val DEATH_SHARE = 40

/** Notices the moment when one fight decides the match; it stays so to the end. */
internal class LateWatch {

    var why: LateGame? = null
        private set

    private var ownFallen = 0
    private var enemyFallen = 0

    fun update(packet: GsiPacket, isTurbo: Boolean) {
        val map = packet.map ?: return
        val own = SIDES[packet.player?.team] ?: return
        if (why != null || map.isHeroDemo) return
        // a mark may be missing from one packet, and before the horn there are none at all
        ownFallen = if (packet.minimap.barracks(own) in 1..<BARRACKS) ownFallen + 1 else 0
        enemyFallen = if (packet.minimap.barracks(if (own == GOOD) BAD else GOOD) in 1..<BARRACKS) enemyFallen + 1 else 0
        why = when {
            ownFallen >= SURE -> LateGame.OWN_BARRACKS
            enemyFallen >= SURE -> LateGame.ENEMY_BARRACKS
            // in Turbo the clock means nothing
            !isTurbo && (map.clock ?: 0) >= LATE -> LateGame.CLOCK
            else -> null
        }
    }

    private fun List<GsiMark>.barracks(side: String) = count { it.unit.orEmpty().startsWith("npc_dota_${side}_") && "_rax_" in it.unit.orEmpty() }

    private companion object {
        const val GOOD = "goodguys"
        const val BAD = "badguys"
        val SIDES = mapOf("radiant" to GOOD, "dire" to BAD)
        const val BARRACKS = 6
        const val SURE = 3

        /** Seconds on the clock. */
        const val LATE = 2400
    }
}
