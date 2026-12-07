# Termux Keyboard

Fork de [Unexpected Keyboard](https://github.com/Julow/Unexpected-Keyboard)
(GPL-3.0) orientado a **Termux**: añade autocompletado de comandos y dictado por
voz en proceso, sin forkear `termux-app` ni cambiar la firma de Termux.

> Estado: MVP implementado, pendiente de compilar en CI y probar en un
> dispositivo real con Termux.

## Qué añade

- **Barra de comandos** sobre el teclado cuando el editor es Termux
  (`com.termux` / `com.termux.*`).
- **Buffer local de la línea**: Termux borra su `Editable` tras cada
  `commitText`, así que el teclado reconstruye la línea que está escribiendo.
- **Detección de posición de comando**: solo sugiere en el primer token de la
  línea o tras `|`, `&&`, `;`, `sudo`, `env`, `xargs`, etc. Nunca en rutas,
  flags ni argumentos.
- **Sugerencias por prefijo** ordenadas por uso, y **fuzzy solo si hay un único
  candidato a distancia 1**.
- **Aceptar con un toque**: reemplaza el token y añade un espacio.
- **Dictado en proceso** con `SpeechRecognizer`:
  - reconocedor on-device en Android 12+ si existe;
  - `EXTRA_PREFER_OFFLINE` en el resto;
  - resultados parciales en vivo en la barra;
  - permiso de micrófono gestionado por la app;
  - idioma configurable.
- **Puntuación hablada en Termux**: «ls guion la» → `ls -la`, «punto barra
  script punto sh» → `./script.sh`, «mayor que» → `>`, «tuberia» → `|`, etc.
- **Nunca autocorrige** el texto dictado, las rutas, los flags ni lo pegado.

## Ajustes nuevos

- *Terminal (Termux)* → **Sugerir comandos en Termux**.
- **Puntuación hablada en comandos**.
- **Idioma del dictado** (código BCP-47; vacío = idioma del sistema).

La tecla de micrófono está en el gesto hacia arriba de **Enter** y también se
puede añadir desde *Añadir teclas al teclado* como **Dictado por voz**.

## Lista de comandos

Se incluye `assets/commands.txt` (nombre + descripción). Para añadir comandos
sin recompilar:

```
Android/data/com.termuxkeyboard/files/commands.txt
```

con el mismo formato (`comando<TAB>descripción`). Los comandos aceptados suben
en el ranking.

## Limitaciones conocidas

- Solo se activa en Termux (paquete `com.termux`). Otras terminales se pueden
  añadir en `TermuxDetector`.
- El modelo de línea se invalida tras Tab, historial (↑/↓), Escape o atajos Ctrl
  no modelados; vuelve a estar disponible en la siguiente línea.
- La voz usa el motor del sistema. Sin modelo offline instalado, el sistema
  puede usar la red aunque se pida `EXTRA_PREFER_OFFLINE`.
- No lee el historial de shell: el sandbox de Android lo impide a un IME
  externo.

## Build

La compilación se hace en **GitHub Actions** (runner x86_64 con JDK 21, Android
SDK 36, NDK `27.2.12479018` y Python 3). El entorno de desarrollo local es un
Android aarch64 limitado y las build-tools oficiales son binarios x86_64, así
que no es fiable para compilar el APK.

```bash
# en el runner de CI
gradle test
gradle assembleDebug
```

El APK queda en `build/outputs/apk/debug/`. El workflow
(`.github/workflows/make-apk.yml`) instala SDK/NDK y publica el APK como
artefacto. En local solo se ejecutan los tests de lógica pura de abajo.

Tests de la lógica pura (sin Android):

```bash
javac -d /tmp/tk srcs/juloo.keyboard2/termux/{CommandLine,Command,SpokenPunctuation}.java test/juloo.keyboard2/termux/*.java -cp /usr/share/java/junit4.jar
java -cp /tmp/tk:/usr/share/java/junit4.jar:/usr/share/java/hamcrest-core.jar org.junit.runner.JUnitCore juloo.keyboard2.termux.CommandLineTest juloo.keyboard2.termux.CommandTest juloo.keyboard2.termux.SpokenPunctuationTest
```

## Licencia

GPL-3.0, igual que Unexpected Keyboard. Se conserva el `LICENSE` original y se
publican las fuentes de este fork. El resto de la documentación del upstream
sigue disponible en `doc/` y `README` original.

## Documentación del proyecto

- [`PLAN.md`](PLAN.md) — decisiones, arquitectura y estado.
- [`HANDOFF.md`](HANDOFF.md) — traspaso entre herramientas.
- [`docs/RECENT-PROPOSALS.md`](docs/RECENT-PROPOSALS.md) — issues/PRs revisados.
- [`docs/HEX-EVALUATION.md`](docs/HEX-EVALUATION.md) — por qué no se usó Hex.
