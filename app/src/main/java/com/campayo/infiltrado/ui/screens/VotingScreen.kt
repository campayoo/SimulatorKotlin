package com.campayo.infiltrado.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.campayo.infiltrado.domain.GameAction
import com.campayo.infiltrado.domain.GameState
import com.campayo.infiltrado.domain.Player
import com.campayo.infiltrado.ui.components.PlayerAvatar
import com.campayo.infiltrado.ui.components.sticker
import com.campayo.infiltrado.ui.theme.GameTheme

/**
 * Votación pass-and-play: el móvil va pasando y cada jugador toca a quién expulsar.
 * Los votos anteriores NO se muestran para no condicionar a los siguientes.
 * La UI ya oculta el autovoto si la regla lo prohíbe, pero el reducer también lo valida.
 */
@Composable
fun VotingScreen(state: GameState.Voting, onAction: (GameAction) -> Unit) {
    val voter = state.currentVoter
    val total = state.session.players.size
    val colors = GameTheme.colors

    ScreenColumn {
        Text("Voto ${state.votes.size + 1} de $total", style = MaterialTheme.typography.labelLarge, color = colors.inkSoft)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PlayerAvatar(voter.name, size = 56.dp)
            Column {
                Text("Turno de", style = MaterialTheme.typography.bodyMedium, color = colors.inkSoft)
                Text(voter.name, style = MaterialTheme.typography.headlineLarge)
            }
        }
        Text(
            "¿Quién es el impostor? Toca a un jugador.",
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
        )

        // Rejilla de 2 columnas hecha a mano (dentro de un scroll vertical no se puede anidar una LazyGrid).
        state.candidatesFor(voter.id).chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEach { candidate ->
                    CandidateTile(
                        player = candidate,
                        isSelf = candidate.id == voter.id,
                        onClick = { onAction(GameAction.CastVote(voterId = voter.id, targetId = candidate.id)) },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (pair.size == 1) Column(Modifier.weight(1f)) {}
            }
        }
    }
}

@Composable
private fun CandidateTile(player: Player, isSelf: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .padding(end = 5.dp, bottom = 5.dp)
            .sticker()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 16.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PlayerAvatar(player.name, size = 52.dp)
        Text(
            if (isSelf) "${player.name} (yo)" else player.name,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
    }
}
