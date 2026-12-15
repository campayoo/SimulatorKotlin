# Module Infiltrado

Juego party de deducción social para Android (Kotlin + Jetpack Compose).

La partida es una **máquina de estados** explícita. [com.campayo.infiltrado.domain.GameReducer] aplica las reglas
como función pura, [com.campayo.infiltrado.domain.GameEngine] añade el estado observable y el temporizador con
coroutines, y la UI solo pinta el [com.campayo.infiltrado.domain.GameState] actual.

# Package com.campayo.infiltrado.domain

Kotlin puro, sin Android: modelos `@Serializable`, máquina de estados, reglas de puntuación y motor con temporizador.

# Package com.campayo.infiltrado.data

Serialización JSON (presets, historial, partida completa), almacén de presets y contenido de serie.

# Package com.campayo.infiltrado.ui

ViewModel y pantalla raíz: conecta el motor con Compose, persistencia en `SavedStateHandle` e importar/exportar.

# Package com.campayo.infiltrado.ui.screens

Una pantalla Compose por estado del juego.

# Package com.campayo.infiltrado.ui.components

Componentes de la marca: pegatinas con sombra dura, botones, avatares de jugador y chapas.

# Package com.campayo.infiltrado.ui.theme

Paleta, tipografías (Bricolage Grotesque + Atkinson Hyperlegible) y colores propios del juego.
