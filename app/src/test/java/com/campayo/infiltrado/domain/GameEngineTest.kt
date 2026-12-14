package com.campayo.infiltrado.domain

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tests del temporizador con tiempo VIRTUAL: `advanceTimeBy` avanza el reloj del TestScheduler,
 * y el motor usa ese mismo reloj, así que 30 s de partida se prueban en milisegundos reales.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class GameEngineTest {

    private val seconds = 30

    /** Crea un motor ya situado en TurnOrClue con el reloj en marcha. */
    private fun TestScope.engineInCluePhase(autoVote: Boolean = true): GameEngine {
        val reducer = testReducer()
        val config = GameConfig(clueSeconds = seconds, autoVoteOnTimeout = autoVote)
        val reveal = reducer.reduce(reducer.lobbyWith("Ana", "Bruno", "Carla", config = config), GameAction.StartGame)
            .valid() as GameState.RoleReveal
        val clue = reducer.revealAll(reveal)
        // backgroundScope: si algo fallara, el ticker no impediría que runTest termine.
        return GameEngine(
            scope = backgroundScope,
            reducer = reducer,
            initialState = clue,
            clock = { testScheduler.currentTime },
        )
    }

    private val GameEngine.clue get() = state.value as GameState.TurnOrClue

    @Test
    fun `la cuenta atras descuenta el tiempo transcurrido`() = runTest {
        val engine = engineInCluePhase()

        advanceTimeBy(10_000)
        runCurrent()

        assertEquals(20_000L, engine.clue.timer.remainingMillis)
        assertTrue(engine.clue.timer.isRunning)
    }

    @Test
    fun `al expirar pasa a votacion y emite TimerExpired`() = runTest {
        val engine = engineInCluePhase(autoVote = true)
        val events = mutableListOf<GameEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { engine.events.toList(events) }

        advanceTimeBy(seconds * 1_000L + 1)
        runCurrent()

        assertTrue(engine.state.value is GameState.Voting)
        assertTrue(GameEvent.TimerExpired in events)
    }

    @Test
    fun `sin autovoto el reloj se queda a cero y parado`() = runTest {
        val engine = engineInCluePhase(autoVote = false)

        advanceTimeBy(seconds * 1_000L + 500)
        runCurrent()

        assertEquals(0L, engine.clue.timer.remainingMillis)
        assertFalse(engine.clue.timer.isRunning)
        // Reanudar con el tiempo agotado es una transición inválida.
        assertFalse(engine.dispatch(GameAction.ResumeTimer))
    }

    @Test
    fun `pausar congela el tiempo y reanudar continua desde ahi`() = runTest {
        val engine = engineInCluePhase()

        advanceTimeBy(5_000); runCurrent()
        assertTrue(engine.dispatch(GameAction.PauseTimer))
        val frozen = engine.clue.timer.remainingMillis

        advanceTimeBy(60_000); runCurrent() // mucho más que el total: si contara, habría expirado
        assertEquals(frozen, engine.clue.timer.remainingMillis)
        assertTrue(engine.state.value is GameState.TurnOrClue)

        assertTrue(engine.dispatch(GameAction.ResumeTimer))
        advanceTimeBy(5_000); runCurrent()
        assertEquals(frozen - 5_000, engine.clue.timer.remainingMillis)
    }

    @Test
    fun `salir de la fase de pistas cancela el ticker`() = runTest {
        val engine = engineInCluePhase()
        advanceTimeBy(1_000); runCurrent()

        assertTrue(engine.dispatch(GameAction.GoToVoting))
        val voting = engine.state.value

        // Si el job siguiera vivo enviaría TimerTick, que en Voting es inválido y cambiaría... nada,
        // pero emitiría Rejected. Comprobamos que el estado no cambia y no hay rechazos.
        val events = mutableListOf<GameEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { engine.events.toList(events) }
        advanceTimeBy(60_000); runCurrent()

        assertEquals(voting, engine.state.value)
        assertTrue(events.none { it is GameEvent.Rejected })
    }

    @Test
    fun `las acciones invalidas no cambian el estado y se notifican`() = runTest {
        val engine = engineInCluePhase()
        val events = mutableListOf<GameEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { engine.events.toList(events) }
        val before = engine.state.value

        assertFalse(engine.dispatch(GameAction.Rematch))

        assertEquals(before, engine.state.value)
        assertTrue(events.single() is GameEvent.Rejected)
    }
}
