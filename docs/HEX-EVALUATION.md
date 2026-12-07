# Evaluación: usar Hex como base del teclado

> Fecha: 2026-12-07  
> Repo evaluado: `anomalyco/hex` (rama `dev`, carpeta `android/`)

## 1. ¿Está en GitHub y es open source?

Sí.

- **Repositorio:** https://github.com/anomalyco/hex
- **Código Android:** https://github.com/anomalyco/hex/tree/dev/android
- **Licencia:** **MIT** (`LICENSE` en la raíz). Permite usar, modificar, redistribuir
  y vender el código, conservando el aviso de copyright y la licencia.
- **APK de prueba:** `anoma.ly/hex/android` (Hex Preview, Android 12+).
- **No es GPL-3.0.** Si se usa como base, ya no existe la obligación de copyleft
  que imponía HeliBoard. Se puede mantener MIT o relicenciar el fork como
  GPL-3.0 (MIT es compatible con GPL-3.0, pero no al revés).

## 2. Qué es Hex Android

Un IME completo, no un teclado mínimo:

- Kotlin + Jetpack Compose para la app y **vistas nativas** para las teclas.
- Dictado **offline** con Whisper (`whisper.cpp` + modelo GGUF) y, opcionalmente,
  Parakeet para inglés.
- Barra de sugerencias, autocorrección, swipe typing y modelo de lenguaje propio
  (HXTM) para varios idiomas.
- Varias páginas de símbolos, emoji, portapapeles, ajustes y "Labs".
- `InputMethodService` propio: `ly.anoma.hex.keyboard.HexKeyboard`.
- Tamaño del APK: ~70 MB. `minSdk 31` (Android 12+), `targetSdk 36`,
  solo `arm64-v8a`.

## 3. Lo que ya resuelve (muy relevante para Termux)

Hex ya contempla explícitamente los editores `TYPE_NULL`, que es exactamente lo
que usa Termux. En `FieldTyping.kt`:

```kotlin
keyEvents = kind == InputType.TYPE_NULL
```

Y en `KeyboardEngine.kt`, para un `keyEventEditor`:

- No lee texto (`getTextBeforeCursor` no es fiable en Termux).
- Delete envía `KEYCODE_DEL` real, una pulsación por pulsación.
- Enter envía `EnterPress.Key` cuando el editor no tiene acción.
- El cursor de la barra espaciadora usa `KEYCODE_DPAD_LEFT/RIGHT`.
- Desactiva sugerencias, autocorrección, swipe y comillas inteligentes.
- `commitText()` se usa para insertar letras y dictado.

Esto elimina los dos riesgos más caros del plan original:

1. **Inserción de texto bajo `TYPE_NULL`** (ya resuelto y probado por Hex).
2. **Dictado offline** (Whisper ya integrado, sin depender del motor del sistema).

Además, Termux ya trae su propia fila de teclas extra (ESC, CTRL, ALT, TAB,
flechas), así que no es imprescindible añadirlas al teclado.

## 4. Lo que falta para el objetivo de Termux

En `TYPE_NULL`, Hex desactiva deliberadamente la barra de sugerencias:

- No hay autocompletado de comandos.
- No hay autocorrección limitada a una lista de comandos.
- No hay buffer local de la línea (Hex no lo necesita porque no sugiere).
- No hay preferencia `terminal_autocorrect`.
- No hay lista `commands.txt` ni detección de "posición de comando".

Es decir: **Hex resuelve la infraestructura; nosotros añadimos la capa de
terminal.**

## 5. Puntos de integración concretos

Archivos relevantes del repo de Hex:

| Archivo | Uso |
|---|---|
| `android/app/src/main/java/ly/anoma/hex/keyboard/HexKeyboard.kt` | `InputMethodService`, ciclo de vida, `commitText` del portapapeles |
| `.../keyboard/KeyboardEngine.kt` | Motor central: `startInput`, `letter`, `type`, `space`, `delete`, `enter`, `showSuggestions`, `pickSuggestion` |
| `.../keyboard/FieldTyping.kt` | Detección de `TYPE_NULL`, password, URL, etc. |
| `.../keyboard/KeyboardTextTarget.kt` | Abstracción del `InputConnection` |
| `.../keyboard/StripView.kt` | Barra de sugerencias (3 slots) |
| `.../typing/TypingWord.kt` | `Suggestion` y `Suggestion.Kind` reutilizables |
| `.../keyboard/KeyPads.kt` | Pads numéricos; no afecta al modo terminal |
| `android/app/src/main/res/values/strings*.xml` | Textos de ajustes |

### Diseño propuesto (mínimo y controlado)

Nuevo paquete `ly.anoma.hex.term`:

- `CommandRepository.kt`
  - Carga `res/raw/commands.txt`.
  - `complete(prefix, limit)` por prefijo.
  - `autocorrect(token)` fuzzy a distancia 1, solo si hay un único candidato.
