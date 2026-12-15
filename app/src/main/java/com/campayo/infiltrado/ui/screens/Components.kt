package com.campayo.infiltrado.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.campayo.infiltrado.ui.components.InkButton
import com.campayo.infiltrado.ui.components.InkButtonStyle
import com.campayo.infiltrado.ui.components.sticker
import com.campayo.infiltrado.ui.theme.GameTheme

/**
 * Contenedor común: columna centrada con ancho máximo (en tablet no queda estirada) y desplazable
 * si el contenido no cabe (móviles pequeños, fuente grande). Si cabe, queda centrada en vertical.
 */
@Composable
internal fun ScreenColumn(
    modifier: Modifier = Modifier,
    verticalArrangement: Arrangement.Vertical = Arrangement.spacedBy(18.dp, Alignment.CenterVertically),
    content: @Composable ColumnScope.() -> Unit,
) = BoxWithConstraints(modifier.fillMaxSize()) {
    Column(
        modifier = Modifier
            .verticalScroll(rememberScrollState())
            .fillMaxWidth()
            .heightIn(min = maxHeight)
            .padding(horizontal = 22.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = verticalArrangement,
    ) {
        Column(
            modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = verticalArrangement,
            content = content,
        )
    }
}

/** Acción principal de la pantalla (amarilla: solo hay una por pantalla). */
@Composable
internal fun PrimaryAction(text: String, onClick: () -> Unit, enabled: Boolean = true) =
    InkButton(text, onClick, Modifier.fillMaxWidth(), style = InkButtonStyle.Sun, enabled = enabled)

@Composable
internal fun SecondaryAction(text: String, onClick: () -> Unit, enabled: Boolean = true) =
    InkButton(text, onClick, Modifier.fillMaxWidth(), style = InkButtonStyle.Outline, enabled = enabled)

/** Título de sección: texto de marca con un punto amarillo delante (sin mayúsculas forzadas). */
@Composable
internal fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().padding(top = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Spacer(Modifier.size(10.dp).sticker(fill = GameTheme.colors.sun, shape = CircleShape, shadow = 0.dp))
        Text(text, style = MaterialTheme.typography.titleMedium, color = GameTheme.colors.ink)
    }
}

/** Fila "etiqueta  (−) valor (+)" para ajustes numéricos, con botones pegatina. */
@Composable
internal fun StepperRow(
    label: String,
    value: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    canDecrement: Boolean = true,
    canIncrement: Boolean = true,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        InkButton("−", onDecrement, style = InkButtonStyle.Outline, enabled = canDecrement)
        Text(
            value,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.widthIn(min = 56.dp).padding(horizontal = 4.dp),
            textAlign = TextAlign.Center,
        )
        InkButton("+", onIncrement, style = InkButtonStyle.Outline, enabled = canIncrement)
    }
}

@Composable
internal fun SwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val colors = GameTheme.colors
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedTrackColor = colors.civil,
                checkedBorderColor = colors.ink,
                uncheckedBorderColor = colors.ink,
                uncheckedThumbColor = colors.ink,
            ),
        )
    }
}

internal fun votesLabel(count: Int): String = if (count == 1) "1 voto" else "$count votos"

internal fun pointsLabel(points: Int): String = if (points == 1) "1 punto" else "$points puntos"

internal fun formatMillis(millis: Long): String {
    val totalSeconds = (millis + 999) / 1_000 // redondeo hacia arriba: "0:01" hasta el último instante
    return "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}
