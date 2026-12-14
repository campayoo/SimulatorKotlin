package com.campayo.infiltrado.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.campayo.infiltrado.domain.GameAction
import com.campayo.infiltrado.domain.GameState
import com.campayo.infiltrado.domain.Team

@Composable
fun FinalSummaryScreen(
    state: GameState.FinalSummary,
    onAction: (GameAction) -> Unit,
    exportHistory: () -> String,
) {
    val session = state.session
    val clipboard = LocalClipboardManager.current
    val winners = state.ranking.filter { it.id in state.winnerIds }.joinToString { it.name }

    ScreenColumn(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("🏆", style = MaterialTheme.typography.displayMedium)
        Text(
            if (state.winnerIds.size > 1) "Empate: $winners" else "Gana $winners",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
        )

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionTitle("Clasificación")
                state.ranking.forEachIndexed { index, player ->
                    ScoreLine(
                        left = "${index + 1}. ${player.name}",
                        right = "${player.score} pts",
                        emphasize = player.id in state.winnerIds,
                    )
                }
                SectionTitle("Rondas")
                session.history.forEach { round ->
                    val who = when (round.winner) {
                        Team.CIVILIANS -> "civiles"
                        Team.IMPOSTORS -> "impostor"
                        Team.NONE -> "nula"
                    }
                    ScoreLine(left = "R${round.roundNumber} · ${round.word}", right = who)
                }
            }
        }

        PrimaryAction("Revancha (mismos jugadores)", onClick = { onAction(GameAction.Rematch) })
        SecondaryAction("Volver al lobby", onClick = { onAction(GameAction.BackToLobby) })
        TextButton(onClick = { clipboard.setText(AnnotatedString(exportHistory())) }) {
            Text("Copiar historial (JSON)")
        }
    }
}