- `CommandContextDetector.kt`
  - `isCommandPosition(beforeCursor)` con la lógica del plan.
- `TerminalLineBuffer.kt`
  - Mantiene la línea actual porque Termux no permite leerla.
  - Se actualiza en letras, delete, space, enter y Ctrl+C.
  - Se reinicia al cambiar de campo.
- `TerminalMode.kt`
  - Estado del modo terminal y preferencia `terminal_autocorrect`.

Integración en `KeyboardEngine`:

1. En `startInput`, si `FieldTyping.keyEvents` es verdadero, activar
   `terminalMode`, limpiar el buffer y mostrar sugerencias de comandos.
2. En `letter`, `type`, `space`, `delete` y `enter`, actualizar el buffer.
3. En `showSuggestions`, si estamos en terminal, sustituir el strip del modelo
   por `CommandRepository.complete(...)`.
4. En espacio/enter, si `autocorrect` está activo y el token es un comando,
   reemplazar con `deleteBefore(token.length)` + `commitText(correction + " ")`.
5. `StripView` no cambia: sigue mostrando `List<Suggestion?>`.

No se toca el motor de diccionarios, el modelo HXTM ni el dictado.

### UI

- Nueva preferencia en ajustes: **"Autocorregir comandos en terminal"**
  (por defecto activada).
- La barra de sugerencias aparece solo en `TYPE_NULL`.
- El botón de dictado ya existe (tecla Hex); no hay que implementarlo.

## 6. Requisitos de compilación

Del `android/README.md` y `app/build.gradle.kts`:

- JDK **21**
- Android SDK **36**
- NDK **27.2.12479018**
- CMake **3.22.1**
- Gradle **8.11.1** (wrapper incluido)
- `minSdk 31`, `targetSdk 36`, `arm64-v8a`
- El build descarga y compila `whisper.cpp` y `transcribe.cpp` (NDK/CMake).
- También descarga el modelo `ggml-tiny-q5_1.bin` (~75 MB) desde HuggingFace.

Esto es viable en GitHub Actions, pero más pesado que un IME mínimo:

- Hay que instalar NDK y CMake con `sdkmanager`.
- El primer build puede tardar bastante (compilación nativa + descarga).
- No se puede compilar en este entorno local (no hay JDK/SDK), igual que en
  `AndroidMenuApp`.

## 7. Ventajas y desventajas frente a las alternativas

| Criterio | Hex (MIT) | HeliBoard (GPL-3.0) | IME mínimo propio |
|---|---|---|---|
| Dictado offline | **Ya incluido (Whisper)** | No | Habría que integrarlo |
| `TYPE_NULL` / Termux | **Ya resuelto** | Hay que adaptarlo | Hay que implementarlo |
| Barra de sugerencias | **Ya existe** | Ya existe, compleja | Hay que crearla |
| Añadir comandos | Moderado | Complejo (motor de diccionarios) | Fácil (todo propio) |
| Tamaño / complejidad | Alto (~70 MB, NDK) | Muy alto (~35k líneas) | Bajo |
| Licencia | MIT | GPL-3.0 | Libre |
| Android mínimo | 12 (API 31) | 21 | El que elijamos |
| Mantenimiento | Fork de un repo muy activo | Fork grande | Todo nuestro |

## 8. Recomendación

> **Decisión final (2026-12-07):** se eligió **Unexpected Keyboard** como base
> por ser terminal-first, ligero (`minSdk 21`), GPL-3.0 y tener ya la
> infraestructura de sugerencias en curso. Hex queda como referencia para una
> futura integración opcional de Whisper. Esta sección conserva el análisis que
> llevó a evaluar Hex.

**Usar Hex como base y añadirle el modo terminal.** Es la opción que más riesgos
elimina (voz + `TYPE_NULL`) y la que más se acerca a "solo mejorarlo". El trabajo
nuevo queda acotado a la capa de comandos, que es justo la parte que el plan ya
tenía diseñada.

Decisiones que hay que confirmar antes de copiar el árbol:

1. **Base:** fork de `anomalyco/hex` (rama `dev`, carpeta `android/`).
2. **Licencia del fork:** mantener **MIT** (recomendado) o relicenciar a GPL-3.0.
3. **Nombre/ID:** p. ej. `Termux Keyboard`, `applicationId com.termuxkeyboard`
   (para no chocar con Hex).
4. **Alcance inicial:** solo `arm64-v8a` y Android 12+, o ampliar.

Si se confirma, el primer paso técnico será copiar `android/` + los recursos
necesarios (`resources/audio/sounds`, fixtures de tests) a este repo, ajustar
las rutas del build, y empezar por `CommandContextDetector` +
`CommandRepository` + tests antes de tocar `KeyboardEngine`.
