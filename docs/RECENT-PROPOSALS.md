# Propuestas y cambios recientes revisados (2026-12-07)

Revisión de issues/PRs recientes en los proyectos candidatos. El objetivo era ver
si alguien ya había propuesto el teclado de terminal con autocompletado, o si hay
infraestructura reciente que podamos reutilizar.

## 1. Hex (`anomalyco/hex`)

Lo relevante para terminal:

| Issue/PR | Estado | Qué aporta |
|---|---|---|
| [#2668](https://github.com/anomalyco/hex/issues/2668) | cerrado | Delete no funcionaba en Termux porque Hex no tenía modo de eventos de tecla para `TYPE_NULL`. |
| [#2670](https://github.com/anomalyco/hex/pull/2670) | **mergeado** | Añade `FieldTyping.keyEvents`: Delete/Enter como `KeyEvent`, cursor con flechas, sin sugerencias ni autocorrección en `TYPE_NULL`. Es la base que ya tenemos. |
| [#3436](https://github.com/anomalyco/hex/issues/3436) | abierto | Añadir nombres de apps al diccionario (`PackageManager.getInstalledApplications()`). Idea reutilizable para comandos dinámicos. |
| [#3420](https://github.com/anomalyco/hex/issues/3420) | abierto | Autocorrección bilingüe en Android. No es terminal, pero muestra cómo se combinan diccionarios. |
| [#3433](https://github.com/anomalyco/hex/issues/3433) | abierto | Packs de idiomas de terceros. Podría inspirar un formato `commands.hexpack`. |

**Conclusión:** no hay ninguna propuesta abierta de autocompletado de comandos
para terminal en Hex. Su motor de sugerencias sigue desactivado en `TYPE_NULL`.
Habría que añadir toda la capa de terminal (buffer, comandos, contexto).

## 2. Unexpected Keyboard (`Julow/Unexpected-Keyboard`) — el hallazgo interesante

Este teclado ya está diseñado para programadores/Termux y en las últimas semanas
está recibiendo justo la infraestructura de sugerencias que necesitamos:

| Issue/PR | Estado | Qué aporta |
|---|---|---|
| [#1313](https://github.com/Julow/Unexpected-Keyboard/issues/1313) | **abierto** | Propone sugerencias específicas por app: "**if i open termux - it suggests linux commands**". También comandos para Minecraft, prompts para ChatGPT, dominios en el navegador. |
| [#1294](https://github.com/Julow/Unexpected-Keyboard/issues/1294) | cerrado | "Dictionary for Terminal". El mantenedor responde que el teclado **no puede leer el texto de la terminal**; la única forma sería un cuadro de texto propio. Nuestro buffer local resuelve justo eso. |
| [#1524](https://github.com/Julow/Unexpected-Keyboard/pull/1524) | abierto (2026-12-05) | **Diccionario personal + autocorrección más inteligente + sugerencias paginadas**. Incluye botón "+" para añadir palabras y reemplazos (atajos). Es casi el `CommandRepository` que queremos. |
| [#1525](https://github.com/Julow/Unexpected-Keyboard/pull/1525) | abierto (2026-12-06) | Sugerencias desde varios diccionarios a la vez (multilingüe). |
| [#1504](https://github.com/Julow/Unexpected-Keyboard/pull/1504) | abierto | Ranking de sugerencias usando la palabra anterior (bigramas). |
| [#1526](https://github.com/Julow/Unexpected-Keyboard/pull/1526) | abierto (2026-12-06) | Predecir la siguiente palabra cuando no se está escribiendo ninguna. |
| [#1505](https://github.com/Julow/Unexpected-Keyboard/pull/1505) | abierto | Autocorregir al escribir puntuación, no solo con espacio. |
| [#1364](https://github.com/Julow/Unexpected-Keyboard/issues/1364) | abierto | Diccionario de usuario persistente. |
| [#1491](https://github.com/Julow/Unexpected-Keyboard/issues/1491) | abierto | Opción de conservar la palabra original con autocorrección activada. |

**Por qué importa:**

- Es un teclado **pensado para Termux/programadores**, con Ctrl/Alt/Esc/Tab y
  layouts de terminal.
- Es mucho más pequeño que Hex: ~11.5k líneas Java, `minSdk 21`, sin Whisper.
- Ya tiene barra de candidatos, autocorrección con espacio y varios PRs abiertos
  que añaden diccionario personal, bigramas y predicción.
- La issue #1313 pide exactamente "sugerencias de comandos Linux en Termux".
- El mantenedor cree que es imposible leer la terminal; nuestro **buffer local**
  evita esa limitación.
- La licencia es **GPL-3.0** (igual que el plan original para HeliBoard).

**Coste:** no trae dictado offline; habría que integrar `RecognizerIntent` /
`SpeechRecognizer` o un botón para cambiar a un IME de voz (ya tiene
`VoiceImeSwitcher`). El motor de diccionarios es nativo (`cdict`), así que hay
que integrar los comandos con cuidado.

## 3. Termux (`termux/termux-app`)

| Issue/PR | Estado | Qué aporta |
|---|---|---|
| [#1089](https://github.com/termux/termux-app/issues/1089) | abierto desde 2019 | Petición histórica de autocompletado de comandos en la barra del teclado. |
| [#4825](https://github.com/termux/termux-app/issues/4825) | cerrado | Autocorrección incorrecta de comandos al cambiar `TYPE_NULL` por `TYPE_CLASS_TEXT`. Confirma el problema. |
| [#5030](https://github.com/termux/termux-app/pull/5030) | **cerrado en 1 minuto** | PR que añadía una barra de sugerencias de comandos sobre el teclado, leyendo `~/.bash_history` y `~/.zsh_history`. Incluye `CommandHistoryManager`, UI y aceptación con Tab. |

**Lección importante de #5030:** un IME **separado** no puede leer
`~/.bash_history` de Termux por el sandbox de Android. Ese PR funcionaba dentro
de Termux, no como teclado externo. Para nuestro teclado hay tres vías:

1. Lista estática de comandos (`commands.txt`), como planea el MVP.
2. Un plugin/API opcional de Termux que exponga historial (sin forkear Termux).
3. Un fichero compartido que el usuario exporte desde Termux.

El PR #5030 sirve como referencia de UX (barra, prefijo, Tab para aceptar), no
como código reutilizable directamente.

## 4. Otros proyectos encontrados

| Proyecto | Licencia | Interés |
|---|---|---|
| [`amiitdev/TermuxKeyboard`](https://github.com/amiitdev/TermuxKeyboard) | **sin licencia** | IME Kotlin desde cero con voz que funciona en Termux, sugerencias y autocorrección, `minSdk 26`. Muy cercano al objetivo, pero **sin licencia no se puede reutilizar**; solo referencia. |
| [`piot5/keytab`](https://github.com/piot5/keytab) | MIT | Teclado/IDE pequeño con tecla Tab para autocompletado en Termux/SSH y snippets. Útil como referencia de integración. |
| [`matasarei/hcboard`](https://github.com/matasarei/hcboard) | Apache-2.0 | Teclado con Ctrl/Alt/Fn reales, macros y modo terminal. Útil para ergonomía, no para autocompletado. |

## 5. Conclusión y recomendación revisada

Hay dos caminos válidos, y la decisión depende de qué priorizamos:

### Opción A — Hex + capa de terminal (voz offline ya resuelta)

- **Ventajas:** Whisper offline, `TYPE_NULL` ya soportado, barra de sugerencias
  existente, app madura.
- **Desventajas:** build nativo pesado (NDK/CMake), APK ~70 MB, Android 12+,
  solo ARM64; hay que añadir toda la capa de comandos.
- **Licencia:** MIT.

### Opción B — Unexpected Keyboard + capa de terminal (más ligero y terminal-first)

- **Ventajas:** diseñado para Termux, Ctrl/Alt/Esc/Tab, `minSdk 21`, proyecto
  pequeño, sugerencias/autocorrección ya existentes y PRs recientes que añaden
  diccionario personal y bigramas; la issue #1313 pide justo lo nuestro.
- **Desventajas:** sin dictado offline; habría que integrar voz del sistema o
  cambiar a un IME de voz; motor de diccionario nativo.
- **Licencia:** GPL-3.0 (coherente con el plan original).

### Recomendación

Si el requisito **"dictado offline dentro del teclado"** es irrenunciable:
**Hex + capa de terminal**.

Si el requisito principal es **autocompletado/autocorrección de comandos y
ligereza**, y el dictado puede usar el motor del sistema:
**Unexpected Keyboard + capa de terminal**, aprovechando el impulso reciente de
sus PRs de sugerencias.

Mi recomendación práctica: **Unexpected Keyboard** para el MVP de comandos
(es el proyecto que ya está resolviendo sugerencias y está pensado para Termux),
y dejar Hex como opción si más adelante se quiere Whisper embebido. La voz del
sistema es suficiente para el MVP y evita el build nativo de 70 MB.

## 6. Enlaces

- Hex: https://github.com/anomalyco/hex
- Hex Android: https://github.com/anomalyco/hex/tree/dev/android
- Unexpected Keyboard: https://github.com/Julow/Unexpected-Keyboard
- UK #1313: https://github.com/Julow/Unexpected-Keyboard/issues/1313
- UK #1524: https://github.com/Julow/Unexpected-Keyboard/pull/1524
- Termux #5030: https://github.com/termux/termux-app/pull/5030
- Termux #1089: https://github.com/termux/termux-app/issues/1089
- amiitdev/TermuxKeyboard: https://github.com/amiitdev/TermuxKeyboard
- KeyTab: https://github.com/piot5/keytab
- hcboard: https://github.com/matasarei/hcboard
