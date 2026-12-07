# Handoff — Termux Keyboard

## Último cambio

- **Herramienta:** OpenCode
- **Qué:** MVP completo sobre el fork de Unexpected Keyboard: barra de comandos,
  buffer local de línea, dictado en proceso, puntuación hablada, preferencias,
  tecla `dictate`, tests JUnit y CI. Además se instaló el SDK de Android
  (`platforms;android-36`, `build-tools;36.0.0`) en `/opt/android-sdk` para
  intentar compilar en local.
- **Estado:** rama `termux` publicada en
  https://github.com/ivanJossephChuctayaPaucar/TermuxKeyboard. CI verde
  ([run 47931380643](https://github.com/ivanJossephChuctayaPaucar/TermuxKeyboard/actions/runs/47931380643)):
  tests, `assembleDebug` y artefacto APK correctos.
- **APK:** `Termux-Keyboard-debug.apk` (3,3 MB, `com.termuxkeyboard.debug`,
  `0.1.0-termux`), con `assets/commands.txt` y `libcdict_java.so` para
  arm64-v8a, armeabi-v7a, x86 y x86_64. Descargado en
  `/root/tk-artifact/` para revisión.

## Decisiones (cerradas)

| Tema | Decisión |
|---|---|
| Base | **Unexpected Keyboard** (`Julow/Unexpected-Keyboard`), rama `termux`. |
| Licencia | **GPL-3.0**, se conserva `LICENSE`. |
| Nombre / ID | **Termux Keyboard** / `com.termuxkeyboard` (debug `.debug`). |
| Paquete Java | Se conserva `juloo.keyboard2` para facilitar merges con upstream. |
| Voz | `SpeechRecognizer` en proceso; on-device en Android 12+ y `EXTRA_PREFER_OFFLINE` si no. Sin Whisper en el MVP. |
| Comandos | `assets/commands.txt` + fichero opcional del usuario + ranking por uso. |
| Inserción | `commitText()` + `deleteSurroundingText()` (Termux los soporta). |
| Texto dictado | Se inserta tal cual, nunca pasa por autocorrección. |

## Qué está implementado

### Lógica pura (sin Android, con tests)

- `termux/CommandLine.java` — buffer local de la línea; actualización por
  texto/backspace/borrado/flechas/Home/End/Enter; invalidación tras Tab,
  historial, Escape o Ctrl no modelado; manejo de pegado multilínea.
- `termux/Command.java` — prefijo, ranking por uso, fuzzy **solo** con un único
  candidato a distancia 1, deduplicación.
- `termux/SpokenPunctuation.java` — puntuación hablada es/en para símbolos de
  terminal (`guion`, `punto`, `barra`, `tuberia`, `mayor que`, …).

### Capa Android

- `termux/TerminalMode.java` — orquestador; implementa `CandidatesSource`; ciclo
  de vida (`start`/`destroy`), dictado, aceptación de candidato, invalidación.
- `termux/CommandRepository.java` — lee `assets/commands.txt` y
  `Android/data/com.termuxkeyboard/files/commands.txt`; persiste el uso.
- `termux/TermuxDetector.java` — detecta `com.termux` / `com.termux.*`.
- `termux/VoiceDictation.java` — `SpeechRecognizer` on-device/offline, preview
  parcial, fallback si `stopListening()` no entrega resultado final.
- `termux/RequestMicPermissionActivity.java` — actividad translúcida para
  `RECORD_AUDIO`.
- `suggestions/CandidatesSource.java` — interfaz común (`count`, `get`,
  `emoji`, `is_dictation`).
- `suggestions/Suggestions.java` — implementa `CandidatesSource`; el callback
  pasa a `set_candidates(CandidatesSource)`.
- `suggestions/CandidatesView.java` — acepta `CandidatesSource`; modo dictado
  (preview a ancho completo) y `refresh_config(config, dictionary_ui)`.
- `KeyEventHandler.java` — hooks en `send_text`, `send_keyevent`,
  `replace_surrounding_text`; `replace_text(...)` público; espacio sin
  autocorrección en terminal.
- `Keyboard2.java` — host de `TerminalMode`, `TerminalHost`, evento `DICTATE`,
  candidatos y símbolos stateful desde el terminal.
- `KeyValue.java` / `ExtraKeysPreference.java` / `bottom_row.xml` — tecla
  `dictate` (swipe desde Enter) y extra key.
- `Config.java` — `terminal_mode_enabled`, `dictation_terminal_punctuation`,
  `dictation_language`.
- `AndroidManifest.xml` — `RECORD_AUDIO`, actividad de permiso y `queries` de
  `RecognitionService`.
- `res/xml/settings.xml`, `res/values/strings.xml`, `res/values-es/strings.xml`
  — categoría *Terminal (Termux)* y textos (en/es).
- `assets/commands.txt` — ~200 comandos con descripción.
- `build.gradle.kts` / `settings.gradle.kts` — `applicationId`, versión
  `0.1.0-termux`, `ndkVersion 27.2.12479018`, nombre de proyecto.
- `.github/workflows/make-apk.yml` — JDK 21, `setup-android` con SDK 36,
  build-tools 36 y NDK 27.2; se dispara también en la rama `termux`.
- `README.md`, `PLAN.md`, `docs/TERMUX-KEYBOARD.md` actualizados.

## Validación local (sin construir el APK)

- Las 62 fuentes Java de `srcs/juloo.keyboard2` y `vendor/cdict/java` compilan
  con `javac` contra `android-36/android.jar`, el `R.jar` generado y los AAR de
  AndroidX: **0 errores**.
- La suite JUnit completa (upstream + termux) pasa: **47 tests OK**.
- Los recursos XML de debug se procesaron correctamente con `aapt2` (el build
  local llegó hasta `compileDebugJavaWithJavac` antes de detenerse).
- La compilación del APK y el build nativo (NDK) quedan para CI.

## Comandos útiles

Tests de lógica pura:

```bash
cd /root/TermuxKeyboard
javac -d /tmp/tk \
  srcs/juloo.keyboard2/termux/{CommandLine,Command,SpokenPunctuation}.java \
  test/juloo.keyboard2/termux/*.java \
  -cp /usr/share/java/junit4.jar
java -cp /tmp/tk:/usr/share/java/junit4.jar:/usr/share/java/hamcrest-core.jar \
  org.junit.runner.JUnitCore \
  juloo.keyboard2.termux.CommandLineTest \
  juloo.keyboard2.termux.CommandTest \
  juloo.keyboard2.termux.SpokenPunctuationTest
```

**La compilación del APK se hace en GitHub Actions**, no en local: este entorno
es un Android aarch64 limitado y las build-tools oficiales son binarios x86_64.
El workflow `.github/workflows/make-apk.yml` usa un runner x86_64 con JDK 21,
SDK 36 y NDK 27.2, ejecuta `gradle test`, `gradle assembleDebug` y publica el
APK como artefacto. Los tests de lógica pura de arriba sí se ejecutan en local.

## Pendiente para la siguiente herramienta

- **Compilar el APK en GitHub Actions** (push de la rama `termux` o
  `workflow_dispatch`) y corregir los errores que reporte el CI.
- **Probar en dispositivo con Termux real**: aceptación de candidatos, Delete,
  flechas, Ctrl+letra, Tab, pegado y dictado.
- Verificar que **Ctrl+letra/atajos no modelados invalidan** el buffer (hoy se
  contempla en `TerminalMode.on_key_event`, pero UK envía letras por
  `commitText`; confirmar en dispositivo).
- Ajustar `assets/commands.txt` con uso real.
- Editor de comandos de usuario en ajustes (hoy: fichero externo).
- Evaluar Whisper opcional como motor descargable (no en el APK base).
- Icono/README propios y capturas.
- Hacer commit del trabajo (rama `termux`, todo está sin commitear).

## Riesgos

- **Desincronización del buffer** si el shell modifica la línea sin avisar (Tab,
  historial, Ctrl+R). Mitigación: invalidar hasta el siguiente Enter.
- **Reconocedor sin modelo offline**: `EXTRA_PREFER_OFFLINE` no obliga; puede
  usar red según el dispositivo.
- **GPL-3.0**: el fork debe seguir siendo GPL y publicar fuentes.
