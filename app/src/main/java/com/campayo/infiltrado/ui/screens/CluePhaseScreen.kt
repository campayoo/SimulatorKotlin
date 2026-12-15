package com.campayo.infiltrado.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.campayo.infiltrado.domain.GameAction
import com.campayo.infiltrado.domain.GameState
import com.campayo.infiltrado.ui.components.Badge
import com.campayo.infiltrado.ui.components.InkButton
import com.campayo.infiltrado.ui.components.InkButtonStyle
import com.campayo.infiltrado.ui.components.PlayerAvatar
import com.campayo.infiltrado.ui.components.StickerCard
import com.campayo.infiltrado.ui.components.sticker
import com.campayo.infiltrado.ui.theme.GameTheme

/**
 * Fase de pistas/debate. La pantalla SOLO pinta [GameState.TurnOrClue.timer]: el conteo lo hace el
 * GameEngine con una coroutine. Aquí no hay LaunchedEffect ni delay: si la UI se recompone, se rota
 * la pantalla o se va a segundo plano, el reloj no se ve afectado.
 */
@Composable
fun CluePhaseScreen(state: GameState.TurnOrClue, onAction: (GameAction) -> Unit) {
    val colors = GameTheme.colors
    val timer = state.timer

    ScreenColumn {
        Badge("Categoría: ${state.round.word.category}", fill = colors.sticker, textColor = colors.ink)

        TimerDial(state)

        SpeakerCard(state, onNext = { onAction(GameAction.NextSpeaker) })

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            if (!timer.isExpired) {
                InkButton(
                    text = if (timer.isRunning) "Pausar" else "Reanudar",
                    onClick = { onAction(if (timer.isRunning) GameAction.PauseTimer else GameAction.ResumeTimer) },
                    style = InkButtonStyle.Outline,
                    modifier = Modifier.weight(1f),
                )
            }
            InkButton(
                text = "Votar",
                onClick = { onAction(GameAction.GoToVoting) },
                style = InkButtonStyle.Sun,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** Esfera del temporizador: aro grueso con remate redondo, en rojo los últimos 10 segundos. */
@Composable
private fun TimerDial(state: GameState.TurnOrClue) {
    val colors = GameTheme.colors
    val timer = state.timer
    val urgent = timer.remainingMillis <= 10_000L
    val arc = if (urgent) colors.impostor else colors.civil
    val track = MaterialTheme.colorScheme.surfaceVariant
    val ink = colors.ink

    Box(
        Modifier.size(230.dp).padding(end = 6.dp, bottom = 6.dp).sticker(shape = CircleShape, shadow = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(196.dp)) {
            val stroke = 18.dp.toPx()
            val inset = stroke / 2
            val arcSize = Size(size.width - stroke, size.height - stroke)
            drawArc(track, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
            drawArc(
                arc, -90f, 360f * timer.fractionRemaining, false, Offset(inset, inset), arcSize,
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
            // Marcas de minuto/cuarto, como una esfera de reloj de cocina.
            repeat(12) { i ->
                val angle = Math.toRadians(i * 30.0 - 90)
                val r1 = size.minDimension / 2 - stroke - 6.dp.toPx()
                val r2 = r1 - (if (i % 3 == 0) 10.dp.toPx() else 5.dp.toPx())
                val c = center
                drawLine(
                    ink.copy(alpha = 0.35f),
                    Offset(c.x + (r1 * Math.cos(angle)).toFloat(), c.y + (r1 * Math.sin(angle)).toFloat()),
                    Offset(c.x + (r2 * Math.cos(angle)).toFloat(), c.y + (r2 * Math.sin(angle)).toFloat()),
                    strokeWidth = 2.dp.toPx(),
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(formatMillis(timer.remainingMillis), style = MaterialTheme.typography.displayMedium, color = arc)
            Text(
                when {
                    timer.isExpired -> "¡Tiempo!"
                    !timer.isRunning -> "En pausa"
                    else -> "quedan"
                },
                style = MaterialTheme.typography.labelLarge,
                color = colors.inkSoft,
            )
        }
    }
}

/** Quién da la pista ahora y quién va después. Es solo una guía: el grupo puede saltarla. */
@Composable
private fun SpeakerCard(state: GameState.TurnOrClue, onNext: () -> Unit) {
    val colors = GameTheme.colors
    StickerCard(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Vuelta ${state.lap} · da su pista", style = MaterialTheme.typography.labelLarge, color = colors.inkSoft)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PlayerAvatar(state.currentSpeaker.name, size = 48.dp)
            Text(state.currentSpeaker.name, style = MaterialTheme.typography.headlineMedium)
        }
        // Orden de palabra de la vuelta, con el que habla resaltado.
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            state.speakingOrder.forEach { p ->
                val active = p.id == state.currentSpeaker.id
                PlayerAvatar(p.name, size = if (active) 30.dp else 24.dp)
            }
        }
        InkButton("Siguiente: ${state.nextSpeaker.name}", onNext, style = InkButtonStyle.Primary)
    }
}
