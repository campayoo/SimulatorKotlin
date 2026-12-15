package com.campayo.infiltrado.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.campayo.infiltrado.ui.theme.Brand
import com.campayo.infiltrado.ui.theme.GameTheme
import kotlin.math.abs

/*
 * Lenguaje visual "pegatina": borde de tinta de 2 dp + sombra dura desplazada, sin desenfoque.
 * Es el mismo recurso que usa la web (docs/), para que app y web se reconozcan como la misma marca.
 */

val StickerShape = RoundedCornerShape(18.dp)
val PillShape = RoundedCornerShape(50)

/** Sombra dura: la misma forma, desplazada abajo a la derecha. Se dibuja fuera de los límites. */
fun Modifier.hardShadow(shape: Shape, color: Color, offset: Dp): Modifier = drawBehind {
    if (offset.value <= 0f) return@drawBehind
    val outline = shape.createOutline(size, layoutDirection, this)
    translate(offset.toPx(), offset.toPx()) { drawOutline(outline, color) }
}

/** Fondo + borde de tinta + sombra dura. */
@Composable
fun Modifier.sticker(
    fill: Color = GameTheme.colors.sticker,
    shape: Shape = StickerShape,
    shadow: Dp = 5.dp,
): Modifier {
    val colors = GameTheme.colors
    return this
        .hardShadow(shape, colors.shadow, shadow)
        .background(fill, shape)
        .border(2.dp, colors.ink, shape)
}

/** Tarjeta pegatina. Deja margen abajo/derecha para que la sombra no quede recortada. */
@Composable
fun StickerCard(
    modifier: Modifier = Modifier,
    fill: Color = GameTheme.colors.sticker,
    contentPadding: Dp = 18.dp,
    verticalArrangement: Arrangement.Vertical = Arrangement.spacedBy(10.dp),
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .padding(end = 5.dp, bottom = 5.dp)
            .sticker(fill = fill)
            .padding(contentPadding),
        verticalArrangement = verticalArrangement,
        horizontalAlignment = horizontalAlignment,
        content = content,
    )
}

enum class InkButtonStyle { Primary, Sun, Outline, Danger }

/**
 * Botón de la marca: píldora con sombra dura que "se hunde" al pulsarlo
 * (la sombra desaparece y el botón baja lo mismo que medía la sombra).
 */
@Composable
fun InkButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: InkButtonStyle = InkButtonStyle.Primary,
    enabled: Boolean = true,
    leading: (@Composable RowScope.() -> Unit)? = null,
) {
    val colors = GameTheme.colors
    val (fill, content) = when (style) {
        InkButtonStyle.Primary -> colors.civil to colors.onCivil
        InkButtonStyle.Sun -> colors.sun to colors.onSun
        InkButtonStyle.Outline -> colors.sticker to colors.ink
        InkButtonStyle.Danger -> colors.impostor to colors.onImpostor
    }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val depth by animateDpAsState(if (pressed || !enabled) 0.dp else 4.dp, label = "button-depth")
    val sink = 4.dp - depth

    Box(
        modifier = modifier
            .padding(end = 4.dp, bottom = 4.dp)
            .offset(x = sink, y = sink)
            .alpha(if (enabled) 1f else 0.45f)
            .sticker(fill = fill, shape = PillShape, shadow = depth)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .defaultMinSize(minHeight = 52.dp)
            .padding(horizontal = 22.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides content) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            ) {
                leading?.invoke(this)
                Text(text, style = MaterialTheme.typography.labelLarge, color = content, textAlign = TextAlign.Center)
            }
        }
    }
}

/** Color estable por jugador (mismo nombre → mismo color en todas las partidas). */
fun avatarColor(name: String): Color =
    Brand.Avatars[abs(name.lowercase().hashCode()) % Brand.Avatars.size]

/** Avatar redondo con la inicial del jugador. */
@Composable
fun PlayerAvatar(name: String, modifier: Modifier = Modifier, size: Dp = 40.dp) {
    Box(
        modifier = modifier
            .size(size)
            .background(avatarColor(name), CircleShape)
            .border(2.dp, GameTheme.colors.ink, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = name.trim().take(1).uppercase(),
            color = Color.White,
            style = if (size >= 56.dp) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleMedium,
        )
    }
}

/** Etiqueta pequeña tipo chapa ("impostor", "+2"...). */
@Composable
fun Badge(text: String, fill: Color, textColor: Color, modifier: Modifier = Modifier) {
    Box(
        modifier
            .background(fill, PillShape)
            .border(1.5.dp, GameTheme.colors.ink, PillShape)
            .padding(horizontal = 10.dp, vertical = 3.dp),
    ) {
        Text(text, style = MaterialTheme.typography.labelMedium, color = textColor)
    }
}

/** Fila con avatar + nombre + contenido a la derecha. [label] permite anteponer, p. ej., la posición. */
@Composable
fun PlayerRow(
    name: String,
    modifier: Modifier = Modifier,
    label: String = name,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PlayerAvatar(name, size = 34.dp)
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        trailing()
    }
}
