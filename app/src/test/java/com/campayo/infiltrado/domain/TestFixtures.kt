package com.campayo.infiltrado.domain

import com.campayo.infiltrado.data.DefaultContent
import org.junit.Assert.assertTrue
import kotlin.random.Random

/** Reducer determinista: ids "p1", "p2"... y semilla fija. */
fun testReducer(seed: Int = 42): GameReducer {
    var next = 0
    return GameReducer(random = Random(seed), newId = { "p${++next}" })
}

fun Transition.valid(): GameState = when (this) {
    is Transition.Valid -> state
    is Transition.Invalid -> throw AssertionError("Se esperaba transición válida pero fue rechazada: $reason")
}

fun Transition.assertInvalid(): String {
    assertTrue("Se esperaba un rechazo y fue $this", this is Transition.Invalid)
    return (this as Transition.Invalid).reason
}

/** Lobby con [names] ya añadidos. */
fun GameReducer.lobbyWith(vararg names: String, config: GameConfig = GameConfig()): GameState.Lobby {
    var state: GameState = DefaultContent.lobby().copy(config = config)
    names.forEach { state = reduce(state, GameAction.AddPlayer(it)).valid() }
    return state as GameState.Lobby
}

/** Recorre el revelado completo (ver + ocultar para cada jugador) y devuelve la fase de pistas. */
fun GameReducer.revealAll(state: GameState.RoleReveal): GameState.TurnOrClue {
    var s: GameState = state
    repeat(state.session.players.size) {
        s = reduce(s, GameAction.RevealCard).valid()
        s = reduce(s, GameAction.HideCardAndPass).valid()
    }
    return s as GameState.TurnOrClue
}
