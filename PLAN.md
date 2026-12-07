# Plan: Termux Keyboard

Teclado Android dedicado a Termux con autocompletado de comandos y dictado por
voz, construido como fork de **Unexpected Keyboard** sobre el **Termux oficial**
(sin forkear `termux-app`).

## 0. Objetivo

Termux declara el campo de texto como `InputType.TYPE_NULL` y vacía su
`Editable` después de cada `commitText()`. Como consecuencia, los teclados
generales desactivan sugerencias, autocorrección y parte del dictado, y además
no pueden leer la línea que se está escribiendo.

El teclado debe ofrecer:

1. Autocompletado de una **lista cerrada de comandos**.
2. Autocorrección limitada a esa lista, sin tocar rutas, flags, argumentos ni
   texto pegado.
3. Dictado por voz que inserte texto en Termux sin las limitaciones de
   `TYPE_NULL`.
4. Uso sobre el Termux oficial, conservando su firma y sus plugins.

## 1. Decisiones tomadas (2026-12-07)

| Tema | Decisión |
|---|---|
| Base | **Unexpected Keyboard** (`Julow/Unexpected-Keyboard`), rama `termux`. |
| Licencia | **GPL-3.0** (heredada de UK; se conserva `LICENSE` y se publican las fuentes). |
| Nombre / ID | **Termux Keyboard** / `com.termuxkeyboard` (debug: `.debug`). |
| Paquete Java | Se conserva `juloo.keyboard2` para facilitar merges con upstream. |
| Voz | `SpeechRecognizer` **en proceso**, con reconocedor on-device en Android 12+ y `EXTRA_PREFER_OFFLINE`. Sin Whisper embebido en el MVP. |
| Comandos | `assets/commands.txt` + fichero opcional del usuario + preferencia de usuario. |
| Inserción | `commitText()` y `deleteSurroundingText()` (Termux los soporta). |
| Texto dictado | Se inserta tal cual; nunca pasa por autocorrección. |

Se descartó Hex como base: resuelve voz offline y `TYPE_NULL`, pero exige
Android 12+, ARM64, build nativo NDK/CMake y un APK de ~70 MB, y no tiene capa
de comandos. Se conserva como referencia en
[`docs/HEX-EVALUATION.md`](docs/HEX-EVALUATION.md).

Hallazgos de issues/PRs recientes (incluida la issue #1313 de UK, que pide
sugerencias de comandos Linux en Termux):
[`docs/RECENT-PROPOSALS.md`](docs/RECENT-PROPOSALS.md).

## 2. Arquitectura implementada

```
TermuxKeyboard/
├── AndroidManifest.xml                  # RECORD_AUDIO, actividad de permiso, queries
├── assets/commands.txt                  # lista de comandos (nombre<TAB>descripción)
├── srcs/juloo.keyboard2/
│   ├── termux/
│   │   ├── CommandLine.java             # buffer local de la línea + contexto
│   │   ├── Command.java                 # prefijo + fuzzy único a distancia 1
│   │   ├── CommandRepository.java       # asset + fichero externo + uso
│   │   ├── TermuxDetector.java          # detección de com.termux*
│   │   ├── TerminalMode.java            # orquestador + CandidatesSource
│   │   ├── VoiceDictation.java          # SpeechRecognizer en proceso
│   │   └── RequestMicPermissionActivity.java
│   ├── suggestions/
│   │   ├── CandidatesSource.java        # interfaz común de candidatos
│   │   ├── Suggestions.java             # diccionario normal (sin cambios de fondo)
│   │   └── CandidatesView.java          # barra; soporta preview de dictado
│   ├── KeyEventHandler.java             # envía texto/teclas y avisa a TerminalMode
│   ├── Keyboard2.java                   # ciclo de vida, Receiver, TerminalHost
│   ├── KeyValue.java                    # evento/key «dictate»
│   └── Config.java                      # preferencias terminal_* y dictation_*
├── test/juloo.keyboard2/termux/         # 26 tests JUnit de la lógica pura
└── .github/workflows/make-apk.yml       # build CI + tests + APK debug
```

### 2.1 Buffer local (`CommandLine`)

Termux no devuelve texto con `getTextBeforeCursor()`, así que el teclado
mantiene su propia línea:

- Se actualiza con cada `commitText` (`typed`), backspace, Delete, flechas,
  Home/End, Ctrl+U/K/W/A/E y Enter (reinicia).
- Ante Tab, historial (flechas arriba/abajo), Escape o un Ctrl no modelado se
  marca como **no fiable** y no se sugieren comandos hasta el siguiente Enter.
- El pegado multilínea reinicia el buffer en la última línea.

### 2.2 Posición de comando

Un token es un comando si:

