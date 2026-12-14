package com.campayo.infiltrado.domain

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Máquina de estados del juego. Es EXHAUSTIVA: la UI hace `when (state)` sin rama `else`,
 * así que añadir un estado nuevo rompe la compilación hasta que todas las pantallas lo contemplen.
 *
 * Diagrama de transiciones válidas (las aplica [GameReducer]; cualquier otra se rechaza):
 *
 *   Lobby ──StartGame──▶ RoleReveal ──(último jugador oculta su carta)──▶ TurnOrClue
 *                             ▲                                              │
 *                             │                          GoToVoting / tiempo agotado
 *                             │                                              ▼
 *   FinalSummary ◀─EndGame/última ronda─ RoundResult ◀──(último voto)── Voting
 *        │                                    ▲                            │ (expulsado = impostor
 *        │                                    └──GuessWord── ImpostorGuess ◀┘  y última oportunidad on)
 *        │   └──Rematch──▶ RoleReveal (ronda 1, mismos jugadores, puntos a 0)
 *        └──BackToLobby──▶ Lobby          (BackToLobby se acepta desde cualquier estado en partida)
 */
@Serializable
sealed interface GameState {

    @Serializable
    @SerialName("lobby")
    data class Lobby(
        val players: List<Player> = emptyList(),
        val config: GameConfig = GameConfig(),
        val presetName: String = "",
        val deck: List<WordCard> = emptyList(),
        val challenges: List<Challenge> = emptyList(),
    ) : GameState {
        val availableCategories: List<String> get() = deck.categoryNames()

        val canStart: Boolean
            get() = players.size >= GameConfig.MIN_PLAYERS &&
                config.impostorCount * 2 < players.size &&
                deck.filterByCategories(config.categories).isNotEmpty()
    }

    /** Estados con partida en curso: todos llevan la [Session]. */
    @Serializable
    sealed interface InGame : GameState {
        val session: Session
    }

    /** Revelado privado: el móvil pasa de mano en mano, cada jugador mira su carta y la oculta. */
    @Serializable
    @SerialName("role_reveal")
    data class RoleReveal(
        override val session: Session,
        val round: RoundSetup,
        val currentIndex: Int = 0,
        val isCardVisible: Boolean = false,
    ) : InGame {
        val currentPlayer: Player get() = session.players[currentIndex]
        val currentCard: SecretCard get() = round.cardOf(currentPlayer.id)
        val isLastPlayer: Boolean get() = currentIndex == session.players.lastIndex
    }

    /** Ronda de pistas/debate con cuenta atrás. El temporizador vive en el estado, no en la UI. */
    @Serializable
    @SerialName("turn_or_clue")
    data class TurnOrClue(
        override val session: Session,
        val round: RoundSetup,
        val timer: TimerState,
        /** Nº de pistas ya dadas. El orden empieza en [RoundSetup.startingPlayerId] y da vueltas a la mesa. */
        val turn: Int = 0,
    ) : InGame {
        /** Orden de palabra de esta ronda: rotado para que empiece el jugador inicial. */
        val speakingOrder: List<Player>
            get() {
                val players = session.players
                val start = players.indexOfFirst { it.id == round.startingPlayerId }.coerceAtLeast(0)
                return players.drop(start) + players.take(start)
            }
        val currentSpeaker: Player get() = speakingOrder[turn % speakingOrder.size]
        val nextSpeaker: Player get() = speakingOrder[(turn + 1) % speakingOrder.size]
        /** Vuelta actual (1, 2, ...). */
        val lap: Int get() = turn / speakingOrder.size + 1
    }

    /** Votación por turnos (pass-and-play): vota el jugador en [currentVoterIndex]. */
    @Serializable
    @SerialName("voting")
    data class Voting(
        override val session: Session,
        val round: RoundSetup,
        val currentVoterIndex: Int = 0,
        /** voterId -> targetId */
        val votes: Map<String, String> = emptyMap(),
    ) : InGame {
        val currentVoter: Player get() = session.players[currentVoterIndex]

        fun candidatesFor(voterId: String): List<Player> =
            if (session.config.allowSelfVote) session.players
            else session.players.filter { it.id != voterId }
    }

    /**
     * Última oportunidad: el impostor expulsado elige la palabra entre [options].
     * El móvil se le pasa SOLO a él ([impostorId]).
     */
    @Serializable
    @SerialName("impostor_guess")
    data class ImpostorGuess(
        override val session: Session,
        val round: RoundSetup,
        val votes: Map<String, String>,
        val impostorId: String,
        val options: List<String>,
    ) : InGame {
        val impostor: Player get() = session.players.first { it.id == impostorId }
    }

    @Serializable
    @SerialName("round_result")
    data class RoundResult(
        override val session: Session,
        val outcome: RoundOutcome,
    ) : InGame {
        val isLastRound: Boolean get() = outcome.roundNumber >= session.config.totalRounds
    }

    @Serializable
    @SerialName("final_summary")
    data class FinalSummary(
        override val session: Session,
        val ranking: List<Player>,
        /** Puede haber varios ganadores: el empate a puntos se comparte (decisión documentada en GameRules). */
        val winnerIds: Set<String>,
    ) : InGame
}

/** Intenciones que puede lanzar la UI (o el temporizador). El reducer decide si son válidas. */
sealed interface GameAction {
    // Lobby
    data class AddPlayer(val name: String) : GameAction
    data class RemovePlayer(val playerId: String) : GameAction
    data class UpdateConfig(val config: GameConfig) : GameAction
    data class LoadPreset(val preset: GamePreset) : GameAction
    data object StartGame : GameAction

    // RoleReveal
    data object RevealCard : GameAction
    data object HideCardAndPass : GameAction

    // TurnOrClue
    data object PauseTimer : GameAction
    data object ResumeTimer : GameAction
    /** La emite SOLO el [GameEngine]; lleva el tiempo real transcurrido desde el último tick. */
    data class TimerTick(val elapsedMillis: Long) : GameAction
    /** Pasa el turno de pista al siguiente jugador (ayuda visual; no afecta a la puntuación). */
    data object NextSpeaker : GameAction
    data object GoToVoting : GameAction

    // Voting
    data class CastVote(val voterId: String, val targetId: String) : GameAction

    // ImpostorGuess
    data class GuessWord(val word: String) : GameAction

    // RoundResult / FinalSummary
    data object NextRound : GameAction
    data object EndGame : GameAction
    data object Rematch : GameAction
    data object BackToLobby : GameAction
}

/** Eventos de un solo uso (snackbars, vibración...). Van por SharedFlow, no forman parte del estado. */
sealed interface GameEvent {
    data class Rejected(val reason: String) : GameEvent
    data object TimerExpired : GameEvent
    data class RoundResolved(val outcome: RoundOutcome) : GameEvent
}

/** Resultado de aplicar una acción: o un estado nuevo válido, o un rechazo con motivo legible. */
sealed interface Transition {
    data class Valid(val state: GameState, val events: List<GameEvent> = emptyList()) : Transition
    data class Invalid(val reason: String) : Transition
}
