package com.campayo.infiltrado.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.campayo.infiltrado.data.DefaultContent
import com.campayo.infiltrado.data.FilePresetStore
import com.campayo.infiltrado.data.GameJson
import com.campayo.infiltrado.data.PresetStore
import com.campayo.infiltrado.data.toPreset
import com.campayo.infiltrado.domain.GameAction
import com.campayo.infiltrado.domain.GameEngine
import com.campayo.infiltrado.domain.GameEvent
import com.campayo.infiltrado.domain.GamePreset
import com.campayo.infiltrado.domain.GameState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Puente entre Compose y el [GameEngine]. Aquí NO hay reglas de juego: solo
 *  - crea el motor con `viewModelScope` (el timer muere con el ViewModel, sin fugas),
 *  - persiste el estado en [SavedStateHandle] para sobrevivir a la muerte del proceso,
 *  - gestiona los presets en disco (IO fuera del hilo principal).
 *
 * El constructor (Application, SavedStateHandle) lo soporta la factoría por defecto de `viewModel()`.
 */
class GameViewModel(
    application: Application,
    private val savedStateHandle: SavedStateHandle,
) : AndroidViewModel(application) {

    private val presetStore: PresetStore = FilePresetStore(File(application.filesDir, "presets"))

    /** Último lobby usado: al abrir la app el grupo y las reglas siguen ahí. */
    private val lastLobbyFile = File(application.filesDir, "last_lobby.json")

    private val engine = GameEngine(
        scope = viewModelScope,
        initialState = restoreState() ?: loadLastLobby() ?: DefaultContent.lobby(),
    )

    val state: StateFlow<GameState> = engine.state
    val events: SharedFlow<GameEvent> = engine.events

    private val _savedPresets = MutableStateFlow<List<GamePreset>>(emptyList())
    val savedPresets: StateFlow<List<GamePreset>> = _savedPresets.asStateFlow()

    /** Mensajes informativos para el snackbar (importar/exportar...). */
    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    init {
        refreshPresets()
        viewModelScope.launch {
            engine.state
                // Los ticks del reloj no se guardan uno a uno (10/s): solo cambios "estructurales".
                .distinctUntilChanged { old, new ->
                    old is GameState.TurnOrClue && new is GameState.TurnOrClue &&
                        old.timer.isRunning == new.timer.isRunning
                }
                .collect { savedStateHandle[KEY_STATE] = GameJson.encodeState(it) }
        }
        viewModelScope.launch {
            engine.state.filterIsInstance<GameState.Lobby>().distinctUntilChanged().collect { lobby ->
                withContext(Dispatchers.IO) {
                    runCatching { lastLobbyFile.writeText(GameJson.encodeState(lobby)) }
                }
            }
        }
    }

    fun dispatch(action: GameAction) {
        engine.dispatch(action)
    }

    fun saveCurrentAsPreset(name: String) {
        val lobby = state.value as? GameState.Lobby ?: return
        if (name.isBlank()) return
        viewModelScope.launch {
            withContext(Dispatchers.IO) { presetStore.save(lobby.toPreset(name)) }
            refreshPresets()
        }
    }

    fun deletePreset(name: String) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { presetStore.delete(name) }
            refreshPresets()
        }
    }

    /** Importa un preset desde un .json elegido con el selector de archivos, lo guarda y lo carga. */
    fun importPreset(uri: Uri) {
        viewModelScope.launch {
            val preset = withContext(Dispatchers.IO) {
                runCatching {
                    val text = getApplication<Application>().contentResolver.openInputStream(uri)
                        ?.bufferedReader()?.use { it.readText() }
                        ?: error("No se pudo leer el archivo")
                    GameJson.decodePreset(text).also(presetStore::save)
                }
            }
            preset.onSuccess {
                engine.dispatch(GameAction.LoadPreset(it))
                refreshPresets()
                _messages.tryEmit("Preset «${it.name}» importado")
            }.onFailure { _messages.tryEmit("Ese archivo no es un preset válido") }
        }
    }

    /** Exporta el lobby actual como preset .json al destino elegido por el usuario. */
    fun exportPreset(uri: Uri, name: String) {
        val lobby = state.value as? GameState.Lobby ?: return
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    getApplication<Application>().contentResolver.openOutputStream(uri, "wt")?.bufferedWriter()?.use {
                        it.write(GameJson.encodePreset(lobby.toPreset(name)))
                    } ?: error("No se pudo escribir")
                }.isSuccess
            }
            _messages.tryEmit(if (ok) "Preset exportado" else "No se pudo exportar el preset")
        }
    }

    fun exportHistoryJson(): String = when (val s = state.value) {
        is GameState.InGame -> GameJson.encodeHistory(s.session.history)
        is GameState.Lobby -> "[]"
    }

    private fun refreshPresets() {
        viewModelScope.launch {
            _savedPresets.value = withContext(Dispatchers.IO) { presetStore.loadAll() }
        }
    }

    /**
     * Al volver de la muerte del proceso: se oculta cualquier carta abierta (privacidad) y se pausa
     * el reloj, para que nadie pierda tiempo de su turno mientras la app estaba cerrada.
     */
    private fun restoreState(): GameState? {
        val json = savedStateHandle.get<String>(KEY_STATE) ?: return null
        val restored = runCatching { GameJson.decodeState(json) }.getOrNull() ?: return null
        return when (restored) {
            is GameState.RoleReveal -> restored.copy(isCardVisible = false)
            is GameState.TurnOrClue -> restored.copy(timer = restored.timer.copy(isRunning = false))
            else -> restored
        }
    }

    private fun loadLastLobby(): GameState.Lobby? = runCatching {
        GameJson.decodeState(lastLobbyFile.readText()) as GameState.Lobby
    }.getOrNull()?.let { lobby ->
        // Si el mazo de serie ha crecido en una versión nueva, se usa el actual.
        if (lobby.presetName == DefaultContent.PRESET_NAME) {
            lobby.copy(deck = DefaultContent.words, challenges = DefaultContent.challenges)
        } else {
            lobby
        }
    }

    private companion object {
        const val KEY_STATE = "game_state_json"
    }
}
