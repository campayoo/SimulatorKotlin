# Changelog

Todos los cambios relevantes del proyecto. El formato sigue [Keep a Changelog](https://keepachangelog.com/es-ES/1.1.0/).

## [1.2.0] — 2026-12-15

### Añadido
- Identidad visual propia en la app, compartida con la web: tarjetas tipo "pegatina" con sombra dura, botones que se hunden al pulsarlos, avatares de color por jugador, chapas y podio final.
- Tipografías Bricolage Grotesque (titulares) y Atkinson Hyperlegible (texto), empaquetadas en la app y en la web.
- La carta secreta gira en 3D al revelarla.
- Esfera del temporizador con marcas y orden de palabra con avatares.
- Votación en rejilla de jugadores y barras de votos animadas en el resultado.
- Tema oscuro con la misma paleta de marca.
- Web con tres páginas: portada, guía de juego y documentación técnica con una máquina de estados interactiva.
- Referencia de la API con Dokka, publicada en `/api`.
- Capturas extra (tema oscuro, carta del impostor, carta boca abajo) y rama `ci-output` con capturas y log de cada build.

### Cambiado
- Se deja de usar el color dinámico de Android 12+ para mantener la identidad de la marca.

## [1.1.0] — 2026-12-14

### Añadido
- Última oportunidad del impostor, turno de pista guiado, filtro de categorías y mazo de 144 palabras.
- Importar y exportar presets en JSON, y recuerdo del último lobby.
- Tests de UI con Robolectric y capturas con Roborazzi.
- CI con GitHub Actions y web en GitHub Pages con el APK descargable.

### Corregido
- Compatibilidad con rutas no ASCII en Windows (OneDrive).
- Pantallas desplazables en móviles pequeños.

## [1.0.0] — 2026-12-14

### Añadido
- Máquina de estados (`GameState`), reducer puro, motor con temporizador basado en coroutines y UI en Compose.
