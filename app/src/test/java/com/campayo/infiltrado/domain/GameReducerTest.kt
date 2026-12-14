package com.campayo.infiltrado.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GameReducerTest {

    private val reducer = testReducer()

    @Test
    fun `no se puede empezar con menos de 3 jugadores`() {
        val lobby = reducer.lobbyWith("Ana", "Bruno")
        reducer.reduce(lobby, GameAction.StartGame).assertInvalid()

        val ok = reducer.reduce(reducer.lobbyWith("Ana", "Bruno", "Carla"), GameAction.StartGame).valid()
        assertTrue(ok is GameState.RoleReveal)
    }

    @Test
    fun `nombres duplicados o vacios se rechazan`() {
        val lobby = reducer.lobbyWith("Ana")
        reducer.reduce(lobby, GameAction.AddPlayer("  ana ")).assertInvalid()
        reducer.reduce(lobby, GameAction.AddPlayer("   ")).assertInvalid()
    }

    @Test
    fun `revelado obliga a mirar la carta y al final arranca el temporizador`() {
        val reveal = reducer.reduce(reducer.lobbyWith("Ana", "Bruno", "Carla"), GameAction.StartGame)
            .valid() as GameState.RoleReveal

        // Ocultar sin haber mirado: rechazado y sin cambiar de jugador.
        reducer.reduce(reveal, GameAction.HideCardAndPass).assertInvalid()

        // Exactamente 1 impostor y no ve la palabra.
        val impostorCards = reveal.round.cards.filter { it.role == Role.IMPOSTOR }
        assertEquals(1, impostorCards.size)
        assertNull(impostorCards.single().word)

        val clue = reducer.revealAll(reveal)
        assertTrue(clue.timer.isRunning)
        assertEquals(GameConfig().clueSeconds * 1_000L, clue.timer.remainingMillis)
    }

    @Test
    fun `acciones fuera de su estado se rechazan`() {
        val lobby = reducer.lobbyWith("Ana", "Bruno", "Carla")
        reducer.reduce(lobby, GameAction.GoToVoting).assertInvalid()
        reducer.reduce(lobby, GameAction.CastVote("p1", "p2")).assertInvalid()
        reducer.reduce(lobby, GameAction.NextRound).assertInvalid()
    }

    @Test
    fun `votacion rechaza autovoto, fuera de turno y voto duplicado`() {
        val voting = votingWith("Ana", "Bruno", "Carla")
        val first = voting.currentVoter.id
        val second = voting.session.players[1].id

        reducer.reduce(voting, GameAction.CastVote(first, first)).assertInvalid() // autovoto
        reducer.reduce(voting, GameAction.CastVote(second, first)).assertInvalid() // no es su turno

        val afterOne = reducer.reduce(voting, GameAction.CastVote(first, second)).valid()
        reducer.reduce(afterOne, GameAction.CastVote(first, second)).assertInvalid() // duplicado
    }

    @Test
    fun `pillar al impostor da puntos a civiles y bonus a quien acerto`() {
        val voting = votingWith("Ana", "Bruno", "Carla", "Dani")
        val impostor = voting.round.impostorIds.single()
        val civilians = voting.session.players.map { it.id }.filter { it != impostor }

        // Todos los civiles votan al impostor; el impostor vota a un civil.
        val result = castAll(voting) { voter -> if (voter == impostor) civilians.first() else impostor }

        val outcome = result.outcome
        assertEquals(Team.CIVILIANS, outcome.winner)
        assertEquals(impostor, outcome.eliminatedId)
        val scoring = ScoringRules()
        civilians.forEach { id ->
            assertEquals(scoring.civilianTeamWin + scoring.correctVoteBonus, outcome.pointsAwarded[id])
        }
        assertEquals(0, outcome.pointsAwarded[impostor])
        assertEquals(1, result.session.history.size)
    }

    @Test
    fun `empate en votacion deja escapar al impostor por defecto`() {
        // 4 jugadores: 2-2 entre dos civiles -> empate -> nadie expulsado.
        val voting = votingWith("Ana", "Bruno", "Carla", "Dani")
        val impostor = voting.round.impostorIds.single()
        val (c1, c2, c3) = voting.session.players.map { it.id }.filter { it != impostor }

        // c1 y c3 votan a c2; c2 y el impostor votan a c1 -> 2 a 2.
        val result = castAll(voting) { voter -> if (voter == c1 || voter == c3) c2 else c1 }
        val outcome = result.outcome

        assertTrue(outcome.wasTie)
        assertNull(outcome.eliminatedId)
        assertEquals(Team.IMPOSTORS, outcome.winner)
        assertEquals(ScoringRules().impostorSurvives, outcome.pointsAwarded[impostor])
    }

    @Test
    fun `con NOBODY_SCORES el empate no da puntos de equipo`() {
        val config = GameConfig(tieBreak = TieBreakRule.NOBODY_SCORES)
        val voting = votingWith("Ana", "Bruno", "Carla", "Dani", config = config)
        val impostor = voting.round.impostorIds.single()
        val (c1, c2, c3) = voting.session.players.map { it.id }.filter { it != impostor }

        val outcome = castAll(voting) { voter -> if (voter == c1 || voter == c3) c2 else c1 }.outcome
        assertEquals(Team.NONE, outcome.winner)
        assertEquals(0, outcome.pointsAwarded.values.sum())
    }

    @Test
    fun `tras la ultima ronda se pasa al resumen final y la revancha reinicia marcador`() {
        val config = GameConfig(totalRounds = 1)
        val voting = votingWith("Ana", "Bruno", "Carla", config = config)
        val impostor = voting.round.impostorIds.single()
        val result = castAll(voting) { voter ->
            if (voter == impostor) voting.session.players.first { it.id != impostor }.id else impostor
        }
        assertTrue(result.isLastRound)

        val summary = reducer.reduce(result, GameAction.NextRound).valid() as GameState.FinalSummary
        assertFalse(summary.winnerIds.contains(impostor))

        val rematch = reducer.reduce(summary, GameAction.Rematch).valid() as GameState.RoleReveal
        assertEquals(1, rematch.round.number)
        assertTrue(rematch.session.players.all { it.score == 0 })
        assertEquals(summary.session.players.map { it.name }, rematch.session.players.map { it.name })
    }

    // ------------------------------------------------------------------ helpers

    private fun votingWith(vararg names: String, config: GameConfig = GameConfig()): GameState.Voting {
        val reveal = reducer.reduce(reducer.lobbyWith(*names, config = config), GameAction.StartGame)
            .valid() as GameState.RoleReveal
        val clue = reducer.revealAll(reveal)
        return reducer.reduce(clue, GameAction.GoToVoting).valid() as GameState.Voting
    }

    /** Emite los votos en orden de turno usando [choose] (voterId -> targetId). */
    private fun castAll(voting: GameState.Voting, choose: (String) -> String): GameState.RoundResult {
        var state: GameState = voting
        voting.session.players.forEach { voter ->
            state = reducer.reduce(state, GameAction.CastVote(voter.id, choose(voter.id))).valid()
        }
        return state as GameState.RoundResult
    }
}
