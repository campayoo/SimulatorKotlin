package com.campayo.infiltrado.data

import com.campayo.infiltrado.domain.GamePreset
import com.campayo.infiltrado.domain.GameState
import com.campayo.infiltrado.domain.RoundOutcome
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Helpers de (de)serialización con kotlinx.serialization.
 *
 * - `ignoreUnknownKeys`: un preset guardado con una versión futura de la app sigue cargando.
 * - `encodeDefaults`: el JSON es autocontenido y legible (se ven todas las reglas, no solo las cambiadas).
 * - `classDiscriminator = "type"`: los estados de la sealed interface se guardan como {"type":"voting", ...}.
 */
object GameJson {

    val json: Json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
        classDiscriminator = "type"
    }

    fun encodePreset(preset: GamePreset): String = json.encodeToString(GamePreset.serializer(), preset)
    fun decodePreset(text: String): GamePreset = json.decodeFromString(GamePreset.serializer(), text)

    fun encodeHistory(history: List<RoundOutcome>): String = json.encodeToString(history)
    fun decodeHistory(text: String): List<RoundOutcome> = json.decodeFromString(text)

    /** Partida completa (para restaurar tras muerte del proceso o exportar una partida a medias). */
    fun encodeState(state: GameState): String = json.encodeToString(state)
    fun decodeState(text: String): GameState = json.decodeFromString(text)
}
