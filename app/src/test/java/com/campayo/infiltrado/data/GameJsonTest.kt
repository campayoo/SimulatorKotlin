package com.campayo.infiltrado.data

import com.campayo.infiltrado.domain.GameAction
import com.campayo.infiltrado.domain.GameConfig
import com.campayo.infiltrado.domain.GamePreset
import com.campayo.infiltrado.domain.GameState
import com.campayo.infiltrado.domain.TieBreakRule
import com.campayo.infiltrado.domain.lobbyWith
import com.campayo.infiltrado.domain.revealAll
import com.campayo.infiltrado.domain.testReducer
import com.campayo.infiltrado.domain.valid
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

class GameJsonTest {

    @Test
    fun `preset ida y vuelta por JSON`() {
        val preset = GamePreset(
            name = "Viernes",
            playerNames = listOf("Ana", "Bruno", "Carla"),
            config = GameConfig(impostorCount = 1, clueSeconds = 60, tieBreak = TieBreakRule.NOBODY_SCORES),
            words = DefaultContent.words.take(3),
            challenges = DefaultContent.challenges.take(2),
        )
        val json = GameJson.encodePreset(preset)
        assertTrue(json.contains("\"NOBODY_SCORES\""))
        assertEquals(preset, GameJson.decodePreset(json))
    }

    @Test
    fun `preset con claves desconocidas sigue cargando`() {
        val json = """{"name":"Futuro","playerNames":["A","B","C"],"campoNuevo":true}"""
        assertEquals("Futuro", GameJson.decodePreset(json).name)
    }

    @Test
    fun `una partida en curso se serializa con discriminador y se restaura igual`() {
        val reducer = testReducer()
        val reveal = reducer.reduce(reducer.lobbyWith("Ana", "Bruno", "Carla"), GameAction.StartGame)
            .valid() as GameState.RoleReveal
        val clue: GameState = reducer.revealAll(reveal)

        val json = GameJson.encodeState(clue)
        assertTrue(json.contains("\"type\": \"turn_or_clue\""))
        assertEquals(clue, GameJson.decodeState(json))
    }

    @Test
    fun `FilePresetStore guarda y lista presets`() {
        val dir = Files.createTempDirectory("presets").toFile()
        val store = FilePresetStore(dir)
        store.save(GamePreset(name = "Clase 2DAM", playerNames = listOf("A", "B", "C")))
        store.save(GamePreset(name = "Amigos"))

        assertEquals(listOf("Amigos", "Clase 2DAM"), store.loadAll().map { it.name })
        store.delete("Amigos")
        assertEquals(listOf("Clase 2DAM"), store.loadAll().map { it.name })
        dir.deleteRecursively()
    }
}
