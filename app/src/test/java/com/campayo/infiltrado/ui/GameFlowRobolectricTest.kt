package com.campayo.infiltrado.ui

import androidx.compose.ui.test.assertIsNotEnabled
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
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.campayo.infiltrado.MainActivity
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Tests de UI de extremo a extremo sobre la app REAL (Activity + ViewModel + Compose), ejecutados en
 * la JVM con Robolectric: no necesitan emulador y corren en el CI con cada push.
 * Los mismos escenarios existen como test instrumentado en `androidTest/GameFlowTest`.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w400dp-h840dp-xhdpi") // tamaño de un móvil real
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GameFlowRobolectricTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private lateinit var scenario: ActivityScenario<MainActivity>

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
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
        compose.waitUntil(timeoutMillis = 5_000) { exists("Ya hay un jugador llamado ana") }
    }

    @Test
    fun conMenosDeTresJugadoresNoSePuedeEmpezar() {
        addPlayers("Ana", "Bruno")
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Empezar partida"))
        compose.onNodeWithText("Empezar partida").assertExists()
        compose.onNode(hasText("Empezar partida") and hasClickAction()).assertIsNotEnabled()
    }

    @Test
    fun partidaCompletaDeUnaRonda() {
        addPlayers("Ana", "Bruno", "Carla")
        clickInLobby("Empezar partida")

        repeat(3) {
            compose.onNode(hasText("ver mi carta", substring = true)).performClick()
            compose.onNode(hasText("Ocultar", substring = true)).performClick()
        }

        compose.onNode(hasText("da su pista", substring = true)).assertExists()
        compose.onNode(hasText("Siguiente:", substring = true)).performClick()
        compose.onNodeWithText("Votar").performClick()

        // Ana→Bruno, Bruno→Ana, Carla→Ana: Ana queda expulsada.
        compose.onNodeWithText("Bruno").performClick()
        compose.onNodeWithText("Ana").performClick()
        compose.onNodeWithText("Ana").performClick()

        if (exists("ver opciones")) {
            compose.onNode(hasText("ver opciones", substring = true)).performClick()
            compose.onNode(hasText("¿Cuál era la palabra?", substring = true)).assertExists()
            compose.onAllNodes(hasClickAction() and !hasText("Abandonar"))[0].performClick()
        }

        compose.waitUntil(timeoutMillis = 5_000) { exists("La palabra era") }
        compose.onNodeWithText("Siguiente ronda").assertExists()
    }

    @Test
    fun abandonarVuelveAlLobbyConLosMismosJugadores() {
        addPlayers("Ana", "Bruno", "Carla")
        clickInLobby("Empezar partida")

        compose.onNodeWithText("Abandonar").performClick()
        compose.onAllNodes(hasText("Abandonar")).onLast().performClick()

        compose.waitUntil(timeoutMillis = 5_000) { exists("Jugadores (3/") }
    }
}