- Empieza la línea o un segmento tras `|`, `;`, `&`, `(`, `)`, `` ` ``, `{`, `}`.
- Lo que hay antes solo son wrappers (`sudo`, `env`, `nohup`, `xargs`, `time`,
  `command`, `exec`, `doas`, …), asignaciones `VAR=valor`, flags o números.
- No parece una ruta o flag (`/`, `./`, `~/`, `$...`, `-...`).

### 2.3 Sugerencias y aceptación

- Coincidencia por prefijo, ordenada por uso aceptado y luego por el orden del
  asset.
- Fuzzy **solo** si hay exactamente un comando a distancia 1.
- Al tocar una sugerencia se reemplaza el token completo con `deleteSurroundingText`
  + `commitText`, se añade un espacio y se registra el uso.
- Nunca se autocorrige al escribir espacio o Enter en modo terminal; la barra
  solo inserta cuando el usuario toca.

### 2.4 Dictado (`VoiceDictation`)

- `SpeechRecognizer.createOnDeviceSpeechRecognizer` en Android 12+ si está
  disponible; si no, `createSpeechRecognizer` con `EXTRA_PREFER_OFFLINE=true`.
- Resultados parciales en vivo en la barra; resultado final con `commitText`.
- Permiso `RECORD_AUDIO` solicitado por una actividad translúcida.
- Idioma configurable (`es-ES`, `en-US`, …); vacío = idioma del sistema.
- En Termux se aplica **puntuación hablada** opcional: «ls guion la» → `ls -la`,
  «punto barra script punto sh» → `./script.sh`, «mayor que» → `>`, etc.
- El texto dictado no se autocorrige ni se pasa por el diccionario.

## 3. Estado

### Hecho

- [x] Fork de UK creado en `/root/TermuxKeyboard`, rama `termux`.
- [x] Renombrado a Termux Keyboard / `com.termuxkeyboard`.
- [x] Buffer local, detección de contexto y matcher con tests (26 OK).
- [x] Barra de comandos integrada en `CandidatesView`.
- [x] Texto dictado con preview, permiso y puntuación hablada.
- [x] Ajustes: modo terminal, puntuación hablada, idioma del dictado.
- [x] Tecla `dictate` (swipe desde Enter) y disponible como extra key.
- [x] CI de GitHub Actions actualizado (JDK 21, SDK 36, NDK 27.2).
- [x] `RECORD_AUDIO`, actividad de permiso y `queries` de reconocimiento.
- [x] **CI verde**: tests, `assembleDebug` y APK publicado como artefacto
  (`Termux-Keyboard-debug.apk`, 3,3 MB).

### Pendiente

- [ ] Instalar el APK de CI y probarlo en un dispositivo con Termux real.
- [ ] Verificar en dispositivo: Delete, flechas, Ctrl, pegado y aceptación.
- [ ] Ajustar la lista de comandos según uso real.
- [ ] Editor de comandos de usuario en ajustes (hoy: fichero externo o preferencia).
- [ ] Evaluar Whisper opcional como motor descargable (no en el APK base).
- [ ] Icono/README propios y capturas.

## 4. Criterios de aceptación

| Entrada (Termux) | Acción | Resultado esperado |
|---|---|---|
| `gti` | tocar `git` | `git ` |
| `sudp` | tocar `sudo` | `sudo ` |
| `git stauts` | — | sin sugerencias (argumento) |
| `ls -la` | — | sin sugerencias (flag) |
| `./scirpt.sh` | — | sin sugerencias (ruta) |
| `echo hola \| gr` | tocar `grep` | `echo hola \| grep ` |
| texto pegado multilínea | — | sin cambios |
| dictado «ls guion la» | final | `ls -la` |

## 5. Build y tests

La compilación **se hace en GitHub Actions** (`.github/workflows/make-apk.yml`,
runner x86_64 con JDK 21, SDK 36 y NDK 27.2). El entorno de desarrollo local es
un Android aarch64 limitado y las build-tools oficiales son binarios x86_64, así
que no es un entorno fiable para compilar el APK; solo se usa para los tests de
la lógica pura. En local se pueden ejecutar sin Android:

```bash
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

En CI: `gradle test` y `gradle assembleDebug` con JDK 21, SDK 36 y NDK
`27.2.12479018`.

## 6. Riesgos

- **Desincronización del buffer** si el shell modifica la línea sin que lo
  sepamos (Tab, historial, Ctrl+R). Mitigación: invalidar y esperar a Enter.
- **Reconocedor sin modelo offline**: `EXTRA_PREFER_OFFLINE` no obliga; en
  dispositivos sin modelo puede usar red. Se documenta y se puede añadir un
  modo «solo offline» más adelante.
- **Licencia GPL-3.0**: el fork debe seguir siendo GPL y publicar fuentes.
- **Falsos positivos**: prefijo + fuzzy único; nunca se toca el texto solo.

## 7. Referencias

- Unexpected Keyboard: https://github.com/Julow/Unexpected-Keyboard
- Issue #1313 (comandos Linux en Termux): https://github.com/Julow/Unexpected-Keyboard/issues/1313
- Termux `InputConnection`: https://github.com/termux/termux-app/blob/master/terminal-view/src/main/java/com/termux/view/TerminalView.java
- Hex (referencia de voz/`TYPE_NULL`): https://github.com/anomalyco/hex
