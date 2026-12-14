package com.campayo.infiltrado.ui

import com.campayo.infiltrado.data.DefaultContent
import com.campayo.infiltrado.domain.GameAction
import com.campayo.infiltrado.domain.GameReducer
import com.campayo.infiltrado.domain.GameState
import com.campayo.infiltrado.domain.Transition
import kotlin.random.Random

/**
 * Estados de ejemplo para @Preview, generados con el propio reducer (así los previews
 * siempre son estados alcanzables de verdad, no objetos montados a mano).
 */
internal object PreviewStates {
    private var id = 0
    private val reducer = GameReducer(random = Random(7), newId = { "p${++id}" })

    private fun GameState.then(action: GameAction): GameState =
        (reducer.reduce(this, action) as Transition.Valid).state

    val lobby: GameState = listOf("Pablo", "Lucía", "Marcos", "Irene")
        .fold(DefaultContent.lobby() as GameState) { s, name -> s.then(GameAction.AddPlayer(name)) }

    val revealVisible: GameState = lobby
        .then(GameAction.StartGame)
        .then(GameAction.RevealCard)

    val clue: GameState = run {
        var s = lobby.then(GameAction.StartGame)
        repeat(4) { s = s.then(GameAction.RevealCard).then(GameAction.HideCardAndPass) }
        s
    }

    val result: GameState = run {
        var s = clue.then(GameAction.GoToVoting)
        repeat(4) {
            val voting = s as GameState.Voting
            val voter = voting.currentVoter
            val target = voting.candidatesFor(voter.id).first()
            s = s.then(GameAction.CastVote(voter.id, target.id))
        }
        s
    }
}
