package n7.ad2.games.internal.data

import n7.ad2.games.api.GameIds
import n7.ad2.games.resources.*
import n7.ad2.games.room.GameMode
import n7.ad2.games.room.MAX_PLAYERS
import org.jetbrains.compose.resources.StringResource

/** [id] - id игры в рекордах и комнате, [modes] - в каких режимах в нее играют; обложка рисуется по типу игры в GameCover */
internal sealed class GameVO(val title: StringResource, val id: String) {
    val modes: List<GameMode> get() = modesOf(id)

    data object Show : GameVO(Res.string.show, GameIds.SHOW)
    data object Mid : GameVO(Res.string.mid, GameIds.MID)
    data object Invoker : GameVO(Res.string.invoker, GameIds.INVOKER)
    data object XO : GameVO(Res.string.xo, GameIds.XO)
    data object Guess : GameVO(Res.string.guess, GameIds.GUESS)

    companion object {
        val all: List<GameVO> get() = listOf(Guess, Show, Mid, Invoker, XO)
    }
}

/** Крестики - только соло и друг против друга, герой дня - только соло, остальные игры - во всех режимах */
internal fun modesOf(gameId: String): List<GameMode> = when (gameId) {
    GameIds.XO -> listOf(GameMode.SOLO, GameMode.VERSUS)
    GameIds.GUESS -> listOf(GameMode.SOLO)
    else -> GameMode.entries
}

/** Сколько игроков вмещает игра по сети: мид и крестики - вдвоем, викторина и инвокер - вся комната */
internal fun maxPlayersOf(gameId: String): Int = if (gameId == GameIds.MID || gameId == GameIds.XO) 2 else MAX_PLAYERS
