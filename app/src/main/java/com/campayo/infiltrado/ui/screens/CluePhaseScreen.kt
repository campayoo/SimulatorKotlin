package com.campayo.infiltrado.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.campayo.infiltrado.domain.GameAction
import com.campayo.infiltrado.domain.GameState

/**
 * Fase de pistas/debate. La pantalla SOLO pinta [GameState.TurnOrClue.timer]: el conteo lo hace el
 * GameEngine con una coroutine. Aquí no hay LaunchedEffect ni delay: si la UI se recompone, se rota
 * la pantalla o se va a segundo plano, el reloj no se ve afectado.
 */
@Composable
fun CluePhaseScreen(state: GameState.TurnOrClue, onAction: (GameAction) -> Unit) {
    val timer = state.timer
    val lowTime = timer.remainingMillis <= 10_000L
    val timerColor = if (lowTime) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary

    ScreenColumn {
        Text("Categoría: ${state.round.word.category}", style = MaterialTheme.typography.titleMedium)

        Box(contentAlignment = Alignment.Center) {
            CircularProgressIndicator(
                progress = { timer.fractionRemaining },
                modifier = Modifier.size(200.dp),
                color = timerColor,
                strokeWidth = 10.dp,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    formatMillis(timer.remainingMillis),
                    style = MaterialTheme.typography.displayMedium,
                    fontWeight = FontWeight.Bold,
                    color = timerColor,
                )
                when {
                    timer.isExpired -> Text("¡Tiempo!", color = MaterialTheme.colorScheme.error)
                    !timer.isRunning -> Text("En pausa")
                }
            }
        }

        SpeakerCard(state, onNext = { onAction(GameAction.NextSpeaker) })

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            if (!timer.isExpired) {
                Box(Modifier.weight(1f)) {
                    SecondaryAction(
                        text = if (timer.isRunning) "Pausar" else "Reanudar",
                        onClick = { onAction(if (timer.isRunning) GameAction.PauseTimer else GameAction.ResumeTimer) },
                    )
                }
            }
            Box(Modifier.weight(1f)) {
                PrimaryAction("Votar", onClick = { onAction(GameAction.GoToVoting) })
            }
        }
    }
}

/** Quién da la pista ahora y quién va después. Es solo una guía: el grupo puede saltarla. */
@Composable
private fun SpeakerCard(state: GameState.TurnOrClue, onNext: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(
            Modifier.fillMaxWidth().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text("Vuelta ${state.lap} · da su pista", style = MaterialTheme.typography.labelLarge)
            Text(
                state.currentSpeaker.name,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )
            FilledTonalButton(onClick = onNext) { Text("Siguiente: ${state.nextSpeaker.name}") }
        }
    }
}
