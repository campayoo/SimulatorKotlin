# Infiltrado: juego party de deducción social (Kotlin + Jetpack Compose)

Juego por rondas para jugar en local con un solo móvil que va pasando de mano en mano (*pass-and-play*).
En cada ronda hay una palabra secreta. Los **civiles** la ven. El **impostor** solo ve la categoría, y a veces una pista vaga.
Cada jugador da una pista en voz alta mientras corre el temporizador. Después todos votan a quién creen que es el impostor.

## Stack

- **Kotlin 2.1** con `sealed interface`, `data class`, `StateFlow` y `SharedFlow`.
- **Jetpack Compose** con Material 3.
- **kotlinx.coroutines** para el temporizador, que es un `Job` cancelable dentro del motor.
- **kotlinx.serialization** para guardar presets, el historial y el estado completo de la partida en JSON.
- **JUnit 4** y `kotlinx-coroutines-test` para probar el temporizador con tiempo virtual.

## Arquitectura (orden de construcción)

```
domain/            ← sin Android: se puede testear en la JVM
  Models.kt        Player, Role, Challenge, WordCard, SecretCard, GameConfig, RoundOutcome, Session, GamePreset
  GameState.kt     sealed interface GameState (máquina de estados) + GameAction + GameEvent + Transition
  GameRules.kt     recuento de votos, desempate y puntuación (reglas puras)
  GameReducer.kt   (estado, acción) -> Transition.Valid | Transition.Invalid(motivo)
  GameEngine.kt    StateFlow<GameState>, SharedFlow<GameEvent> y el temporizador con coroutines
data/
  GameJson.kt      helpers de serialización (presets, historial, estado)
  PresetStore.kt   un fichero JSON por preset en filesDir/presets
  DefaultContent.kt  mazo de palabras y retos de serie
ui/
  GameViewModel.kt usa viewModelScope y SavedStateHandle; aquí no hay reglas de juego
  GameScreen.kt    `when (state)` exhaustivo, más los @Preview
  screens/         un composable por estado
```

### Máquina de estados

```
Lobby ─StartGame→ RoleReveal ─(último oculta su carta)→ TurnOrClue ─GoToVoting/tiempo→ Voting
  ▲                    ▲                                                                  │
  │                    └──────────── NextRound ←── RoundResult ←──(último voto)───────────┘
  │                                                    │ EndGame / última ronda
  └──────── BackToLobby ←── FinalSummary ←─────────────┘
                              └─Rematch→ RoleReveal (ronda 1, mismos jugadores)
```

Si una acción no tiene sentido en el estado actual (por ejemplo, votar desde el lobby), el reducer la rechaza.
El estado no cambia y la UI recibe un `GameEvent.Rejected` con el motivo, que muestra en un snackbar.

### Temporizador

- La UI no cuenta el tiempo: solo pinta `TurnOrClue.timer`.
- El `GameEngine` mantiene un único `Job` de ticker, y solo mientras el estado sea `TurnOrClue` con el reloj en marcha.
  Al pausar, pasar a votación, abandonar la partida o agotar el tiempo, el job se cancela solo. Así no quedan coroutines huérfanas.
- Cada tick resta el tiempo real transcurrido, medido con un reloj monotónico, en vez de restar 100 ms a ciegas.
  Así no se acumula desfase. Al reanudar se toma una marca de tiempo nueva, de modo que la pausa no descuenta tiempo.

## Reglas y decisiones tomadas

Todas se pueden cambiar en `GameConfig`, `ScoringRules` o `GameRules`:

| Situación | Decisión por defecto | Dónde se cambia |
|---|---|---|
| Empate en la votación | Nadie es expulsado y **el impostor se escapa** | `GameConfig.tieBreak` (`NOBODY_SCORES` = ronda nula) |
| Varios impostores | Basta con expulsar a uno para que ganen los civiles | `GameRules.decideWinner` |
| Puntos | Civiles: +1 si gana su equipo y +1 si votaron a un impostor. Impostor: +3 si sobrevive | `ScoringRules` |
| Autovoto | Prohibido | `GameConfig.allowSelfVote` |
| Orden de voto | Por turnos, en el orden de los jugadores (*pass-and-play*) | `GameReducer.reduceVoting` |
| Tiempo agotado | Se pasa solo a la votación | `GameConfig.autoVoteOnTimeout` |
| Empate final a puntos | La victoria se comparte | `GameRules.winnersOf` |
| La app muere en mitad de la partida | Se restaura, pero con la carta oculta y el reloj en pausa | `GameViewModel.restoreState` |

## Ejecutar

1. Abre la carpeta en Android Studio (Ladybug o posterior, con JDK 17).
2. Ejecuta la configuración `app` en un emulador o en un móvil con Android 7.0 o superior.
3. Para lanzar los tests: `./gradlew testDebugUnitTest`, o en Windows `gradlew.bat testDebugUnitTest`.

## Tests

- `GameReducerTest` comprueba las transiciones válidas e inválidas, el mínimo de jugadores, el revelado, la votación (autovoto, voto fuera de turno y voto duplicado), la puntuación y los desempates, y el paso del resumen final a la revancha.
- `GameEngineTest` comprueba la cuenta atrás, la expiración con y sin paso automático a votación, la pausa y reanudación, y la cancelación del ticker al cambiar de estado. Todo con tiempo virtual.
- `GameJsonTest` hace ida y vuelta por JSON de presets y del estado de partida, prueba la tolerancia a claves desconocidas y el `FilePresetStore`.
