# Cómo contribuir

Gracias por querer mejorar Infiltrado. Estas son las normas del proyecto.

## Antes de empezar

- Abre un *issue* para comentar cambios grandes antes de programarlos.
- Requisitos: Android Studio Ladybug o posterior y JDK 17.

## Reglas de arquitectura

1. **Las reglas del juego viven en el dominio** (`domain/`), nunca en un `@Composable`. Si una pantalla necesita decidir algo, eso es una acción nueva o un dato nuevo en el estado.
2. **Cada estado nuevo** se añade a `GameState`. El `when` exhaustivo de `GameScreen` no compilará hasta que tenga pantalla.
3. **Cada acción nueva** se valida en `GameReducer` y devuelve `Transition.Invalid` con un motivo legible cuando no aplica.
4. **El temporizador** solo lo gestiona `GameEngine`. La UI pinta `TimerState` y no usa `delay`.
5. **Todo lo que va en el estado es `@Serializable`**, para que la partida pueda guardarse y restaurarse.

## Estilo visual

- Usa los componentes de `ui/components`: `StickerCard`, `InkButton`, `PlayerAvatar` y `Badge`.
- Solo puede haber una acción amarilla (`InkButtonStyle.Sun`) por pantalla.
- Los colores salen de `GameTheme.colors` y `MaterialTheme`. No pongas colores fijos en las pantallas salvo en la carta secreta.

## Tests

```bash
./gradlew testDebugUnitTest
```

- Cada regla nueva lleva su test en `GameReducerTest` o `GameEngineTest`.
- Si cambias una pantalla, el CI regenera las capturas. Revísalas en la rama `ci-output`.

## Commits

Usa mensajes en español, en imperativo y con una primera línea corta, por ejemplo `Añade filtro de categorías al lobby`.
