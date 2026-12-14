package com.campayo.infiltrado.ui.screens

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import com.campayo.infiltrado.domain.GameAction
import com.campayo.infiltrado.domain.GameState

/**
 * Votación pass-and-play: el móvil va pasando y cada jugador elige a quién expulsar.
 * Los votos anteriores NO se muestran para no condicionar a los siguientes.
 * La UI ya oculta el autovoto si la regla lo prohíbe, pero el reducer también lo valida.
 */
@Composable
fun VotingScreen(state: GameState.Voting, onAction: (GameAction) -> Unit) {
    val voter = state.currentVoter
    val total = state.session.players.size

    ScreenColumn {
        Text("Voto ${state.votes.size + 1} de $total", style = MaterialTheme.typography.labelLarge)
        LinearProgressIndicator(
            progress = { state.votes.size.toFloat() / total },
            modifier = Modifier.fillMaxWidth(),
        )
        Text("Turno de", style = MaterialTheme.typography.titleMedium)
        Text(voter.name, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
        Text("¿Quién es el impostor?", style = MaterialTheme.typography.titleMedium)

        state.candidatesFor(voter.id).forEach { candidate ->
            OutlinedButton(
                onClick = { onAction(GameAction.CastVote(voterId = voter.id, targetId = candidate.id)) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (candidate.id == voter.id) "${candidate.name} (yo)" else candidate.name)
            }
        }
    }
}
