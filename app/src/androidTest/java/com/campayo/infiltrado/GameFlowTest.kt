package com.campayo.infiltrado

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Tests de extremo a extremo sobre la app real (Activity + ViewModel + Compose).
 * Se ejecutan en emulador o dispositivo: `./gradlew connectedDebugAndroidTest`.
 */
@RunWith(AndroidJUnit4::class)
class GameFlowTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private lateinit var scenario: ActivityScenario<MainActivity>

    @Before
    fun setUp() {
        // Partimos de una instalación limpia: sin último lobby ni presets guardados.
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        File(context.filesDir, "last_lobby.json").delete()
        File(context.filesDir, "presets").deleteRecursively()
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    @After
    fun tearDown() = scenario.close()

    private fun addPlayers(vararg names: String) = names.forEach { name ->
        compose.onNodeWithText("Nombre").performTextInput(name)
        compose.onNodeWithText("Añadir").performClick()
    }

    private fun clickInLobby(text: String) {
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(text))
        compose.onNodeWithText(text).performClick()
    }

    private fun exists(text: String) =
        compose.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun nombreDuplicadoMuestraAviso() {
        addPlayers("Ana", "ana")
        compose.waitUntil(timeoutMillis = 3_000) { exists("Ya hay un jugador llamado ana") }
    }

    @Test
    fun partidaCompletaDeUnaRonda() {
        addPlayers("Ana", "Bruno", "Carla")
        clickInLobby("Empezar partida")

        // Revelado: cada jugador mira su carta y la oculta.
        repeat(3) {
            compose.onNode(hasText("ver mi carta", substring = true)).performClick()
            compose.onNode(hasText("Ocultar", substring = true)).performClick()
        }

        // Fase de pistas: hay temporizador y turno de palabra.
        compose.onNode(hasText("da su pista", substring = true)).assertExists()
        compose.onNodeWithText("Votar").performClick()

        // Votación en orden: Ana→Bruno, Bruno→Ana, Carla→Ana. Ana queda expulsada.
        compose.onNodeWithText("Bruno").performClick()
        compose.onNodeWithText("Ana").performClick()
        compose.onNodeWithText("Ana").performClick()

        // Si Ana era la impostora, tiene su última oportunidad: elige cualquier opción.
        if (exists("ver opciones")) {
            compose.onNode(hasText("ver opciones", substring = true)).performClick()
            compose.onNode(hasText("¿Cuál era la palabra?", substring = true)).assertExists()
            compose.onAllNodes(hasClickAction() and !hasText("Abandonar"))[0].performClick()
        }

        compose.waitUntil(timeoutMillis = 3_000) { exists("La palabra era") }
        compose.onNodeWithText("Siguiente ronda").assertExists()
    }

    @Test
    fun abandonarVuelveAlLobbyConLosMismosJugadores() {
        addPlayers("Ana", "Bruno", "Carla")
        clickInLobby("Empezar partida")

        compose.onNodeWithText("Abandonar").performClick()
        compose.onAllNodes(hasText("Abandonar")).onLast().performClick() // botón del diálogo

        compose.waitUntil(timeoutMillis = 3_000) { exists("Empezar partida") || exists("Jugadores (3/") }
        compose.onNode(hasText("Jugadores (3/", substring = true)).assertExists()
    }
}
