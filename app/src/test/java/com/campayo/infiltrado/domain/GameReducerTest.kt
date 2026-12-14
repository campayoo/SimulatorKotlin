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
        val config = GameConfig(tieBreak = TieBreakRule.NOBODY_SCORES, impostorLastChance = false)
        val voting = votingWith("Ana", "Bruno", "Carla", "Dani", config = config)
        val impostor = voting.round.impostorIds.single()
        val (c1, c2, c3) = voting.session.players.map { it.id }.filter { it != impostor }

        val outcome = castAll(voting) { voter -> if (voter == c1 || voter == c3) c2 else c1 }.outcome
        assertEquals(Team.NONE, outcome.winner)
        assertEquals(0, outcome.pointsAwarded.values.sum())
    }

    @Test
    fun `tras la ultima ronda se pasa al resumen final y la revancha reinicia marcador`() {
        val config = GameConfig(totalRounds = 1, impostorLastChance = false)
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

    @Test
    fun `ultima oportunidad ofrece 4 opciones distintas con la palabra correcta`() {
        val guess = caughtImpostor()
        assertEquals(GameConfig.GUESS_OPTIONS, guess.options.size)
        assertEquals(guess.options.size, guess.options.toSet().size)
        assertTrue(guess.round.word.word in guess.options)
        assertEquals(guess.round.impostorIds.single(), guess.impostorId)
        reducer.reduce(guess, GameAction.GuessWord("no-es-una-opcion")).assertInvalid()
    }

    @Test
    fun `si el impostor acierta la palabra roba la ronda`() {
        val guess = caughtImpostor()
        val result = reducer.reduce(guess, GameAction.GuessWord(guess.round.word.word)).valid() as GameState.RoundResult
        val scoring = ScoringRules()

        assertEquals(Team.IMPOSTORS, result.outcome.winner)
        assertEquals(scoring.impostorSurvives + scoring.impostorGuessBonus, result.outcome.pointsAwarded[guess.impostorId])
        // Los civiles conservan su bonus individual por haber votado bien.
        val civilians = guess.session.players.map { it.id }.filter { it != guess.impostorId }
        civilians.forEach { assertEquals(scoring.correctVoteBonus, result.outcome.pointsAwarded[it]) }
    }

    @Test
    fun `si el impostor falla la palabra ganan los civiles`() {
        val guess = caughtImpostor()
        val wrong = guess.options.first { it != guess.round.word.word }
        val outcome = (reducer.reduce(guess, GameAction.GuessWord(wrong)).valid() as GameState.RoundResult).outcome

        assertEquals(Team.CIVILIANS, outcome.winner)
        assertEquals(wrong, outcome.impostorGuess)
        assertEquals(0, outcome.pointsAwarded[guess.impostorId])
    }

    @Test
    fun `adivinar ignora mayusculas y tildes`() {
        assertTrue(GameRules.isCorrectGuess("  PINGUINO ", "Pingüino"))
        assertTrue(GameRules.isCorrectGuess("futbol", "Fútbol"))
        assertFalse(GameRules.isCorrectGuess(null, "Fútbol"))
        assertFalse(GameRules.isCorrectGuess("pádel", "Fútbol"))
    }

    @Test
    fun `el turno de pista rota empezando por el jugador inicial`() {
        val reveal = reducer.reduce(reducer.lobbyWith("Ana", "Bruno", "Carla"), GameAction.StartGame)
            .valid() as GameState.RoleReveal
        var clue = reducer.revealAll(reveal)
        assertEquals(clue.round.startingPlayerId, clue.currentSpeaker.id)

        repeat(3) { clue = reducer.reduce(clue, GameAction.NextSpeaker).valid() as GameState.TurnOrClue }
        // Tras una vuelta completa vuelve a hablar el primero, en la vuelta 2.
        assertEquals(clue.round.startingPlayerId, clue.currentSpeaker.id)
        assertEquals(2, clue.lap)
    }

    @Test
    fun `el filtro de categorias limita las palabras y valida mazo vacio`() {
        val onlySport = GameConfig(categories = setOf("Deporte"))
        val reveal = reducer.reduce(reducer.lobbyWith("Ana", "Bruno", "Carla", config = onlySport), GameAction.StartGame)
            .valid() as GameState.RoleReveal
        assertEquals("Deporte", reveal.round.word.category)

        val none = GameConfig(categories = setOf("Categoría inexistente"))
        reducer.reduce(reducer.lobbyWith("Ana", "Bruno", "Carla", config = none), GameAction.StartGame).assertInvalid()
    }

    @Test
    fun `no se repiten palabras hasta agotar el mazo`() {
        val config = GameConfig(categories = setOf("Deporte"), totalRounds = 20, impostorLastChance = false)
        var state: GameState = reducer.reduce(reducer.lobbyWith("Ana", "Bruno", "Carla", config = config), GameAction.StartGame).valid()
        val seen = mutableListOf<String>()
        val deckSize = (state as GameState.RoleReveal).session.playableDeck.size
        repeat(deckSize) {
            val reveal = state as GameState.RoleReveal
            seen += reveal.round.word.word
            val voting = reducer.reduce(reducer.revealAll(reveal), GameAction.GoToVoting).valid() as GameState.Voting
            val result = castAllRaw(voting) { voter -> voting.candidatesFor(voter).first().id }
            state = reducer.reduce(result, GameAction.NextRound).valid()
        }
        assertEquals(deckSize, seen.toSet().size)
    }

    // ------------------------------------------------------------------ helpers

    /** Por defecto sin "última oportunidad" para probar la puntuación base de forma aislada. */
    private fun votingWith(
        vararg names: String,
        config: GameConfig = GameConfig(impostorLastChance = false),
    ): GameState.Voting {
        val reveal = reducer.reduce(reducer.lobbyWith(*names, config = config), GameAction.StartGame)
            .valid() as GameState.RoleReveal
        val clue = reducer.revealAll(reveal)
        return reducer.reduce(clue, GameAction.GoToVoting).valid() as GameState.Voting
    }

    /** Emite los votos en orden de turno usando [choose] (voterId -> targetId). */
    private fun castAll(voting: GameState.Voting, choose: (String) -> String): GameState.RoundResult =
        castAllRaw(voting, choose) as GameState.RoundResult

    private fun castAllRaw(voting: GameState.Voting, choose: (String) -> String): GameState {
        var state: GameState = voting
        voting.session.players.forEach { voter ->
            state = reducer.reduce(state, GameAction.CastVote(voter.id, choose(voter.id))).valid()
        }
        return state
    }

    /** Todos votan al impostor (y él a otro): con última oportunidad activa acaba en ImpostorGuess. */
    private fun caughtImpostor(): GameState.ImpostorGuess {
        val voting = votingWith("Ana", "Bruno", "Carla", "Dani", config = GameConfig(impostorLastChance = true))
        val impostor = voting.round.impostorIds.single()
        val someone = voting.session.players.first { it.id != impostor }.id
        return castAllRaw(voting) { voter -> if (voter == impostor) someone else impostor } as GameState.ImpostorGuess
    }
}
