package com.campayo.infiltrado.domain

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Motor del juego: envuelve el [GameReducer] puro y añade lo que tiene efectos:
 *  - el estado observable ([state], un StateFlow),
 *  - los eventos de un solo uso ([events], un SharedFlow),
 *  - el temporizador, como un [Job] de coroutine cancelable.
 *
 * No depende de Android: el ViewModel le pasa `viewModelScope` y los tests un TestScope,
 * con lo que la cuenta atrás se puede probar con tiempo virtual.
 *
 * @param clock reloj monotónico en ms. Se mide el tiempo REAL entre ticks en lugar de restar
 *   `tickMillis` a ciegas, así el retraso acumulado de `delay` no desajusta la cuenta atrás.
 */
class GameEngine(
    private val scope: CoroutineScope,
    private val reducer: GameReducer = GameReducer(),
    initialState: GameState = GameState.Lobby(),
    private val clock: () -> Long = { System.nanoTime() / 1_000_000L },
    private val tickMillis: Long = DEFAULT_TICK_MILLIS,
) {
    private val _state = MutableStateFlow(initialState)
    val state: StateFlow<GameState> = _state.asStateFlow()

    // extraBufferCapacity: tryEmit nunca suspende ni se pierde aunque la UI tarde un frame en recoger.
    private val _events = MutableSharedFlow<GameEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<GameEvent> = _events.asSharedFlow()

    private val lock = Any()

    /** Único job de temporizador vivo. Solo se toca dentro de [lock]. */
    private var timerJob: Job? = null

    init {
        // Si se arranca desde un estado restaurado con el reloj en marcha, se reengancha el ticker.
        syncTimer(initialState)
    }

    /**
     * Punto de entrada único para cambiar el estado. Devuelve true si la acción fue válida.
     * Las acciones inválidas NO tocan el estado: se notifican como [GameEvent.Rejected].
     */
    fun dispatch(action: GameAction): Boolean {
        val transition = synchronized(lock) {
            val result = reducer.reduce(_state.value, action)
            if (result is Transition.Valid) {
                _state.value = result.state
                syncTimer(result.state)
            }
            result
        }
        when (transition) {
            is Transition.Valid -> transition.events.forEach { _events.tryEmit(it) }
            is Transition.Invalid -> _events.tryEmit(GameEvent.Rejected(transition.reason))
        }
        return transition is Transition.Valid
    }

    /** Cancela el temporizador (p. ej. al destruir el ViewModel si el scope no es el suyo). */
    fun close() = synchronized(lock) {
        timerJob?.cancel()
        timerJob = null
    }

    /**
     * Regla de oro del temporizador: debe haber UN ticker vivo si y solo si el estado es
     * TurnOrClue con el reloj en marcha. Se llama tras cada transición válida, así que pausar,
     * avanzar a votación, abandonar o expirar cancelan el job automáticamente y nunca quedan
     * coroutines huérfanas ni tiempo contado durante una pausa.
     */
    private fun syncTimer(state: GameState) {
        val shouldRun = state is GameState.TurnOrClue && state.timer.isRunning
        if (shouldRun) {
            if (timerJob?.isActive != true) timerJob = scope.launch { runTicker() }
        } else {
            timerJob?.cancel()
            timerJob = null
        }
    }

    private suspend fun runTicker() {
        var last = clock() // al reanudar se toma una marca nueva: la pausa no descuenta tiempo
        while (currentCoroutineContext().isActive) {
            val remaining = (state.value as? GameState.TurnOrClue)?.timer?.remainingMillis ?: return
            // El último tramo se espera exacto para no pasarse del cero.
            delay(remaining.coerceIn(1L, tickMillis))
            val now = clock()
            val elapsed = now - last
            last = now
            // Si este tick provoca un cambio de estado (expiración), syncTimer cancela este mismo job
            // y el bucle termina en la siguiente comprobación de isActive.
            dispatch(GameAction.TimerTick(elapsed))
        }
    }

    companion object {
        const val DEFAULT_TICK_MILLIS = 100L
    }
}
