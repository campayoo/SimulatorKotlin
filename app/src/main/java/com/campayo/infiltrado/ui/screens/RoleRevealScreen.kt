package com.campayo.infiltrado.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.campayo.infiltrado.domain.GameAction
import com.campayo.infiltrado.domain.GameState
import com.campayo.infiltrado.domain.Role
import com.campayo.infiltrado.domain.SecretCard

/**
 * Revelado privado. Dos sub-estados visuales según [GameState.RoleReveal.isCardVisible]:
 *  - oculta: "pasa el móvil a X" (seguro de enseñar a la mesa),
 *  - visible: la carta secreta del jugador actual.
 */
@Composable
fun RoleRevealScreen(state: GameState.RoleReveal, onAction: (GameAction) -> Unit) {
    val player = state.currentPlayer
    val total = state.session.players.size

    ScreenColumn {
        Text("Jugador ${state.currentIndex + 1} de $total", style = MaterialTheme.typography.labelLarge)
        LinearProgressIndicator(
            progress = { (state.currentIndex + 1f) / total },
            modifier = Modifier.fillMaxWidth(),
        )

        if (!state.isCardVisible) {
            Text("Pasa el móvil a", style = MaterialTheme.typography.titleMedium)
            Text(player.name, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
            Text(
                "Que nadie más mire la pantalla.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            PrimaryAction("Soy ${player.name}: ver mi carta", onClick = { onAction(GameAction.RevealCard) })
        } else {
            SecretCardView(state.currentCard)
            PrimaryAction(
                text = if (state.isLastPlayer) "Ocultar y empezar la ronda" else "Ocultar y pasar",
                onClick = { onAction(GameAction.HideCardAndPass) },
            )
        }
    }
}

@Composable
private fun SecretCardView(card: SecretCard) {
    val isImpostor = card.role == Role.IMPOSTOR
    val colors = if (isImpostor) {
        CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        )
    } else {
        CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        )
    }

    Card(colors = colors, modifier = Modifier.fillMaxWidth()) {
        Column(
            Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                if (isImpostor) "ERES EL IMPOSTOR" else "ERES CIVIL",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Black,
            )
            Text("Categoría: ${card.category}", style = MaterialTheme.typography.titleMedium)
            if (isImpostor) {
                Text(
                    card.hint?.let { "Pista: $it" } ?: "No conoces la palabra. ¡Disimula!",
                    textAlign = TextAlign.Center,
                )
            } else {
                Text(card.word.orEmpty(), style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold)
            }
            card.challenge?.let { challenge ->
                HorizontalDivider()
                Text("Reto: ${challenge.text}", textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
