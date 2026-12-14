package com.campayo.infiltrado.ui.screens

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.campayo.infiltrado.domain.GameAction
import com.campayo.infiltrado.domain.GameState

/**
 * Última oportunidad del impostor expulsado. Primero se pide pasarle el móvil (las opciones no se
 * muestran hasta que confirma que lo tiene él), luego elige la palabra.
 */
@Composable
fun ImpostorGuessScreen(state: GameState.ImpostorGuess, onAction: (GameAction) -> Unit) {
    // Estado puramente visual (no afecta a las reglas): si las opciones están a la vista.
    var ready by rememberSaveable(state.impostorId, state.round.number) { mutableStateOf(false) }
    val name = state.impostor.name

    ScreenColumn {
        Text("¡$name era impostor!", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        if (!ready) {
            Text(
                "Pero tiene una última oportunidad: si adivina la palabra secreta, roba la ronda.",
                textAlign = TextAlign.Center,
            )
            Text("Pasa el móvil a $name", style = MaterialTheme.typography.titleMedium)
            PrimaryAction("Soy $name: ver opciones", onClick = { ready = true })
        } else {
            Text(
                "Categoría: ${state.round.word.category}. ¿Cuál era la palabra?",
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
            )
            state.options.forEach { option ->
                OutlinedButton(
                    onClick = { onAction(GameAction.GuessWord(option)) },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(option, style = MaterialTheme.typography.titleMedium) }
            }
        }
    }
}
