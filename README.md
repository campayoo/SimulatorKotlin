<div align="center">

<img src="docs/icon.svg" width="96" alt="Icono de Infiltrado">

# Infiltrado

**Uno de vosotros no sabe la palabra.**
Juego party de deducción social para Android. Se juega en grupo con un solo móvil que va pasando de mano en mano.

[![Android CI + Pages](https://github.com/campayoo/SimulatorKotlin/actions/workflows/android.yml/badge.svg)](https://github.com/campayoo/SimulatorKotlin/actions/workflows/android.yml)
![Kotlin](https://img.shields.io/badge/Kotlin-2.1-7F52FF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)
![minSdk](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)

[**Web y APK**](https://campayoo.github.io/SimulatorKotlin/) · [Guía de juego](https://campayoo.github.io/SimulatorKotlin/guia.html) · [Documentación técnica](https://campayoo.github.io/SimulatorKotlin/documentacion.html) · [API (Dokka)](https://campayoo.github.io/SimulatorKotlin/api/)

</div>

---

<p align="center">
  <img src="docs/screens/1.png" width="15%" alt="Lobby">
  <img src="docs/screens/2.png" width="15%" alt="Carta secreta">
  <img src="docs/screens/3.png" width="15%" alt="Fase de pistas">
  <img src="docs/screens/4.png" width="15%" alt="Votación">
  <img src="docs/screens/5.png" width="15%" alt="Resultado">
  <img src="docs/screens/6.png" width="15%" alt="Clasificación">
</p>
<p align="center"><sub>Capturas generadas automáticamente por los tests (Robolectric + Roborazzi) en cada push.</sub></p>

<p align="center">
  <img src="docs/screens/9.png" width="15%" alt="Carta boca abajo">
  <img src="docs/screens/7.png" width="15%" alt="Carta del impostor">
  <img src="docs/screens/8.png" width="15%" alt="Lobby en tema oscuro">
</p>

## Cómo se juega

1. **Mirad vuestras cartas.** El móvil pasa de mano en mano. Los **civiles** ven la palabra secreta y el **impostor** solo ve la categoría, y quizá una pista vaga.
2. **Dad una pista.** Por turnos y contra reloj, cada uno dice algo sobre la palabra sin desvelarla. La app indica a quién le toca.
3. **Votad.** Cada jugador vota en secreto. El más votado queda expulsado.
4. **Última oportunidad.** Si pilláis al impostor, aún puede **robar la ronda** si adivina la palabra entre 4 opciones.

Al final de la partida hay una clasificación, y con "Revancha" empezáis otra con los mismos jugadores.

## Funciones

- De 3 a 12 jugadores, con 1 o más impostores (siempre menos que los civiles).
- **144 palabras en 12 categorías**, con filtro de categorías y sin repetir palabras hasta agotar el mazo.
- Pista opcional para el impostor y **retos individuales** ("di tu pista susurrando", etc.).
- Temporizador de 15 s a 10 min, con pausa, turno de palabra guiado y paso automático a la votación.
- Empates configurables, autovoto opcional y "última oportunidad" opcional.
- **Presets en JSON**: puedes guardar, cargar, importar y exportar tu grupo, tus reglas y tus mazos de palabras.
- El grupo y las reglas se recuerdan al reabrir la app, y una partida a medias sobrevive a que Android cierre la app.
- Durante la partida la pantalla no se apaga, el móvil vibra al acabar el tiempo y el botón "atrás" pide confirmación antes de salir.
- Diseño propio, compartido con la web: tarjetas tipo "pegatina" con sombra dura, la carta secreta que gira en 3D, un avatar de color por jugador, podio final y tema claro y oscuro.

## Stack

| | |
|---|---|
| Lenguaje | Kotlin 2.1 (`sealed interface`, `data class`, `StateFlow`, `SharedFlow`) |
| UI | Jetpack Compose + Material 3 con tema de marca propio (Bricolage Grotesque + Atkinson Hyperlegible) |
| Asincronía | `kotlinx.coroutines`: el temporizador es un `Job` cancelable |
| Persistencia | `kotlinx.serialization` (JSON) + `SavedStateHandle` + almacenamiento de archivos del sistema |
| Tests | JUnit 4, `kotlinx-coroutines-test` (tiempo virtual), Compose UI Test, Robolectric, Roborazzi |
| Documentación | KDoc + Dokka, guía de juego y documentación técnica en GitHub Pages |
| CI/CD | GitHub Actions: tests, capturas, APK, Dokka y publicación en GitHub Pages |

## Arquitectura

Lo construí en este orden: primero el dominio y la máquina de estados, luego el motor con coroutines y por último la UI.

```
app/src/main/java/com/campayo/infiltrado/
├── domain/                 ← Kotlin puro, sin Android
│   ├── Models.kt           Player, Role, Challenge, WordCard, SecretCard, GameConfig, RoundOutcome, Session, GamePreset
│   ├── GameState.kt        sealed interface GameState + GameAction + GameEvent + Transition
│   ├── GameRules.kt        recuento de votos, desempate, puntuación y última oportunidad
│   ├── GameReducer.kt      (estado, acción) → Transition.Valid | Transition.Invalid(motivo)
│   └── GameEngine.kt       StateFlow<GameState>, SharedFlow<GameEvent> y temporizador con coroutines
├── data/
│   ├── GameJson.kt         serializar y deserializar presets, historial y estado
│   ├── PresetStore.kt      un .json por preset
│   └── DefaultContent.kt   mazo y retos de serie
└── ui/
    ├── GameViewModel.kt    viewModelScope, SavedStateHandle, importar/exportar y último lobby
    ├── GameScreen.kt       when (state) exhaustivo, BackHandler y previews
    ├── screens/            una pantalla por estado
    ├── components/         pegatinas, botones, avatares y chapas de la marca
    └── theme/              paleta, tipografías y colores del juego
```

### Máquina de estados

```mermaid
stateDiagram-v2
    [*] --> Lobby
    Lobby --> RoleReveal: StartGame
    RoleReveal --> RoleReveal: RevealCard / HideCardAndPass
    RoleReveal --> TurnOrClue: el último oculta su carta
    TurnOrClue --> Voting: GoToVoting / tiempo agotado
    Voting --> ImpostorGuess: expulsado = impostor (última oportunidad activa)
    Voting --> RoundResult: último voto
    ImpostorGuess --> RoundResult: GuessWord
    RoundResult --> RoleReveal: NextRound
    RoundResult --> FinalSummary: EndGame / última ronda
    FinalSummary --> RoleReveal: Rematch
    FinalSummary --> Lobby: BackToLobby
```

- **El reducer es una función pura.** Si una acción no tiene sentido en el estado actual (votar desde el lobby, votar fuera de turno, votarse a uno mismo...), devuelve `Transition.Invalid` con el motivo. El estado no cambia y la UI muestra un snackbar.
- **La UI no tiene lógica.** `GameScreen` hace un `when` sin `else`, así que si se añade un estado nuevo el proyecto no compila hasta que alguna pantalla lo pinte.
- **Temporizador.** El `GameEngine` mantiene un único `Job` de ticker, y solo mientras el estado sea `TurnOrClue` con el reloj en marcha. Pausar, votar, abandonar o agotar el tiempo lo cancelan automáticamente. Cada tick descuenta el tiempo real transcurrido, medido con un reloj monotónico, así que no se desajusta y la pausa no descuenta tiempo.

## Reglas y decisiones de diseño

Todas se cambian en un solo sitio:

| Situación | Por defecto | Dónde se cambia |
|---|---|---|
| Empate en la votación | Nadie es expulsado y **el impostor se escapa** | `GameConfig.tieBreak` (`NOBODY_SCORES` = ronda nula) |
| Expulsan a un impostor | Tiene una **última oportunidad** para adivinar la palabra entre 4 opciones de su misma categoría | `GameConfig.impostorLastChance` |
| Varios impostores | Basta con expulsar a uno para que ganen los civiles | `GameRules.decideWinner` |
| Puntos | Civiles: +1 si gana su equipo y +1 si votaron a un impostor. Impostor: +3 si sobrevive y +1 extra si roba la ronda adivinando | `ScoringRules` |
| Adivinar la palabra | Da igual que use mayúsculas o tildes | `GameRules.isCorrectGuess` |
| Orden de voto | Por turnos, en el orden de los jugadores | `GameReducer.reduceVoting` |
| Empate final a puntos | La victoria se comparte | `GameRules.winnersOf` |
| La app muere en mitad de la partida | Se restaura con la carta oculta y el reloj en pausa | `GameViewModel.restoreState` |

## Tests

```bash
./gradlew testDebugUnitTest            # 39 tests en la JVM, sin emulador (también se ejecutan en el CI)
./gradlew dokkaHtml                    # referencia de la API en app/build/dokka/html
./gradlew connectedDebugAndroidTest    # los mismos flujos de UI en emulador o móvil
```

- **`GameReducerTest`** (16): transiciones válidas e inválidas, revelado, votación (autovoto, fuera de turno, duplicado), puntuación, desempates, última oportunidad, rotación de turnos, filtro de categorías, palabras sin repetir y revancha.
- **`GameEngineTest`** (6): cuenta atrás, expiración con y sin votación automática, pausa y reanudación, cancelación del ticker al salir de la fase y acciones inválidas. Todo con **tiempo virtual**.
- **`GameJsonTest`** (4): ida y vuelta de presets y del estado de partida, claves desconocidas y `FilePresetStore`.
- **`GameFlowRobolectricTest`** (4): la app real (Activity + ViewModel + Compose) en la JVM con Robolectric. Juega una partida completa, comprueba el aviso de nombre duplicado, el botón desactivado con menos de 3 jugadores y el abandono de partida.
- **`ScreenshotTest`** (9): pinta cada pantalla con Roborazzi (también el tema oscuro y la carta del impostor) y guarda las capturas en `docs/screens/`, que usan la web y este README.
- **`GameFlowTest`** (`androidTest`): los mismos flujos como test instrumentado en emulador o móvil.

## Ejecutar el proyecto

1. Clona el repo y ábrelo con Android Studio (Ladybug o posterior, JDK 17).
2. Ejecuta `app` en un emulador o en un móvil con Android 8.0 o superior.

> Si el proyecto está en una ruta con tildes o apóstrofos (por ejemplo, en OneDrive), `build.gradle.kts` saca automáticamente la carpeta `build` a `~/.infiltrado-build`. Sin eso, Gradle no encuentra las clases de test en Windows.

## CI/CD

En cada push, [`android.yml`](.github/workflows/android.yml) pasa los tests, regenera las capturas, compila el APK y genera la API con Dokka. En `main`, además, publica [`docs/`](docs/) en **GitHub Pages** con todo eso: portada, guía, documentación, capturas, APK descargable y referencia de la API.

## Documentación

- [Guía de juego](https://campayoo.github.io/SimulatorKotlin/guia.html): reglas, puntuación, ejemplo, estrategia y preguntas frecuentes.
- [Documentación técnica](https://campayoo.github.io/SimulatorKotlin/documentacion.html): arquitectura, máquina de estados interactiva, temporizador, formato de presets, tests y CI.
- [API](https://campayoo.github.io/SimulatorKotlin/api/): generada con Dokka a partir del KDoc.
- [CHANGELOG.md](CHANGELOG.md) y [CONTRIBUTING.md](CONTRIBUTING.md).

---

Hecho por **Pablo Campayo Viñes**, estudiante de 2.º de DAM en el IES Abastos (Valencia). [GitHub](https://github.com/campayoo)
