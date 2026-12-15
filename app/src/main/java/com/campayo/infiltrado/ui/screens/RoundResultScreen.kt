package com.campayo.infiltrado.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.campayo.infiltrado.domain.GameAction
import com.campayo.infiltrado.domain.GameState
import com.campayo.infiltrado.domain.Team
import com.campayo.infiltrado.ui.components.Badge
import com.campayo.infiltrado.ui.components.PillShape
import com.campayo.infiltrado.ui.components.PlayerRow
import com.campayo.infiltrado.ui.components.StickerCard
import com.campayo.infiltrado.ui.theme.GameTheme

@Composable
fun RoundResultScreen(state: GameState.RoundResult, onAction: (GameAction) -> Unit) {
    val outcome = state.outcome
    val session = state.session
    val colors = GameTheme.colors
    val (bannerFill, bannerText, title) = when (outcome.winner) {
        Team.CIVILIANS -> Triple(colors.civil, colors.onCivil, "Ganan los civiles")
        Team.IMPOSTORS -> Triple(colors.impostor, colors.onImpostor, "Gana el impostor")
        Team.NONE -> Triple(colors.sticker, colors.ink, "Ronda nula")
    }
    val maxVotes = (outcome.voteCount.values.maxOrNull() ?: 1).coerceAtLeast(1)

    ScreenColumn(verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)) {
        // Cartel del ganador + la palabra desvelada.
        StickerCard(
            Modifier.fillMaxWidth(),
            fill = bannerFill,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(title, style = MaterialTheme.typography.headlineLarge, color = bannerText, textAlign = TextAlign.Center)
            Text(outcome.explanation, style = MaterialTheme.typography.bodyLarge, color = bannerText, textAlign = TextAlign.Center)
        }
        Text("La palabra era", style = MaterialTheme.typography.bodyMedium, color = colors.inkSoft)
        Text(outcome.word, style = MaterialTheme.typography.displaySmall, textAlign = TextAlign.Center)
        Text(outcome.category, style = MaterialTheme.typography.labelLarge, color = colors.inkSoft)

        StickerCard(Modifier.fillMaxWidth()) {
            SectionTitle("Votos")
            session.players.sortedByDescending { outcome.voteCount[it.id] ?: 0 }.forEach { player ->
                val votes = outcome.voteCount[player.id] ?: 0
                val isImpostor = player.id in outcome.impostorIds
                PlayerRow(player.name) {
                    if (isImpostor) Badge("impostor", fill = colors.impostor, textColor = colors.onImpostor)
                    VoteBar(votes = votes, max = maxVotes, highlight = isImpostor)
                }
            }
            SectionTitle("Marcador")
            session.ranking.forEach { player ->
                val gained = outcome.pointsAwarded[player.id] ?: 0
                PlayerRow(player.name) {
                    if (gained > 0) Badge("+$gained", fill = colors.sun, textColor = colors.onSun)
                    Text(
                        "${player.score}",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.widthIn(min = 28.dp),
                        textAlign = TextAlign.End,
                    )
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

/** Barra de votos que crece al aparecer la pantalla. */
@Composable
private fun VoteBar(votes: Int, max: Int, highlight: Boolean) {
    val colors = GameTheme.colors
    val progress = remember { Animatable(0f) }
    LaunchedEffect(votes, max) { progress.animateTo(votes.toFloat() / max, tween(700)) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            Modifier
                .width(64.dp)
                .height(14.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant, PillShape)
                .border(1.5.dp, colors.ink, PillShape),
        ) {
            if (votes > 0) {
                Box(
                    Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(progress.value.coerceIn(0.08f, 1f))
                        .background(if (highlight) colors.impostor else colors.civil, PillShape),
                )
            }
        }
        Text(
            votesLabel(votes),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.widthIn(min = 54.dp),
        )
    }
}
