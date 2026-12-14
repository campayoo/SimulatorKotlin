package com.campayo.infiltrado.domain

import kotlinx.serialization.Serializable

/*
 * Modelo de datos del juego "Infiltrado".
 *
 * Mecánica (pass-and-play en un único móvil):
 *  - Cada ronda se elige una palabra secreta de una categoría.
 *  - Los CIVILES ven la palabra. Los IMPOSTORES solo ven la categoría (y, opcionalmente, una pista vaga).
 *  - Por turnos, cada jugador da una pista en voz alta sin decir la palabra (fase con temporizador).
 *  - Todos votan a quién creen impostor. Se resuelve la ronda y se reparten puntos.
 *
 * Todo lo que vive en el estado es inmutable (data class + List/Map/Set de solo lectura) y @Serializable,
 * así una partida completa se puede guardar/restaurar como JSON.
 */

@Serializable
data class Player(
    val id: String,
    val name: String,
    val score: Int = 0,
)

@Serializable
enum class Role { CIVILIAN, IMPOSTOR }

@Serializable
enum class Team { CIVILIANS, IMPOSTORS, NONE }

/** Mini-reto opcional que recibe cada jugador junto a su rol (p. ej. "tu pista debe tener 3 palabras"). */
@Serializable
data class Challenge(
    val id: String,
    val text: String,
)

/** Entrada del mazo: palabra secreta + categoría + pista opcional para el impostor. */
@Serializable
data class WordCard(
    val category: String,
    val word: String,
    val impostorHint: String? = null,
)

/** Carta privada que ve cada jugador durante [GameState.RoleReveal]. */
@Serializable
data class SecretCard(
    val playerId: String,
    val role: Role,
    val category: String,
    /** null para los impostores: nunca deben ver la palabra. */
    val word: String?,
    /** Solo para impostores y solo si [GameConfig.impostorGetsHint]. */
    val hint: String?,
    val challenge: Challenge?,
)

/**
 * Qué pasa si en la votación hay empate en el primer puesto.
 *
 * DECISIÓN POR DEFECTO: [IMPOSTOR_ESCAPES]. Con empate nadie es expulsado y, como el grupo no ha
 * sabido señalar a nadie, los impostores ganan la ronda. Es la regla más habitual en juegos del género
 * y premia que los civiles se pongan de acuerdo. Cambiarla es tan fácil como tocar
 * [GameConfig.tieBreak]; la lógica está aislada en [GameRules.decideWinner].
 */
@Serializable
enum class TieBreakRule {
    /** Empate = nadie expulsado = ganan los impostores. */
    IMPOSTOR_ESCAPES,

    /** Empate = ronda nula: ningún equipo puntúa (solo cuentan los bonus por voto correcto). */
    NOBODY_SCORES,
}

@Serializable
data class ScoringRules(
    /** Puntos para cada civil cuando su equipo gana la ronda. */
    val civilianTeamWin: Int = 1,
    /** Bonus individual para un civil que votó a un impostor (gane o no su equipo). */
    val correctVoteBonus: Int = 1,
    /** Puntos para cada impostor si sobrevive a la votación. */
    val impostorSurvives: Int = 3,
    /** Extra para el impostor pillado que acierta la palabra en su última oportunidad. */
    val impostorGuessBonus: Int = 1,
)

@Serializable
data class GameConfig(
    val impostorCount: Int = 1,
    val clueSeconds: Int = 90,
    val totalRounds: Int = 3,
    val allowSelfVote: Boolean = false,
    val impostorGetsHint: Boolean = true,
    val challengesEnabled: Boolean = true,
    /** Si el tiempo llega a 0, se pasa solo a la votación. Si es false, el grupo decide cuándo. */
    val autoVoteOnTimeout: Boolean = true,
    val tieBreak: TieBreakRule = TieBreakRule.IMPOSTOR_ESCAPES,
    /**
     * Última oportunidad: si expulsan a un impostor, puede intentar adivinar la palabra entre 4 opciones.
     * Si acierta, "roba" la ronda: ganan los impostores (y él cobra [ScoringRules.impostorGuessBonus]).
     */
    val impostorLastChance: Boolean = true,
    /** Categorías del mazo que entran en juego. Vacío = todas. */
    val categories: Set<String> = emptySet(),
    val scoring: ScoringRules = ScoringRules(),
) {
    companion object {
        const val MIN_PLAYERS = 3
        const val MAX_PLAYERS = 12
        val CLUE_SECONDS_RANGE = 15..600
        val ROUNDS_RANGE = 1..20

        const val GUESS_OPTIONS = 4

        /** Siempre debe haber más civiles que impostores. */
        fun maxImpostorsFor(playerCount: Int): Int = ((playerCount - 1) / 2).coerceAtLeast(1)
    }
}

