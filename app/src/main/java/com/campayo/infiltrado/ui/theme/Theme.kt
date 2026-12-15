package com.campayo.infiltrado.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.campayo.infiltrado.R

/*
 * Identidad visual de Infiltrado (compartida con la web en docs/):
 *  - Papel pervinca de fondo, tinta azul noche para bordes y texto.
 *  - Índigo = civiles, coral = impostor, amarillo "sol" = la acción principal de cada pantalla.
 *  - Bricolage Grotesque (titulares, con carácter) + Atkinson Hyperlegible (texto, máxima legibilidad).
 *  - Componentes "pegatina": borde de tinta y sombra dura desplazada (ver ui/components).
 * Se usa siempre la paleta de marca: el color dinámico de Android 12 diluiría la identidad del juego.
 */

object Brand {
    val Paper = Color(0xFFEEF0FB)
    val PaperDark = Color(0xFF12163A)
    val Ink = Color(0xFF1A1F4A)
    val InkSoft = Color(0xFF4A5080)
    val Civil = Color(0xFF3A4BCB)
    val CivilLight = Color(0xFFBBC3FF)
    val Impostor = Color(0xFFE5484D)
    val ImpostorLight = Color(0xFFFFB3B0)
    val Sun = Color(0xFFFFC94D)
    val White = Color(0xFFFFFFFF)

    /** Colores de avatar: se asigna uno por jugador a partir de su nombre. */
    val Avatars = listOf(
        Color(0xFF3A4BCB), Color(0xFFE5484D), Color(0xFF1F9D7A),
        Color(0xFFE08A1E), Color(0xFF8A4FD8), Color(0xFF2B8FD6),
        Color(0xFFD6457F), Color(0xFF5E7A1F),
    )
}

/** Colores propios del juego que Material no modela (equipo civil/impostor, tinta, sombra). */
@Immutable
data class GameColors(
    val civil: Color,
    val onCivil: Color,
    val impostor: Color,
    val onImpostor: Color,
    val sun: Color,
    val onSun: Color,
    val ink: Color,
    val inkSoft: Color,
    val sticker: Color,
    val shadow: Color,
)

private val LightGame = GameColors(
    civil = Brand.Civil, onCivil = Brand.White,
    impostor = Brand.Impostor, onImpostor = Brand.White,
    sun = Brand.Sun, onSun = Brand.Ink,
    ink = Brand.Ink, inkSoft = Brand.InkSoft,
    sticker = Brand.White, shadow = Brand.Ink,
)

private val DarkGame = GameColors(
    civil = Brand.CivilLight, onCivil = Brand.Ink,
    impostor = Brand.ImpostorLight, onImpostor = Brand.Ink,
    sun = Brand.Sun, onSun = Brand.Ink,
    ink = Brand.Paper, inkSoft = Color(0xFFB9BCE0),
    sticker = Color(0xFF242A5E), shadow = Color(0xFF05071A),
)

val LocalGameColors = staticCompositionLocalOf { LightGame }

private val LightColors = lightColorScheme(
    primary = Brand.Civil,
    onPrimary = Brand.White,
    primaryContainer = Color(0xFFDDE1FF),
    onPrimaryContainer = Brand.Ink,
    secondary = Brand.Sun,
    onSecondary = Brand.Ink,
    error = Brand.Impostor,
    onError = Brand.White,
    errorContainer = Color(0xFFFFE3E2),
    onErrorContainer = Color(0xFF5C0F12),
    background = Brand.Paper,
    onBackground = Brand.Ink,
    surface = Brand.Paper,
    onSurface = Brand.Ink,
    surfaceVariant = Color(0xFFDCDFF3),
    onSurfaceVariant = Brand.InkSoft,
    surfaceContainer = Brand.White,
    surfaceContainerHigh = Brand.White,
    outline = Brand.Ink,
)

private val DarkColors = darkColorScheme(
    primary = Brand.CivilLight,
    onPrimary = Brand.Ink,
    primaryContainer = Color(0xFF2C3794),
    onPrimaryContainer = Brand.Paper,
    secondary = Brand.Sun,
    onSecondary = Brand.Ink,
    error = Brand.ImpostorLight,
    onError = Brand.Ink,
    background = Brand.PaperDark,
    onBackground = Brand.Paper,
    surface = Brand.PaperDark,
    onSurface = Brand.Paper,
    surfaceVariant = Color(0xFF2A3068),
    onSurfaceVariant = Color(0xFFB9BCE0),
    surfaceContainer = Color(0xFF242A5E),
    surfaceContainerHigh = Color(0xFF242A5E),
    outline = Brand.Paper,
)

val Display = FontFamily(
    Font(R.font.bricolage_semibold, FontWeight.SemiBold),
    Font(R.font.bricolage_bold, FontWeight.Bold),
    Font(R.font.bricolage_extrabold, FontWeight.ExtraBold),
)

val Body = FontFamily(
    Font(R.font.atkinson_regular, FontWeight.Normal),
    Font(R.font.atkinson_bold, FontWeight.Bold),
)

/** Escala tipográfica: titulares compactos y con tracking negativo, texto amplio y legible. */
private val AppTypography = Typography(
    displayLarge = TextStyle(fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 64.sp, lineHeight = 64.sp, letterSpacing = (-0.03).em),
    displayMedium = TextStyle(fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 48.sp, lineHeight = 50.sp, letterSpacing = (-0.03).em),
    displaySmall = TextStyle(fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 38.sp, lineHeight = 40.sp, letterSpacing = (-0.02).em),
    headlineLarge = TextStyle(fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 32.sp, lineHeight = 36.sp, letterSpacing = (-0.02).em),
    headlineMedium = TextStyle(fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 28.sp, lineHeight = 32.sp, letterSpacing = (-0.01).em),
    headlineSmall = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 28.sp),
    titleLarge = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 26.sp),
    titleMedium = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 18.sp, lineHeight = 22.sp),
    titleSmall = TextStyle(fontFamily = Display, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontFamily = Body, fontWeight = FontWeight.Normal, fontSize = 17.sp, lineHeight = 25.sp),
    bodyMedium = TextStyle(fontFamily = Body, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 22.sp),
    bodySmall = TextStyle(fontFamily = Body, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontFamily = Body, fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontFamily = Body, fontWeight = FontWeight.Bold, fontSize = 13.sp, lineHeight = 16.sp),
    labelSmall = TextStyle(fontFamily = Body, fontWeight = FontWeight.Bold, fontSize = 11.sp, lineHeight = 14.sp),
)

@Composable
fun InfiltradoTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalGameColors provides if (darkTheme) DarkGame else LightGame) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = AppTypography,
            content = content,
        )
    }
}

/** Acceso cómodo: `GameTheme.colors.civil`. */
object GameTheme {
    val colors: GameColors
        @Composable get() = LocalGameColors.current
}
