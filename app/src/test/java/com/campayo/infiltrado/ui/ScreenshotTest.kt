package com.campayo.infiltrado.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.campayo.infiltrado.data.DefaultContent
import com.campayo.infiltrado.domain.GameAction
import com.campayo.infiltrado.domain.GameConfig
import com.campayo.infiltrado.domain.GameReducer
import com.campayo.infiltrado.domain.GameState
import com.campayo.infiltrado.domain.Role
import com.campayo.infiltrado.domain.Transition
import com.campayo.infiltrado.ui.theme.InfiltradoTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.random.Random

/**
 * Genera las capturas de la web y del README (docs/screens/N.png) renderizando las pantallas
 * reales con Robolectric + Roborazzi. Los estados se obtienen jugando con el propio reducer.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w400dp-h840dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    private var id = 0
    private val reducer = GameReducer(random = Random(2026), newId = { "p${++id}" })

    private fun GameState.then(action: GameAction): GameState =
        (reducer.reduce(this, action) as? Transition.Valid)?.state
            ?: error("Transición inválida $action en ${this::class.simpleName}")

    private val lobby: GameState = listOf("Pablo", "Lucía", "Marcos", "Irene")
        .fold(DefaultContent.lobby().copy(config = GameConfig(totalRounds = 2)) as GameState) { s, n ->
            s.then(GameAction.AddPlayer(n))
        }

    private fun reveal(): GameState.RoleReveal = lobby.then(GameAction.StartGame) as GameState.RoleReveal

    private fun clue(from: GameState.RoleReveal = reveal()): GameState.TurnOrClue {
        var s: GameState = from
        repeat(from.session.players.size) { s = s.then(GameAction.RevealCard).then(GameAction.HideCardAndPass) }
        return s as GameState.TurnOrClue
    }

    /** Todos votan al impostor (y él a otro); falla la última oportunidad → ganan los civiles. */
    private fun result(from: GameState.TurnOrClue): GameState.RoundResult {
        var s: GameState = from.then(GameAction.GoToVoting)
        val impostor = from.round.impostorIds.first()
        val scapegoat = from.session.players.first { it.id != impostor }.id
        from.session.players.forEach { p ->
            s = s.then(GameAction.CastVote(p.id, if (p.id == impostor) scapegoat else impostor))
        }
        if (s is GameState.ImpostorGuess) {
            val guess = s as GameState.ImpostorGuess
            s = s.then(GameAction.GuessWord(guess.options.first { it != guess.round.word.word }))
        }
        return s as GameState.RoundResult
    }

    private fun capture(state: GameState, index: Int, dark: Boolean = false) {
        compose.setContent {
            InfiltradoTheme(darkTheme = dark) {
                GameScreen(state = state, onAction = {})
            }
        }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("../docs/screens/$index.png")
    }

    @Test fun s1_lobby() = capture(lobby, 1)

    @Test fun s2_carta() {
        // Avanza hasta un civil para enseñar la palabra.
        var s: GameState = reveal()
        while ((s as GameState.RoleReveal).currentCard.role != Role.CIVILIAN) {
            s = s.then(GameAction.RevealCard).then(GameAction.HideCardAndPass)
        }
        capture(s.then(GameAction.RevealCard), 2)
    }

    @Test fun s3_pistas() {
        val s = clue().then(GameAction.TimerTick(37_000)).then(GameAction.NextSpeaker)
        capture(s, 3)
    }

    @Test fun s4_votacion() {
        val voting = clue().then(GameAction.GoToVoting) as GameState.Voting
        val first = voting.currentVoter
        capture(voting.then(GameAction.CastVote(first.id, voting.candidatesFor(first.id).first().id)), 4)
    }

    @Test fun s5_resultado() = capture(result(clue()), 5)

    @Test fun s7_carta_impostor() {
        var s: GameState = reveal()
        while ((s as GameState.RoleReveal).currentCard.role != Role.IMPOSTOR) {
            s = s.then(GameAction.RevealCard).then(GameAction.HideCardAndPass)
        }
        capture(s.then(GameAction.RevealCard), 7)
    }

    @Test fun s8_lobby_oscuro() = capture(lobby, 8, dark = true)

    @Test fun s9_carta_boca_abajo() = capture(reveal(), 9)

    @Test fun s6_clasificacion() {
        val round1 = result(clue())
        val round2 = result(clue(round1.then(GameAction.NextRound) as GameState.RoleReveal))
        capture(round2.then(GameAction.NextRound), 6)
    }
}