/** Datos fijos de una ronda, generados al empezarla. */
@Serializable
data class RoundSetup(
    val number: Int,
    val word: WordCard,
    /** Una carta por jugador, en el mismo orden que [Session.players]. */
    val cards: List<SecretCard>,
    val startingPlayerId: String,
) {
    // Propiedades calculadas (sin backing field): no se serializan.
    val impostorIds: Set<String>
        get() = cards.filter { it.role == Role.IMPOSTOR }.map { it.playerId }.toSet()

    fun cardOf(playerId: String): SecretCard = cards.first { it.playerId == playerId }
}

/** Resultado de una ronda; se acumula en [Session.history] y se puede exportar a JSON. */
@Serializable
data class RoundOutcome(
    val roundNumber: Int,
    val category: String,
    val word: String,
    val impostorIds: Set<String>,
    /** voterId -> targetId */
    val votes: Map<String, String>,
    /** targetId -> nº de votos */
    val voteCount: Map<String, Int>,
    val eliminatedId: String?,
    val wasTie: Boolean,
    val winner: Team,
    /** playerId -> puntos ganados en esta ronda */
    val pointsAwarded: Map<String, Int>,
    val explanation: String,
    /** Palabra que dijo el impostor expulsado en su última oportunidad (null si no la hubo). */
    val impostorGuess: String? = null,
)

@Serializable
data class TimerState(
    val totalMillis: Long,
    val remainingMillis: Long,
    val isRunning: Boolean,
) {
    val isExpired: Boolean get() = remainingMillis <= 0L

    /** Fracción restante 0f..1f para barras de progreso. */
    val fractionRemaining: Float
        get() = if (totalMillis <= 0L) 0f else (remainingMillis.toFloat() / totalMillis).coerceIn(0f, 1f)

    companion object {
        fun started(seconds: Int): TimerState {
            val millis = seconds * 1_000L
            return TimerState(totalMillis = millis, remainingMillis = millis, isRunning = true)
        }
    }
}

/** Todo lo que sobrevive entre rondas de una misma partida. */
@Serializable
data class Session(
    val players: List<Player>,
    val config: GameConfig,
    val deck: List<WordCard>,
    val challenges: List<Challenge>,
    val history: List<RoundOutcome> = emptyList(),
    /** Palabras ya jugadas, para no repetir mientras queden otras en el mazo. */
    val usedWords: Set<String> = emptySet(),
) {
    fun playerName(id: String?): String = players.firstOrNull { it.id == id }?.name ?: "—"

    /** Mazo efectivo según las categorías elegidas (si el filtro deja el mazo vacío, se usa entero). */
    val playableDeck: List<WordCard>
        get() = deck.filterByCategories(config.categories)

    val ranking: List<Player>
        get() = players.sortedWith(compareByDescending<Player> { it.score }.thenBy { it.name.lowercase() })
}

/** Preset guardable: grupo de jugadores + reglas + mazo de palabras + retos. */
@Serializable
data class GamePreset(
    val name: String,
    val playerNames: List<String> = emptyList(),
    val config: GameConfig = GameConfig(),
    val words: List<WordCard> = emptyList(),
    val challenges: List<Challenge> = emptyList(),
)

fun List<WordCard>.filterByCategories(categories: Set<String>): List<WordCard> =
    if (categories.isEmpty()) this else filter { it.category in categories }

fun List<WordCard>.categoryNames(): List<String> = map { it.category }.distinct().sorted()
