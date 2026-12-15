package com.campayo.infiltrado.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.campayo.infiltrado.R
import com.campayo.infiltrado.domain.GameAction
import com.campayo.infiltrado.domain.GameState
import com.campayo.infiltrado.domain.Role as GameRole
import com.campayo.infiltrado.domain.SecretCard
import com.campayo.infiltrado.ui.components.PlayerAvatar
import com.campayo.infiltrado.ui.components.StickerShape
import com.campayo.infiltrado.ui.components.sticker
import com.campayo.infiltrado.ui.theme.Brand
import com.campayo.infiltrado.ui.theme.GameTheme

/**
 * Revelado privado. La carta gira en 3D (igual que en la web): boca abajo se puede enseñar a la mesa,
 * boca arriba solo debe verla el jugador. Tocar la carta = [GameAction.RevealCard].
 */
@Composable
fun RoleRevealScreen(state: GameState.RoleReveal, onAction: (GameAction) -> Unit) {
    val player = state.currentPlayer
    val total = state.session.players.size

    ScreenColumn {
        TurnDots(current = state.currentIndex, total = total)

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PlayerAvatar(player.name, size = 44.dp)
            Column {
                Text(
                    if (state.isCardVisible) "Solo para tus ojos" else "Pasa el móvil a",
                    style = MaterialTheme.typography.bodyMedium,
                    color = GameTheme.colors.inkSoft,
                )
                Text(player.name, style = MaterialTheme.typography.headlineMedium)
            }
        }

        FlipCard(
            card = state.currentCard,
            playerName = player.name,
            faceUp = state.isCardVisible,
            onTap = { if (!state.isCardVisible) onAction(GameAction.RevealCard) },
        )

        if (state.isCardVisible) {
            PrimaryAction(
                text = if (state.isLastPlayer) "Ocultar y empezar la ronda" else "Ocultar y pasar",
                onClick = { onAction(GameAction.HideCardAndPass) },
            )
        } else {
            SecondaryAction("Soy ${player.name}: ver mi carta", onClick = { onAction(GameAction.RevealCard) })
        }
    }
}

/** Puntos de progreso: uno por jugador, el actual relleno. */
@Composable
private fun TurnDots(current: Int, total: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(total) { i ->
            val fill = when {
                i < current -> GameTheme.colors.inkSoft
                i == current -> GameTheme.colors.sun
                else -> GameTheme.colors.sticker
            }
            Box(Modifier.size(if (i == current) 14.dp else 10.dp).sticker(fill = fill, shape = CircleShape, shadow = 0.dp))
        }
    }
}

@Composable
private fun FlipCard(card: SecretCard, playerName: String, faceUp: Boolean, onTap: () -> Unit) {
    val rotation by animateFloatAsState(
        targetValue = if (faceUp) 180f else 0f,
        animationSpec = tween(durationMillis = 550),
        label = "card-flip",
    )
    val showingFront = rotation > 90f

    Box(
        modifier = Modifier
            .widthIn(max = 300.dp)
            .fillMaxWidth(0.82f)
            .aspectRatio(5f / 7f)
            .graphicsLayer {
                rotationY = rotation
                cameraDistance = 14f * density
            }
            .clickable(role = Role.Button, enabled = !faceUp, onClick = onTap)
            .semantics { contentDescription = if (faceUp) "Carta de $playerName" else "Carta boca abajo de $playerName" },
    ) {
        if (showingFront) {
            // La cara frontal se contra-rota para que el texto no salga en espejo.
            Box(Modifier.fillMaxSize().graphicsLayer { rotationY = 180f }) { CardFront(card) }
        } else {
            CardBack()
        }
    }
}

@Composable
private fun CardBack() {
    val stripe = Color(0xFF2F3FB8)
    Box(
        Modifier
            .fillMaxSize()
            .padding(end = 6.dp, bottom = 6.dp)
            .sticker(fill = Brand.Civil, shadow = 6.dp)
            .clip(StickerShape),
        contentAlignment = Alignment.Center,
    ) {
        // Rayas diagonales del dorso, como en la carta de la web.
        Canvas(Modifier.fillMaxSize()) {
            val step = 28.dp.toPx()
            var x = -size.height
            while (x < size.width) {
                drawLine(stripe, Offset(x, size.height), Offset(x + size.height, 0f), strokeWidth = step / 2)
                x += step
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Image(painterResource(R.drawable.ic_launcher_foreground), contentDescription = null, modifier = Modifier.size(150.dp))
            Text("Toca para ver tu carta", color = Color.White, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun CardFront(card: SecretCard) {
    val isImpostor = card.role == GameRole.IMPOSTOR
    // La carta es siempre "papel blanco", también en modo oscuro: colores fijos de marca.
    val accent = if (isImpostor) Brand.Impostor else Brand.Civil
    val fill = if (isImpostor) Color(0xFFFFF1F1) else Color.White

    Column(
        Modifier
            .fillMaxSize()
            .padding(end = 6.dp, bottom = 6.dp)
            .sticker(fill = fill, shadow = 6.dp)
            .padding(22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    ) {
        Text(
            if (isImpostor) "Eres el impostor" else "Eres civil",
            style = MaterialTheme.typography.titleLarge,
            color = accent,
        )
        Text(
            if (isImpostor) "???" else card.word.orEmpty(),
            style = MaterialTheme.typography.displaySmall,
            color = accent,
            textAlign = TextAlign.Center,
        )
        Text("Categoría: ${card.category}", style = MaterialTheme.typography.bodyMedium, color = Brand.InkSoft)
        if (isImpostor) {
            Text(
                card.hint?.let { "Pista: $it" } ?: "No sabes la palabra. Escucha y disimula.",
                style = MaterialTheme.typography.bodyMedium,
                color = Brand.Ink,
                textAlign = TextAlign.Center,
            )
        }
        card.challenge?.let { challenge ->
            HorizontalDivider(color = Brand.Ink.copy(alpha = 0.15f))
            Text(
                "Reto: ${challenge.text}",
                style = MaterialTheme.typography.bodyMedium,
                color = Brand.Ink,
                textAlign = TextAlign.Center,
            )
        }
    }
}
