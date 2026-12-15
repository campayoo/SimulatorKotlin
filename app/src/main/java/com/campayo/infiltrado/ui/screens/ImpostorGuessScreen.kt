package com.campayo.infiltrado.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.campayo.infiltrado.domain.GameAction
import com.campayo.infiltrado.domain.GameState
import com.campayo.infiltrado.ui.components.Badge
import com.campayo.infiltrado.ui.components.PlayerAvatar
import com.campayo.infiltrado.ui.components.sticker
import com.campayo.infiltrado.ui.theme.GameTheme

/**
 * Última oportunidad del impostor expulsado. Primero se pide pasarle el móvil (las opciones no se
 * muestran hasta que confirma que lo tiene él), luego elige la palabra.
 */
@Composable
fun ImpostorGuessScreen(state: GameState.ImpostorGuess, onAction: (GameAction) -> Unit) {
    // Estado puramente visual (no afecta a las reglas): si las opciones están a la vista.
    var ready by rememberSaveable(state.impostorId, state.round.number) { mutableStateOf(false) }
    val name = state.impostor.name
    val colors = GameTheme.colors

    ScreenColumn {
        PlayerAvatar(name, size = 72.dp)
        Badge("Impostor pillado", fill = colors.impostor, textColor = colors.onImpostor)
        Text("¡$name era el impostor!", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)

        if (!ready) {
            Text(
                "Pero aún puede robar la ronda: si adivina la palabra secreta, gana él.",
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
            PrimaryAction("Soy $name: ver opciones", onClick = { ready = true })
        } else {
            Text(
                "Categoría: ${state.round.word.category}. ¿Cuál era la palabra?",
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
            )
            state.options.forEach { option ->
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(end = 5.dp, bottom = 5.dp)
                        .sticker()
                        .clickable(role = Role.Button) { onAction(GameAction.GuessWord(option)) }
                        .padding(vertical = 18.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(option, style = MaterialTheme.typography.titleLarge)
                }
            }
        }
    }
}
