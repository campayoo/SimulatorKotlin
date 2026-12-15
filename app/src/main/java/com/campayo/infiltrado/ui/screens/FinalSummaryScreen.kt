package com.campayo.infiltrado.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.campayo.infiltrado.domain.GameAction
import com.campayo.infiltrado.domain.GameState
import com.campayo.infiltrado.domain.Player
import com.campayo.infiltrado.domain.Team
import com.campayo.infiltrado.ui.components.Badge
import com.campayo.infiltrado.ui.components.PlayerAvatar
import com.campayo.infiltrado.ui.components.PlayerRow
import com.campayo.infiltrado.ui.components.StickerCard
import com.campayo.infiltrado.ui.components.sticker
import com.campayo.infiltrado.ui.theme.GameTheme

@Composable
fun FinalSummaryScreen(
    state: GameState.FinalSummary,
    onAction: (GameAction) -> Unit,
    exportHistory: () -> String,
) {
    val session = state.session
    val clipboard = LocalClipboardManager.current
    val colors = GameTheme.colors
    val winners = state.ranking.filter { it.id in state.winnerIds }.joinToString { it.name }

    ScreenColumn(verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)) {
        Text(
            if (state.winnerIds.size > 1) "Empate en lo más alto" else "¡Gana $winners!",
            style = MaterialTheme.typography.headlineLarge,
            textAlign = TextAlign.Center,
        )
        if (state.winnerIds.size > 1) {
            Text(winners, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        }

        Podium(state.ranking.take(3))

        StickerCard(Modifier.fillMaxWidth()) {
            SectionTitle("Clasificación")
            state.ranking.forEachIndexed { index, player ->
                PlayerRow(player.name, label = "${index + 1}. ${player.name}") {
                    Text(pointsLabel(player.score), style = MaterialTheme.typography.titleMedium)
                }
            }
            SectionTitle("Rondas")
            session.history.forEach { round ->
                val (label, fill, text) = when (round.winner) {
                    Team.CIVILIANS -> Triple("civiles", colors.civil, colors.onCivil)
                    Team.IMPOSTORS -> Triple("impostor", colors.impostor, colors.onImpostor)
                    Team.NONE -> Triple("nula", colors.sticker, colors.ink)
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "R${round.roundNumber} · ${round.word}",
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f),
                    )
                    Badge(label, fill = fill, textColor = text)
                }
            }
        }

        PrimaryAction("Revancha (mismos jugadores)", onClick = { onAction(GameAction.Rematch) })
        SecondaryAction("Volver al lobby", onClick = { onAction(GameAction.BackToLobby) })
        TextButton(onClick = { clipboard.setText(AnnotatedString(exportHistory())) }) {
            Text("Copiar historial (JSON)", color = colors.inkSoft)
        }
    }
}

/** Podio 2-1-3 con escalones de distinta altura; el primero, en amarillo. */
@Composable
private fun Podium(top: List<Player>) {
    if (top.isEmpty()) return
    val colors = GameTheme.colors
    // Orden visual clásico: segundo, primero, tercero.
    val slots = listOfNotNull(top.getOrNull(1)?.let { it to 2 }, top[0] to 1, top.getOrNull(2)?.let { it to 3 })
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.Bottom,
    ) {
        slots.forEach { (player, place) ->
            val height = when (place) {
                1 -> 120.dp
                2 -> 86.dp
                else -> 62.dp
            }
            val fill = if (place == 1) colors.sun else colors.sticker
            Column(
                Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                PlayerAvatar(player.name, size = if (place == 1) 60.dp else 46.dp)
                Text(player.name, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center)
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(height)
                        .padding(end = 5.dp)
                        .sticker(fill = fill, shadow = 5.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("$place", style = MaterialTheme.typography.headlineLarge, color = colors.ink)
                        Text("${player.score} pts", style = MaterialTheme.typography.labelMedium, color = colors.ink)
                    }
                }
            }
        }
    }
}
