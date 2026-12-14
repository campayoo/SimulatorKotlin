package com.campayo.infiltrado.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.campayo.infiltrado.data.DefaultContent
import com.campayo.infiltrado.domain.GameAction
import com.campayo.infiltrado.domain.GameConfig
import com.campayo.infiltrado.domain.GamePreset
import com.campayo.infiltrado.domain.GameState
import com.campayo.infiltrado.domain.TieBreakRule

@Composable
fun LobbyScreen(
    state: GameState.Lobby,
    savedPresets: List<GamePreset>,
    onAction: (GameAction) -> Unit,
    onSavePreset: (String) -> Unit,
    onDeletePreset: (String) -> Unit,
) {
    var showSaveDialog by rememberSaveable { mutableStateOf(false) }
    val config = state.config
    // Cada cambio de ajuste es una acción: el reducer valida (p. ej. nº de impostores) y la UI solo refleja.
    val update: (GameConfig) -> Unit = { onAction(GameAction.UpdateConfig(it)) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item { Spacer8() }
        item {
            LobbyBlock {
                SectionTitle("Jugadores (${state.players.size}/${GameConfig.MAX_PLAYERS})")
                AddPlayerField(onAdd = { onAction(GameAction.AddPlayer(it)) })
            }
        }
        items(state.players, key = { it.id }) { player ->
            LobbyBlock {
                ListItem(
                    headlineContent = { Text(player.name) },
                    trailingContent = {
                        IconButton(onClick = { onAction(GameAction.RemovePlayer(player.id)) }) {
                            Icon(Icons.Filled.Close, contentDescription = "Quitar a ${player.name}")
                        }
                    },
                )
            }
        }
        if (state.players.size < GameConfig.MIN_PLAYERS) {
            item {
                LobbyBlock {
                    Text(
                        "Añade al menos ${GameConfig.MIN_PLAYERS} jugadores para empezar.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item {
            LobbyBlock {
                SectionTitle("Reglas")
                val maxImp = GameConfig.maxImpostorsFor(state.players.size)
                StepperRow(
                    label = "Impostores",
                    value = "${config.impostorCount}",
                    onDecrement = { update(config.copy(impostorCount = config.impostorCount - 1)) },
                    onIncrement = { update(config.copy(impostorCount = config.impostorCount + 1)) },
                    canDecrement = config.impostorCount > 1,
                    canIncrement = config.impostorCount < maxImp,
                )
                StepperRow(
                    label = "Tiempo de pistas",
                    value = formatMillis(config.clueSeconds * 1_000L),
                    onDecrement = { update(config.copy(clueSeconds = config.clueSeconds - 15)) },
                    onIncrement = { update(config.copy(clueSeconds = config.clueSeconds + 15)) },
                    canDecrement = config.clueSeconds - 15 in GameConfig.CLUE_SECONDS_RANGE,
                    canIncrement = config.clueSeconds + 15 in GameConfig.CLUE_SECONDS_RANGE,
                )
                StepperRow(
                    label = "Rondas",
                    value = "${config.totalRounds}",
                    onDecrement = { update(config.copy(totalRounds = config.totalRounds - 1)) },
                    onIncrement = { update(config.copy(totalRounds = config.totalRounds + 1)) },
                    canDecrement = config.totalRounds - 1 in GameConfig.ROUNDS_RANGE,
                    canIncrement = config.totalRounds + 1 in GameConfig.ROUNDS_RANGE,
                )
                SwitchRow("Pista para el impostor", config.impostorGetsHint) {
                    update(config.copy(impostorGetsHint = it))
                }
                SwitchRow("Retos individuales", config.challengesEnabled) {
                    update(config.copy(challengesEnabled = it))
                }
                SwitchRow("Votar al acabar el tiempo", config.autoVoteOnTimeout) {
                    update(config.copy(autoVoteOnTimeout = it))
                }
                SwitchRow("Permitir autovoto", config.allowSelfVote) {
                    update(config.copy(allowSelfVote = it))
                }
                Text("Si hay empate en la votación…", style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = config.tieBreak == TieBreakRule.IMPOSTOR_ESCAPES,
                        onClick = { update(config.copy(tieBreak = TieBreakRule.IMPOSTOR_ESCAPES)) },
                        label = { Text("Se escapa el impostor") },
                    )
                    FilterChip(
                        selected = config.tieBreak == TieBreakRule.NOBODY_SCORES,
                        onClick = { update(config.copy(tieBreak = TieBreakRule.NOBODY_SCORES)) },
                        label = { Text("Ronda nula") },
                    )
                }
            }
        }

        item {
            LobbyBlock {
                SectionTitle("Presets")
                Text(
                    "Actual: ${state.presetName.ifBlank { "personalizado" }} · ${state.deck.size} palabras",
                    style = MaterialTheme.typography.bodySmall,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AssistChip(
                        onClick = { onAction(GameAction.LoadPreset(DefaultContent.preset)) },
                        label = { Text("Restablecer") },
                    )
                    AssistChip(onClick = { showSaveDialog = true }, label = { Text("Guardar actual") })
                }
            }
        }
        items(savedPresets, key = { "preset-" + it.name }) { preset ->
            LobbyBlock {
                ListItem(
                    headlineContent = { Text(preset.name) },
                    supportingContent = { Text(preset.playerNames.joinToString().ifEmpty { "Sin jugadores" }) },
                    trailingContent = {
                        Row {
                            TextButton(onClick = { onAction(GameAction.LoadPreset(preset)) }) { Text("Cargar") }
                            IconButton(onClick = { onDeletePreset(preset.name) }) {
                                Icon(Icons.Filled.Close, contentDescription = "Borrar preset ${preset.name}")
                            }
                        }
                    },
                )
            }
        }

        item {
            LobbyBlock {
                PrimaryAction("Empezar partida", onClick = { onAction(GameAction.StartGame) }, enabled = state.canStart)
            }
        }
        item { Spacer8() }
    }

    if (showSaveDialog) {
        SavePresetDialog(
            onDismiss = { showSaveDialog = false },
            onSave = {
                onSavePreset(it)
                showSaveDialog = false
            },
        )
    }
}

@Composable
private fun AddPlayerField(onAdd: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    val submit = {
        if (name.isNotBlank()) {
            onAdd(name)
            name = ""
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it.take(20) },
            label = { Text("Nombre") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { submit() }),
            modifier = Modifier.weight(1f),
        )
        Button(onClick = submit, enabled = name.isNotBlank()) { Text("Añadir") }
    }
}

@Composable
private fun SavePresetDialog(onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Guardar preset") },
        text = {
            OutlinedTextField(value = name, onValueChange = { name = it.take(30) }, label = { Text("Nombre del preset") })
        },
        confirmButton = { TextButton(onClick = { onSave(name) }, enabled = name.isNotBlank()) { Text("Guardar") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

/** Cada item del lazy column comparte ancho máximo y márgenes. */
@Composable
private fun LobbyBlock(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth().padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) { content() }
}

@Composable
private fun Spacer8() = Spacer(Modifier.padding(4.dp))
