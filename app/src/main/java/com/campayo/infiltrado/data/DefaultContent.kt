package com.campayo.infiltrado.data

import com.campayo.infiltrado.domain.Challenge
import com.campayo.infiltrado.domain.GameConfig
import com.campayo.infiltrado.domain.GamePreset
import com.campayo.infiltrado.domain.GameState
import com.campayo.infiltrado.domain.WordCard

/** Contenido de serie: mazo de palabras y retos. Se puede reemplazar cargando un preset JSON. */
object DefaultContent {

    const val PRESET_NAME = "Clásico"

    val words: List<WordCard> = listOf(
        WordCard("Comida", "Paella", "Se comparte en el centro de la mesa"),
        WordCard("Comida", "Churros", "Mejor recién hechos"),
        WordCard("Comida", "Sushi", "Viene de lejos"),
        WordCard("Comida", "Horchata", "Muy típica en verano"),
        WordCard("Comida", "Pizza", "Se corta en porciones"),
        WordCard("Lugares", "Playa", "Se va en vacaciones"),
        WordCard("Lugares", "Hospital", "Hay gente con prisa"),
        WordCard("Lugares", "Aeropuerto", "Se hacen colas"),
        WordCard("Lugares", "Biblioteca", "Hay que estar en silencio"),
        WordCard("Lugares", "Gimnasio", "Se suda"),
        WordCard("Lugares", "Instituto", "Hay horarios"),
        WordCard("Deporte", "Fútbol", "Se juega en equipo"),
        WordCard("Deporte", "Pádel", "Tiene paredes"),
        WordCard("Deporte", "Natación", "Hace falta gorro"),
        WordCard("Deporte", "Maratón", "Es muy largo"),
        WordCard("Deporte", "Ajedrez", "Requiere pensar"),
        WordCard("Tecnología", "Teclado", "Se usa con las manos"),
        WordCard("Tecnología", "Wifi", "No se ve"),
        WordCard("Tecnología", "Auriculares", "Van cerca de la cabeza"),
        WordCard("Tecnología", "Batería", "Se agota"),
        WordCard("Tecnología", "Videojuego", "Engancha"),
        WordCard("Objetos", "Paraguas", "Útil algunos días"),
        WordCard("Objetos", "Mochila", "Se lleva a cuestas"),
        WordCard("Objetos", "Espejo", "Devuelve algo"),
        WordCard("Objetos", "Llave", "Pequeña pero importante"),
        WordCard("Fiestas", "Fallas", "Hay fuego"),
        WordCard("Fiestas", "Nochevieja", "Se cuenta hacia atrás"),
        WordCard("Fiestas", "Cumpleaños", "Una vez al año"),
        WordCard("Animales", "Pulpo", "Vive en el agua"),
        WordCard("Animales", "Pingüino", "Le gusta el frío"),
    )

    val challenges: List<Challenge> = listOf(
        Challenge("c1", "Tu pista debe tener exactamente 3 palabras."),
        Challenge("c2", "Di tu pista susurrando."),
        Challenge("c3", "Incluye un color en tu pista."),
        Challenge("c4", "Tu pista tiene que rimar con tu nombre."),
        Challenge("c5", "Acusa a alguien antes de dar tu pista."),
        Challenge("c6", "Da tu pista sin usar la letra E."),
        Challenge("c7", "Haz un gesto mientras das tu pista."),
        Challenge("c8", "Empieza tu pista con \"Una vez...\"."),
    )

    val preset = GamePreset(
        name = PRESET_NAME,
        playerNames = emptyList(),
        config = GameConfig(),
        words = words,
        challenges = challenges,
    )

    fun lobby(): GameState.Lobby = GameState.Lobby(
        config = GameConfig(),
        presetName = PRESET_NAME,
        deck = words,
        challenges = challenges,
    )
}
