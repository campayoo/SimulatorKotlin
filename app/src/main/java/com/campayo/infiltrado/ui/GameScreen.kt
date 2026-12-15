package com.campayo.infiltrado.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.campayo.infiltrado.domain.GameAction
import com.campayo.infiltrado.domain.GameEvent
import com.campayo.infiltrado.domain.GamePreset
import com.campayo.infiltrado.domain.GameState
import com.campayo.infiltrado.ui.screens.CluePhaseScreen
import com.campayo.infiltrado.ui.screens.FinalSummaryScreen
import com.campayo.infiltrado.ui.screens.ImpostorGuessScreen
import com.campayo.infiltrado.ui.screens.LobbyScreen
import com.campayo.infiltrado.ui.screens.RoleRevealScreen
import com.campayo.infiltrado.ui.screens.RoundResultScreen
import com.campayo.infiltrado.ui.screens.VotingScreen
import com.campayo.infiltrado.ui.theme.InfiltradoTheme

/** Punto de entrada con ViewModel: recoge estado/eventos y delega en el [GameScreen] sin estado. */
@Composable
fun GameRoute(viewModel: GameViewModel = viewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val presets by viewModel.savedPresets.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val haptics = LocalHapticFeedback.current

    // Eventos de un solo uso -> snackbar / vibración. Se recogen una vez por composición del route.
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is GameEvent.Rejected -> snackbar.showSnackbar(event.reason)
                GameEvent.TimerExpired -> {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    snackbar.showSnackbar("⏰ ¡Tiempo! A votar")
                }
                is GameEvent.RoundResolved -> haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            }
        }
    }
    LaunchedEffect(viewModel) {
        viewModel.messages.collect { snackbar.showSnackbar(it) }
    }

    GameScreen(
        state = state,
        savedPresets = presets,
        snackbarHostState = snackbar,
        onAction = viewModel::dispatch,
        onSavePreset = viewModel::saveCurrentAsPreset,
        onDeletePreset = viewModel::deletePreset,
        onImportPreset = viewModel::importPreset,
        onExportPreset = viewModel::exportPreset,
        exportHistory = viewModel::exportHistoryJson,
    )
}

/**
 * Pantalla raíz SIN lógica: solo traduce cada estado a su composable. El `when` es una expresión
 * sin `else`, así que es exhaustivo por compilación.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GameScreen(
    state: GameState,
    onAction: (GameAction) -> Unit,
    modifier: Modifier = Modifier,
    savedPresets: List<GamePreset> = emptyList(),
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onSavePreset: (String) -> Unit = {},
    onDeletePreset: (String) -> Unit = {},
    onImportPreset: (Uri) -> Unit = {},
    onExportPreset: (Uri, String) -> Unit = { _, _ -> },
    exportHistory: () -> String = { "[]" },
) {
    var confirmExit by rememberSaveable { mutableStateOf(false) }
    val inGame = state is GameState.InGame

    // Durante la partida: la pantalla no se apaga y "atrás" pide confirmación en vez de cerrar la app.
    val view = LocalView.current
    DisposableEffect(inGame) {
        view.keepScreenOn = inGame
        onDispose { view.keepScreenOn = false }
    }
    BackHandler(enabled = inGame) {
        if (state is GameState.FinalSummary) onAction(GameAction.BackToLobby) else confirmExit = true
    }

    Scaffold(
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            // En el lobby la cabecera es la propia pegatina "Infiltrado"; en partida, barra mínima.
            if (inGame) {
                TopAppBar(
                    title = { Text(titleFor(state), style = MaterialTheme.typography.titleLarge) },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                    actions = {
                        if (state !is GameState.FinalSummary) {
                            TextButton(onClick = { confirmExit = true }) { Text("Abandonar") }
                        }
                    },
                )
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            // Anima solo cuando cambia el TIPO de estado, no en cada tick del reloj.
            AnimatedContent(targetState = state, contentKey = { it::class }, label = "game-state") { s ->
                when (s) {
                    is GameState.Lobby -> LobbyScreen(
                        state = s,
                        savedPresets = savedPresets,
                        onAction = onAction,
                        onSavePreset = onSavePreset,
                        onDeletePreset = onDeletePreset,
                        onImportPreset = onImportPreset,
                        onExportPreset = onExportPreset,
                    )
                    is GameState.RoleReveal -> RoleRevealScreen(s, onAction)
                    is GameState.TurnOrClue -> CluePhaseScreen(s, onAction)
                    is GameState.Voting -> VotingScreen(s, onAction)
                    is GameState.ImpostorGuess -> ImpostorGuessScreen(s, onAction)
                    is GameState.RoundResult -> RoundResultScreen(s, onAction)
                    is GameState.FinalSummary -> FinalSummaryScreen(s, onAction, exportHistory)
                }
            }
        }
    }

    if (confirmExit) {
        AlertDialog(
            onDismissRequest = { confirmExit = false },
            title = { Text("¿Abandonar la partida?") },
            text = { Text("Se perderá el marcador y volveréis al lobby con los mismos jugadores.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmExit = false
                    onAction(GameAction.BackToLobby)
                }) { Text("Abandonar") }
            },
            dismissButton = { TextButton(onClick = { confirmExit = false }) { Text("Seguir jugando") } },
        )
    }
}

private fun titleFor(state: GameState): String = when (state) {
    is GameState.Lobby -> "Infiltrado"
    is GameState.RoleReveal -> "Ronda ${state.round.number} · Roles"
    is GameState.TurnOrClue -> "Ronda ${state.round.number} · Pistas"
    is GameState.Voting -> "Ronda ${state.round.number} · Votación"
    is GameState.ImpostorGuess -> "Ronda ${state.round.number} · Última oportunidad"
    is GameState.RoundResult -> "Ronda ${state.outcome.roundNumber} · Resultado"
    is GameState.FinalSummary -> "Fin de la partida"
}

// ------------------------------------------------------------------ Previews

@Preview(showBackground = true, name = "Lobby")
@Composable
private fun LobbyPreview() {
    InfiltradoTheme(darkTheme = false) { GameScreen(state = PreviewStates.lobby, onAction = {}) }
}

@Preview(showBackground = true, name = "Revelado")
@Composable
private fun RevealPreview() {
    InfiltradoTheme(darkTheme = false) { GameScreen(state = PreviewStates.revealVisible, onAction = {}) }
}

@Preview(showBackground = true, name = "Pistas")
@Composable
private fun CluePreview() {
    InfiltradoTheme(darkTheme = false) { GameScreen(state = PreviewStates.clue, onAction = {}) }
}

@Preview(showBackground = true, name = "Resultado")
@Composable
private fun ResultPreview() {
    InfiltradoTheme(darkTheme = false) { GameScreen(state = PreviewStates.result, onAction = {}) }
}
