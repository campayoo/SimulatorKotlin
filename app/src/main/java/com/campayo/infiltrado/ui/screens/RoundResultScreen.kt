package com.campayo.infiltrado.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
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
import com.campayo.infiltrado.domain.Team

@Composable
fun RoundResultScreen(state: GameState.RoundResult, onAction: (GameAction) -> Unit) {
    val outcome = state.outcome
    val session = state.session

    ScreenColumn(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            when (outcome.winner) {
                Team.CIVILIANS -> "Ganan los civiles"
                Team.IMPOSTORS -> "Gana el impostor"
                Team.NONE -> "Ronda nula"
            },
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
        )
        Text(outcome.explanation, textAlign = TextAlign.Center)
        outcome.impostorGuess?.let { guess ->
            Text("Última oportunidad: dijo «$guess»", style = MaterialTheme.typography.bodyMedium)
        }
        Text(
            "La palabra era «${outcome.word}» (${outcome.category})",
            style = MaterialTheme.typography.titleMedium,
        )

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionTitle("Votos")
                session.players.forEach { player ->
                    val votes = outcome.voteCount[player.id] ?: 0
                    val tag = if (player.id in outcome.impostorIds) "  · impostor" else ""
                    ScoreLine(left = player.name + tag, right = "$votes voto(s)")
                }
                SectionTitle("Marcador")
                session.ranking.forEach { player ->
                    val gained = outcome.pointsAwarded[player.id] ?: 0
                    ScoreLine(left = player.name, right = "${player.score}  (+$gained)")
                }
            }
        }

        PrimaryAction(
            text = if (state.isLastRound) "Ver clasificación final" else "Siguiente ronda",
            onClick = { onAction(GameAction.NextRound) },
        )
        if (!state.isLastRound) {
            SecondaryAction("Terminar partida ahora", onClick = { onAction(GameAction.EndGame) })
        }
    }
}

@Composable
internal fun ScoreLine(left: String, right: String, emphasize: Boolean = false) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(left, modifier = Modifier.weight(1f), fontWeight = if (emphasize) FontWeight.Bold else null)
        Text(right, fontWeight = if (emphasize) FontWeight.Bold else FontWeight.Medium)
    }
}
