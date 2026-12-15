package com.campayo.infiltrado.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.campayo.infiltrado.R
import com.campayo.infiltrado.data.DefaultContent
import com.campayo.infiltrado.domain.GameAction
import com.campayo.infiltrado.domain.GameConfig
import com.campayo.infiltrado.domain.GamePreset
import com.campayo.infiltrado.domain.GameState
import com.campayo.infiltrado.domain.Player
import com.campayo.infiltrado.domain.TieBreakRule
import com.campayo.infiltrado.ui.components.InkButton
import com.campayo.infiltrado.ui.components.InkButtonStyle
import com.campayo.infiltrado.ui.components.PillShape
import com.campayo.infiltrado.ui.components.PlayerAvatar
import com.campayo.infiltrado.ui.components.StickerCard
import com.campayo.infiltrado.ui.components.sticker
import com.campayo.infiltrado.ui.theme.Brand
import com.campayo.infiltrado.ui.theme.GameTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LobbyScreen(
    state: GameState.Lobby,
    savedPresets: List<GamePreset>,
    onAction: (GameAction) -> Unit,
    onSavePreset: (String) -> Unit,
    onDeletePreset: (String) -> Unit,
    onImportPreset: (Uri) -> Unit = {},
    onExportPreset: (Uri, String) -> Unit = { _, _ -> },
) {
    var showSaveDialog by rememberSaveable { mutableStateOf(false) }
    // Selectores del sistema (Storage Access Framework): no hace falta ningún permiso.
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(onImportPreset)
    }
    val exportName = state.presetName.ifBlank { "infiltrado" }
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri -> uri?.let { onExportPreset(it, exportName) } }

    val config = state.config
    val colors = GameTheme.colors
    // Cada cambio de ajuste es una acción: el reducer valida (p. ej. nº de impostores) y la UI solo refleja.
    val update: (GameConfig) -> Unit = { onAction(GameAction.UpdateConfig(it)) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item { Hero() }

        item {
            LobbyBlock {
                StickerCard(Modifier.fillMaxWidth()) {
                    SectionTitle("Jugadores (${state.players.size}/${GameConfig.MAX_PLAYERS})")
                    AddPlayerField(onAdd = { onAction(GameAction.AddPlayer(it)) })
                    if (state.players.isEmpty()) {
                        Text(
                            "Escribid vuestros nombres en el orden en que estáis sentados.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.inkSoft,
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        state.players.forEach { player ->
                            PlayerChip(player, onRemove = { onAction(GameAction.RemovePlayer(player.id)) })
                        }
                    }
                    if (state.players.size in 1 until GameConfig.MIN_PLAYERS) {
                        Text(
                            "Faltan ${GameConfig.MIN_PLAYERS - state.players.size} para empezar.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.inkSoft,
                        )
                    }
                }
            }
        }

        item {
            LobbyBlock {
                StickerCard(Modifier.fillMaxWidth()) {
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
                    SwitchRow("Última oportunidad del impostor", config.impostorLastChance) {
                        update(config.copy(impostorLastChance = it))
                    }
                    SwitchRow("Permitir autovoto", config.allowSelfVote) {
                        update(config.copy(allowSelfVote = it))
                    }
                    Text("Si hay empate en la votación…", style = MaterialTheme.typography.bodyLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ToggleChip(
                            text = "Se escapa el impostor",
                            selected = config.tieBreak == TieBreakRule.IMPOSTOR_ESCAPES,
                            onClick = { update(config.copy(tieBreak = TieBreakRule.IMPOSTOR_ESCAPES)) },
                        )
                        ToggleChip(
                            text = "Ronda nula",
                            selected = config.tieBreak == TieBreakRule.NOBODY_SCORES,
                            onClick = { update(config.copy(tieBreak = TieBreakRule.NOBODY_SCORES)) },
                        )
                    }
                }
            }
        }

        item {
            LobbyBlock {
                StickerCard(Modifier.fillMaxWidth()) {
                    SectionTitle("Categorías")
                    Text(
                        if (config.categories.isEmpty()) "Jugáis con todas. Toca para elegir solo algunas."
                        else "${config.categories.size} elegidas",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkSoft,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        state.availableCategories.forEach { category ->
                            val selected = category in config.categories
                            ToggleChip(
                                text = category,
                                selected = selected,
                                onClick = {
                                    val next = if (selected) config.categories - category else config.categories + category
                                    update(config.copy(categories = next))
                                },
                            )
                        }
                    }
                }
            }
        }

        item {
            LobbyBlock {
                StickerCard(Modifier.fillMaxWidth()) {
                    SectionTitle("Presets")
                    Text(
                        "Actual: ${state.presetName.ifBlank { "personalizado" }} · ${state.deck.size} palabras",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkSoft,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ToggleChip("Guardar actual", selected = false, onClick = { showSaveDialog = true })
                        ToggleChip("Importar .json", selected = false, onClick = {
                            importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        })
                        ToggleChip("Exportar .json", selected = false, onClick = { exportLauncher.launch("$exportName.json") })
                        ToggleChip("Restablecer", selected = false, onClick = { onAction(GameAction.LoadPreset(DefaultContent.preset)) })
                    }
                    savedPresets.forEach { preset ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(preset.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    preset.playerNames.joinToString().ifEmpty { "Sin jugadores" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.inkSoft,
                                )
                            }
                            TextButton(onClick = { onAction(GameAction.LoadPreset(preset)) }) { Text("Cargar") }
                            IconButton(onClick = { onDeletePreset(preset.name) }) {
                                Icon(Icons.Filled.Close, contentDescription = "Borrar preset ${preset.name}")
                            }
                        }
                    }
                }
            }
        }

        item {
            LobbyBlock {
                InkButton(
                    "Empezar partida",
                    onClick = { onAction(GameAction.StartGame) },
                    modifier = Modifier.fillMaxWidth(),
                    style = InkButtonStyle.Sun,
                    enabled = state.canStart,
                )
                Spacer(Modifier.height(24.dp))
            }
        }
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

/** Cabecera de la app: antifaz + nombre + lema, en una pegatina índigo. */
@Composable
private fun Hero() {
    LobbyBlock {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, end = 5.dp, bottom = 5.dp)
                .sticker(fill = Brand.Civil)
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Image(painterResource(R.drawable.ic_launcher_foreground), contentDescription = null, modifier = Modifier.size(72.dp))
            Column {
                Text("Infiltrado", style = MaterialTheme.typography.headlineLarge, color = Color.White)
                Text(
                    "Uno de vosotros no sabe la palabra.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.85f),
                )
            }
        }
    }
}

