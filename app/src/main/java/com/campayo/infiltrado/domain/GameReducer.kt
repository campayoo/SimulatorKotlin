package com.campayo.infiltrado.domain

import com.campayo.infiltrado.domain.GameState.FinalSummary
import com.campayo.infiltrado.domain.GameState.ImpostorGuess
import com.campayo.infiltrado.domain.GameState.InGame
import com.campayo.infiltrado.domain.GameState.Lobby
import com.campayo.infiltrado.domain.GameState.RoleReveal
import com.campayo.infiltrado.domain.GameState.RoundResult
import com.campayo.infiltrado.domain.GameState.TurnOrClue
import com.campayo.infiltrado.domain.GameState.Voting
import java.util.UUID
import kotlin.random.Random

/**
 * Función de transición PURA: (estado, acción) -> [Transition].
 *
 * - No conoce coroutines ni Android: es trivial de testear.
 * - La aleatoriedad (impostores, palabra, retos) y los ids se inyectan para tener tests deterministas.
 * - Toda acción que no tenga sentido en el estado actual devuelve [Transition.Invalid] con un motivo
 *   legible, en lugar de lanzar excepciones o cambiar el estado a medias.
 */
class GameReducer(
    private val random: Random = Random.Default,
    private val newId: () -> String = { UUID.randomUUID().toString() },
) {

    fun reduce(state: GameState, action: GameAction): Transition {
        // Abandonar la partida está permitido desde cualquier estado de juego.
        if (action is GameAction.BackToLobby && state is InGame) return backToLobby(state.session)

        return when (state) {
            is Lobby -> reduceLobby(state, action)
            is RoleReveal -> reduceRoleReveal(state, action)
            is TurnOrClue -> reduceClue(state, action)
            is Voting -> reduceVoting(state, action)
            is ImpostorGuess -> reduceGuess(state, action)
            is RoundResult -> reduceRoundResult(state, action)
            is FinalSummary -> reduceFinalSummary(state, action)
        }
    }

    // ---------------------------------------------------------------- Lobby

    private fun reduceLobby(state: Lobby, action: GameAction): Transition = when (action) {
        is GameAction.AddPlayer -> {
            val name = action.name.trim()
            when {
                name.isEmpty() -> invalid("El nombre no puede estar vacío")
                state.players.size >= GameConfig.MAX_PLAYERS -> invalid("Máximo ${GameConfig.MAX_PLAYERS} jugadores")
                state.players.any { it.name.equals(name, ignoreCase = true) } -> invalid("Ya hay un jugador llamado $name")
                else -> valid(state.copy(players = state.players + Player(id = newId(), name = name)))
            }
        }

        is GameAction.RemovePlayer -> {
            val remaining = state.players.filterNot { it.id == action.playerId }
            if (remaining.size == state.players.size) {
                invalid("Ese jugador no existe")
            } else {
                // Si al quitar jugadores sobran impostores, se ajusta solo para no dejar un lobby imposible.
                val maxImp = GameConfig.maxImpostorsFor(remaining.size)
                val config = state.config.copy(impostorCount = state.config.impostorCount.coerceAtMost(maxImp))
                valid(state.copy(players = remaining, config = config))
            }
        }

        is GameAction.UpdateConfig -> validateConfig(action.config, state.players.size)
            ?.let(::invalid)
            ?: valid(state.copy(config = action.config))

        is GameAction.LoadPreset -> {
            val preset = action.preset
            val players = preset.playerNames
                .map(String::trim).filter(String::isNotEmpty)
                .distinctBy(String::lowercase)
                .take(GameConfig.MAX_PLAYERS)
                .map { Player(id = newId(), name = it) }
            val deck = preset.words.ifEmpty { state.deck }
            val config = preset.config.copy(
                impostorCount = preset.config.impostorCount.coerceIn(1, GameConfig.maxImpostorsFor(players.size)),
                // Se descartan categorías que no existen en el mazo cargado.
                categories = preset.config.categories.intersect(deck.categoryNames().toSet()),
            )
            valid(
                Lobby(
                    players = players,
                    config = config,
                    presetName = preset.name,
                    deck = deck,
                    challenges = preset.challenges.ifEmpty { state.challenges },
                ),
            )
        }

        GameAction.StartGame -> when {
            state.players.size < GameConfig.MIN_PLAYERS ->
                invalid("Hacen falta al menos ${GameConfig.MIN_PLAYERS} jugadores")
            state.config.impostorCount * 2 >= state.players.size ->
                invalid("Demasiados impostores para ${state.players.size} jugadores")
            state.deck.filterByCategories(state.config.categories).isEmpty() ->
                invalid("No hay palabras en las categorías elegidas")
            else -> {
                val session = Session(
                    players = state.players.map { it.copy(score = 0) },
                    config = state.config,
                    deck = state.deck,
                    challenges = state.challenges,
                )
                valid(startRound(session, number = 1))
            }
        }

        else -> rejected(state, action)
    }

    /** Devuelve el motivo del error o null si la configuración es válida. */
    private fun validateConfig(config: GameConfig, playerCount: Int): String? = when {
        config.impostorCount < 1 -> "Tiene que haber al menos 1 impostor"
        playerCount >= GameConfig.MIN_PLAYERS && config.impostorCount > GameConfig.maxImpostorsFor(playerCount) ->
            "Con $playerCount jugadores el máximo es ${GameConfig.maxImpostorsFor(playerCount)} impostor(es)"
        config.clueSeconds !in GameConfig.CLUE_SECONDS_RANGE -> "Tiempo fuera de rango"
        config.totalRounds !in GameConfig.ROUNDS_RANGE -> "Número de rondas fuera de rango"
        else -> null
    }

    // ---------------------------------------------------------------- RoleReveal

    private fun reduceRoleReveal(state: RoleReveal, action: GameAction): Transition = when (action) {
        GameAction.RevealCard ->
            if (state.isCardVisible) invalid("La carta ya está visible")
            else valid(state.copy(isCardVisible = true))

        GameAction.HideCardAndPass -> when {
            // Obliga a que cada jugador vea su carta: evita que alguien pase sin enterarse de su rol.
            !state.isCardVisible -> invalid("${state.currentPlayer.name} aún no ha mirado su carta")
            state.isLastPlayer -> valid(
                TurnOrClue(
                    session = state.session,
                    round = state.round,
                    timer = TimerState.started(state.session.config.clueSeconds),
                ),
            )
            else -> valid(state.copy(currentIndex = state.currentIndex + 1, isCardVisible = false))
        }

        else -> rejected(state, action)
    }

    // ---------------------------------------------------------------- TurnOrClue

    private fun reduceClue(state: TurnOrClue, action: GameAction): Transition = when (action) {
        is GameAction.TimerTick -> {
            // Un tick tardío (llega justo tras pausar) se ignora sin error: no es culpa del usuario.
            if (!state.timer.isRunning || action.elapsedMillis <= 0L) {
                valid(state)
            } else {
                val remaining = (state.timer.remainingMillis - action.elapsedMillis).coerceAtLeast(0L)
                when {
                    remaining > 0L -> valid(state.copy(timer = state.timer.copy(remainingMillis = remaining)))
                    state.session.config.autoVoteOnTimeout ->
                        valid(Voting(state.session, state.round), listOf(GameEvent.TimerExpired))
                    else -> valid(
                        state.copy(timer = state.timer.copy(remainingMillis = 0L, isRunning = false)),
                        listOf(GameEvent.TimerExpired),
                    )
                }
            }
        }

        GameAction.PauseTimer ->
            if (!state.timer.isRunning) invalid("El temporizador ya está parado")
            else valid(state.copy(timer = state.timer.copy(isRunning = false)))

        GameAction.ResumeTimer -> when {
            state.timer.isRunning -> invalid("El temporizador ya está en marcha")
            state.timer.isExpired -> invalid("Se acabó el tiempo: pasad a la votación")
            else -> valid(state.copy(timer = state.timer.copy(isRunning = true)))
        }

        GameAction.NextSpeaker -> valid(state.copy(turn = state.turn + 1))

        GameAction.GoToVoting -> valid(Voting(state.session, state.round))

        else -> rejected(state, action)
    }

    // ---------------------------------------------------------------- Voting

    private fun reduceVoting(state: Voting, action: GameAction): Transition {
        if (action !is GameAction.CastVote) return rejected(state, action)
        val players = state.session.players
        val voter = players.firstOrNull { it.id == action.voterId }

        return when {
            voter == null -> invalid("Votante desconocido")
            action.voterId in state.votes -> invalid("${voter.name} ya ha votado")
            // Pass-and-play: se vota en orden para que el móvil recorra la mesa una sola vez.
            voter.id != state.currentVoter.id -> invalid("Ahora le toca votar a ${state.currentVoter.name}")
            players.none { it.id == action.targetId } -> invalid("Ese jugador no existe")
            !state.session.config.allowSelfVote && action.voterId == action.targetId ->
                invalid("No puedes votarte a ti mismo")
            else -> {
                val votes = state.votes + (action.voterId to action.targetId)
                val eliminated = GameRules.resolveElimination(votes).eliminatedId
                when {
                    votes.size < players.size ->
                        valid(state.copy(votes = votes, currentVoterIndex = state.currentVoterIndex + 1))
                    // Pillado un impostor y la regla está activa: antes de cerrar, su última oportunidad.
                    state.session.config.impostorLastChance && eliminated != null &&
                        eliminated in state.round.impostorIds ->
                        valid(
                            ImpostorGuess(
                                session = state.session,
                                round = state.round,
                                votes = votes,
                                impostorId = eliminated,
                                options = guessOptions(state.session, state.round.word),
                            ),
                        )
                    else -> resolve(state.session, state.round, votes, guess = null)
                }
            }
        }
    }

    // ---------------------------------------------------------------- ImpostorGuess

    private fun reduceGuess(state: ImpostorGuess, action: GameAction): Transition = when (action) {
        is GameAction.GuessWord ->
            if (action.word !in state.options) invalid("Elige una de las opciones")
            else resolve(state.session, state.round, state.votes, guess = action.word)

        else -> rejected(state, action)
    }

    private fun resolve(session: Session, round: RoundSetup, votes: Map<String, String>, guess: String?): Transition {
        val (updated, outcome) = GameRules.resolveRound(session, round, votes, guess)
        return valid(RoundResult(updated, outcome), listOf(GameEvent.RoundResolved(outcome)))
    }

    /**
     * La palabra correcta + señuelos. Se priorizan palabras de la MISMA categoría para que acertar
     * dependa de haber escuchado bien las pistas y no de descartar categorías.
     */
    private fun guessOptions(session: Session, word: WordCard): List<String> {
        val others = session.deck.filter { it.word != word.word }
        val sameCategory = others.filter { it.category == word.category }.shuffled(random)
        val rest = others.filter { it.category != word.category }.shuffled(random)
        val decoys = (sameCategory + rest).map { it.word }.distinct().take(GameConfig.GUESS_OPTIONS - 1)
        return (decoys + word.word).shuffled(random)
    }

    // ---------------------------------------------------------------- RoundResult / FinalSummary

    private fun reduceRoundResult(state: RoundResult, action: GameAction): Transition = when (action) {
        GameAction.NextRound ->
            if (state.isLastRound) valid(finalSummary(state.session))
            else valid(startRound(state.session, number = state.outcome.roundNumber + 1))

        GameAction.EndGame -> valid(finalSummary(state.session))

        else -> rejected(state, action)
    }

    private fun reduceFinalSummary(state: FinalSummary, action: GameAction): Transition = when (action) {
        GameAction.Rematch -> {
            // Revancha: mismos jugadores y reglas, marcador a 0. Se mantienen las palabras usadas para no repetir.
            val fresh = state.session.copy(
                players = state.session.players.map { it.copy(score = 0) },
                history = emptyList(),
            )
            valid(startRound(fresh, number = 1))
        }

        else -> rejected(state, action)
    }

    // ---------------------------------------------------------------- Helpers

    private fun startRound(session: Session, number: Int): RoleReveal {
        val deck = session.playableDeck.ifEmpty { session.deck }
        val unused = deck.filterNot { it.word in session.usedWords }
        // Mazo agotado: se recicla entero (y se reinicia el registro de palabras usadas).
        val recycled = unused.isEmpty()
        val word = (if (recycled) deck else unused).random(random)
        val usedWords = if (recycled) setOf(word.word) else session.usedWords + word.word

        val impostorIds = session.players.shuffled(random)
            .take(session.config.impostorCount)
            .map { it.id }
            .toSet()
        val challenges = if (session.config.challengesEnabled) session.challenges.shuffled(random) else emptyList()

        val cards = session.players.mapIndexed { index, player ->
            val isImpostor = player.id in impostorIds
            SecretCard(
                playerId = player.id,
                role = if (isImpostor) Role.IMPOSTOR else Role.CIVILIAN,
                category = word.category,
                word = if (isImpostor) null else word.word,
                hint = if (isImpostor && session.config.impostorGetsHint) word.impostorHint else null,
                challenge = challenges.getOrNull(index % challenges.size.coerceAtLeast(1)),
            )
        }
        // Empieza a dar pistas un jugador distinto en cada ronda (rotación).
        val starter = session.players[(number - 1) % session.players.size]

        return RoleReveal(
            session = session.copy(usedWords = usedWords),
            round = RoundSetup(number = number, word = word, cards = cards, startingPlayerId = starter.id),
        )
    }

    private fun finalSummary(session: Session) = FinalSummary(
        session = session,
        ranking = session.ranking,
        winnerIds = GameRules.winnersOf(session.players),
    )

    private fun backToLobby(session: Session): Transition = valid(
        Lobby(
            players = session.players.map { it.copy(score = 0) },
            config = session.config,
            deck = session.deck,
            challenges = session.challenges,
        ),
    )

    private fun valid(state: GameState, events: List<GameEvent> = emptyList()) = Transition.Valid(state, events)
    private fun invalid(reason: String) = Transition.Invalid(reason)
    private fun rejected(state: GameState, action: GameAction) =
        Transition.Invalid("Acción ${action::class.simpleName} no permitida en ${state::class.simpleName}")
}
