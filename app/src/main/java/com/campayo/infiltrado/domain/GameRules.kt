package com.campayo.infiltrado.domain

/**
 * Reglas puras (sin estado, sin coroutines): recuento de votos, desempates y puntuación.
 * Están separadas del reducer para poder cambiarlas o testearlas de forma aislada.
 */
object GameRules {

    data class Elimination(
        val eliminatedId: String?,
        val wasTie: Boolean,
        val voteCount: Map<String, Int>,
    )

    fun tally(votes: Map<String, String>): Map<String, Int> =
        votes.values.groupingBy { it }.eachCount()

    /**
     * Expulsa al jugador con más votos. Si hay empate en el primer puesto NO se expulsa a nadie
     * (wasTie = true) y [decideWinner] aplica la [TieBreakRule] configurada.
     */
    fun resolveElimination(votes: Map<String, String>): Elimination {
        val count = tally(votes)
        val max = count.values.maxOrNull() ?: return Elimination(null, wasTie = true, voteCount = count)
        val leaders = count.filterValues { it == max }.keys
        return if (leaders.size == 1) {
            Elimination(leaders.single(), wasTie = false, voteCount = count)
        } else {
            Elimination(null, wasTie = true, voteCount = count)
        }
    }

    /**
     * - Se expulsa a un impostor  -> ganan los civiles.
     * - Empate + NOBODY_SCORES    -> nadie gana la ronda.
     * - Cualquier otro caso       -> ganan los impostores (expulsado un civil, o empate + IMPOSTOR_ESCAPES).
     * Con varios impostores basta con expulsar a uno para que ganen los civiles.
     */
    fun decideWinner(elimination: Elimination, impostorIds: Set<String>, tieBreak: TieBreakRule): Team = when {
        elimination.eliminatedId != null && elimination.eliminatedId in impostorIds -> Team.CIVILIANS
        elimination.wasTie && tieBreak == TieBreakRule.NOBODY_SCORES -> Team.NONE
        else -> Team.IMPOSTORS
    }

    /**
     * ¿Acertó el impostor en su última oportunidad? Comparación sin mayúsculas ni tildes.
     */
    fun isCorrectGuess(guess: String?, word: String): Boolean =
        guess != null && guess.normalized() == word.normalized()

    private fun String.normalized(): String =
        java.text.Normalizer.normalize(trim().lowercase(), java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")

    /** Puntos de la ronda por jugador según [ScoringRules]. */
    fun pointsFor(
        players: List<Player>,
        impostorIds: Set<String>,
        votes: Map<String, String>,
        winner: Team,
        scoring: ScoringRules,
        /** Impostor expulsado que acertó la palabra (cobra el bonus de adivinar). */
        successfulGuesserId: String? = null,
    ): Map<String, Int> = players.associate { player ->
        val isImpostor = player.id in impostorIds
        var points = 0
        if (!isImpostor && winner == Team.CIVILIANS) points += scoring.civilianTeamWin
        if (isImpostor && winner == Team.IMPOSTORS) points += scoring.impostorSurvives
        if (player.id == successfulGuesserId) points += scoring.impostorGuessBonus
        // El bonus por acertar es individual: un civil que votó bien lo cobra aunque su equipo pierda.
        if (!isImpostor && votes[player.id] in impostorIds) points += scoring.correctVoteBonus
        player.id to points
    }

    /**
     * Cierra la ronda: devuelve la sesión con puntuaciones/historial actualizados y el resultado.
     * @param impostorGuess palabra elegida por el impostor expulsado en su última oportunidad, si la hubo.
     *   Si acierta, la victoria pasa a los impostores.
     */
    fun resolveRound(
        session: Session,
        round: RoundSetup,
        votes: Map<String, String>,
        impostorGuess: String? = null,
    ): Pair<Session, RoundOutcome> {
        val impostors = round.impostorIds
        val elimination = resolveElimination(votes)
        val votedWinner = decideWinner(elimination, impostors, session.config.tieBreak)
        val stolen = votedWinner == Team.CIVILIANS && isCorrectGuess(impostorGuess, round.word.word)
        val winner = if (stolen) Team.IMPOSTORS else votedWinner
        val points = pointsFor(
            players = session.players,
            impostorIds = impostors,
            votes = votes,
            winner = winner,
            scoring = session.config.scoring,
            successfulGuesserId = if (stolen) elimination.eliminatedId else null,
        )

        val outcome = RoundOutcome(
            roundNumber = round.number,
            category = round.word.category,
            word = round.word.word,
            impostorIds = impostors,
            votes = votes,
            voteCount = elimination.voteCount,
            eliminatedId = elimination.eliminatedId,
            wasTie = elimination.wasTie,
            winner = winner,
            pointsAwarded = points,
            explanation = explain(session, impostors, elimination, winner, stolen, impostorGuess),
            impostorGuess = impostorGuess,
        )
        val updated = session.copy(
            players = session.players.map { it.copy(score = it.score + (points[it.id] ?: 0)) },
            history = session.history + outcome,
        )
        return updated to outcome
    }

    /**
     * Ganadores de la partida: todos los que comparten la puntuación máxima.
     * DECISIÓN: el empate final se comparte en lugar de inventar un desempate (más justo en un party game).
     */
    fun winnersOf(players: List<Player>): Set<String> {
        val best = players.maxOfOrNull { it.score } ?: return emptySet()
        return players.filter { it.score == best }.map { it.id }.toSet()
    }

    private fun explain(
        session: Session,
        impostorIds: Set<String>,
        elimination: Elimination,
        winner: Team,
        stolen: Boolean,
        guess: String?,
    ): String {
        val impostorNames = impostorIds.joinToString { session.playerName(it) }
        val expelled = elimination.eliminatedId?.let { session.playerName(it) }
        return when {
            stolen ->
                "$expelled era impostor… ¡pero adivinó la palabra y roba la ronda!"
            winner == Team.CIVILIANS && guess != null ->
                "¡Pillado! $expelled era impostor y falló su última oportunidad (dijo «$guess»). Ganan los civiles."
            winner == Team.CIVILIANS ->
                "¡Pillado! $expelled era impostor. Ganan los civiles."
            elimination.wasTie && winner == Team.NONE ->
                "Empate en la votación: nadie es expulsado y la ronda queda nula. Impostor: $impostorNames."
            elimination.wasTie ->
                "Empate en la votación: nadie es expulsado y el impostor ($impostorNames) se escapa."
            else ->
                "$expelled era inocente. El impostor ($impostorNames) gana la ronda."
        }
    }
}