@Composable
private fun PlayerChip(player: Player, onRemove: () -> Unit) {
    Row(
        Modifier
            .sticker(shape = PillShape, shadow = 3.dp)
            .padding(start = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlayerAvatar(player.name, size = 30.dp)
        Text(player.name, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 8.dp))
        IconButton(onClick = onRemove, modifier = Modifier.size(36.dp)) {
            Icon(Icons.Filled.Close, contentDescription = "Quitar a ${player.name}", modifier = Modifier.size(18.dp))
        }
    }
}

/** Chip de la marca: seleccionado = índigo relleno; no seleccionado = papel con borde. */
@Composable
private fun ToggleChip(text: String, selected: Boolean, onClick: () -> Unit) {
    val colors = GameTheme.colors
    Box(
        Modifier
            .background(if (selected) colors.civil else colors.sticker, PillShape)
            .border(2.dp, colors.ink, PillShape)
            .clickable(role = Role.Checkbox, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) colors.onCivil else colors.ink,
        )
    }
}

@Composable
private fun AddPlayerField(onAdd: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    val colors = GameTheme.colors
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
            shape = PillShape,
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedBorderColor = colors.ink,
                focusedBorderColor = colors.civil,
            ),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done, capitalization = KeyboardCapitalization.Words),
            keyboardActions = KeyboardActions(onDone = { submit() }),
            modifier = Modifier.weight(1f),
        )
        InkButton("Añadir", onClick = submit, style = InkButtonStyle.Primary, enabled = name.isNotBlank())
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

/** Cada item del LazyColumn comparte ancho máximo y márgenes. */
@Composable
private fun LobbyBlock(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth().padding(horizontal = 18.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) { content() }
}
