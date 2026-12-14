package com.campayo.infiltrado.data

import com.campayo.infiltrado.domain.GamePreset
import com.campayo.infiltrado.domain.GameState
import java.io.File

/** Almacén de presets. Interfaz para poder sustituirlo por uno en memoria en tests o por DataStore. */
interface PresetStore {
    fun loadAll(): List<GamePreset>
    fun save(preset: GamePreset)
    fun delete(name: String)
}

/** Un fichero JSON por preset dentro de [directory] (en la app: filesDir/presets). */
class FilePresetStore(private val directory: File) : PresetStore {

    override fun loadAll(): List<GamePreset> =
        directory.listFiles { file -> file.extension == "json" }
            .orEmpty()
            // Un fichero corrupto no debe impedir cargar el resto.
            .mapNotNull { file -> runCatching { GameJson.decodePreset(file.readText()) }.getOrNull() }
            .sortedBy { it.name.lowercase() }

    override fun save(preset: GamePreset) {
        directory.mkdirs()
        fileFor(preset.name).writeText(GameJson.encodePreset(preset))
    }

    override fun delete(name: String) {
        fileFor(name).delete()
    }

    private fun fileFor(name: String): File {
        val slug = name.trim().lowercase()
            .replace(Regex("[^a-z0-9áéíóúñü]+"), "-")
            .trim('-')
            .ifEmpty { "preset" }
        return File(directory, "$slug.json")
    }
}

/** Convierte el lobby actual en un preset reutilizable. */
fun GameState.Lobby.toPreset(name: String): GamePreset = GamePreset(
    name = name.trim(),
    playerNames = players.map { it.name },
    config = config,
    words = deck,
    challenges = challenges,
)
