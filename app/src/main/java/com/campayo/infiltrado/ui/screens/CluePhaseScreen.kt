package com.campayo.infiltrado.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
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
        Text(
            "Empieza ${state.session.playerName(state.round.startingPlayerId)} y seguid en orden.",
            style = MaterialTheme.typography.bodyLarge,
        )

        Box(contentAlignment = Alignment.Center) {
            CircularProgressIndicator(
                progress = { timer.fractionRemaining },
                modifier = Modifier.size(220.dp),
                color = timerColor,
                strokeWidth = 10.dp,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
            )
            Text(
                formatMillis(timer.remainingMillis),
                style = MaterialTheme.typography.displayLarge,
                fontWeight = FontWeight.Bold,
                color = timerColor,
            )
        }

        when {
            timer.isExpired -> Text("¡Se acabó el tiempo!", style = MaterialTheme.typography.titleLarge)
            !timer.isRunning -> Text("En pausa", style = MaterialTheme.typography.titleLarge)
        }

        if (!timer.isExpired) {
            SecondaryAction(
                text = if (timer.isRunning) "Pausar" else "Reanudar",
                onClick = { onAction(if (timer.isRunning) GameAction.PauseTimer else GameAction.ResumeTimer) },
            )
        }
        PrimaryAction("Ir a la votación", onClick = { onAction(GameAction.GoToVoting) })
    }
}
