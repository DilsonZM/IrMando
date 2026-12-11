# DIL Remote IR

Aplicación Android nativa para controlar el **Soundstream VR-651B** (radio de
automóvil) mediante el emisor infrarrojo del teléfono. La pantalla táctil del
radio está averiada, así que la app implementa **todas** las funciones
accesibles por IR.

- **Paquete:** `com.dilson.remoteir`
- **Plataforma:** Android nativo, Kotlin + Jetpack Compose + Material 3
- **Arquitectura:** MVVM con StateFlow, Room y DataStore
- **Offline:** 100 %. Sin telemetría, sin cuentas, sin publicidad
- **Idioma:** español (interfaz y documentación)

---

## 1. Estado del proyecto

| Área | Estado |
|---|---|
| Motor infrarrojo NEC / RAW | ✅ Funcional, verificado en hardware |
| Mando principal rediseñado | ✅ Completo |
| Editor visual de botones | ✅ Completo |
| Editor de código IR (NEC ↔ RAW) | ✅ Completo |
| Laboratorio IR con lotes de 10 | ✅ Completo |
| Notificación con controles multimedia | ✅ Verificada en pantalla |
| Catálogo Material Symbols offline | ✅ 4304 iconos |
| Importación / exportación IR Blaster | ✅ Completo |
| 120 Hz + monitor de rendimiento | ✅ Funcional |
| Room + migración de diseño | ✅ Sin pérdida de datos |
| Pruebas | 47 unitarias + 6 instrumentadas |

---

## 2. Requisitos del entorno

| Componente | Versión usada |
|---|---|
| JDK | 17 (Temurin `~/.jdks/jdk-17.0.21+9`) |
| Gradle | 8.9 (wrapper incluido) |
| AGP | 8.7.3 |
| Kotlin | 2.0.21 |
| Compose BOM | 2024.12.01 |
| KSP | 2.0.21-1.0.28 |
| Room | 2.6.1 |
| AndroidX Media | 1.7.0 |
| SDK | compileSdk/targetSdk 35, minSdk 26 |

> **No uses JDK 21+**: AGP 8.7 exige JDK 17.

`local.properties`:

```properties
sdk.dir=/home/USUARIO/Android/Sdk
```

---

## 3. Compilación y despliegue

```bash
export JAVA_HOME=$HOME/.jdks/jdk-17.0.21+9

./gradlew assembleDebug               # APK de desarrollo
./gradlew assembleRelease             # APK optimizado con R8 (2,1 MB)
./gradlew testDebugUnitTest           # 47 pruebas unitarias
./gradlew connectedDebugAndroidTest   # 6 pruebas instrumentadas
```

### Scripts de Fedora (`scripts/`)

| Script | Función |
|---|---|
| `connect.sh` | Emparejar/conectar ADB inalámbrico |
| `build.sh` | Compilar APK debug |
| `install.sh` | Instalar conservando datos (`install -r`) |
| `run.sh` | Abrir la app |
| `logcat.sh` | Logcat filtrado |
| `screenshot.sh` | Captura de pantalla |
| `deploy.sh` | Compilar + instalar + abrir |
| `test_gestures.sh` | Batería de 7 pruebas de gestos en el teléfono |
| `measure_frames.py` | Medición de fotogramas con `gfxinfo framestats` |

Los scripts detectan el serial correcto aunque ADB muestre entradas mDNS
duplicadas del mismo teléfono.

### Conexión inalámbrica

```bash
./scripts/connect.sh                     # ver dispositivos
./scripts/connect.sh IP:PUERTO           # conectar
./scripts/connect.sh --pair IP:PUERTO CODIGO
```

Si el teléfono responde `unauthorized`, hay que aceptar el diálogo
**«¿Permitir depuración USB?»** en la pantalla y marcar «Permitir siempre».

---

## 4. Pantalla principal

Diseñada como un **mando físico virtual**, no como una matriz de botones. Cada
control tiene una forma acorde a su función:

| Zona | Controles |
|---|---|
| Fila 1 | Encendido (círculo rojo) · Fuente (rectángulo redondeado) · Silencio (círculo) |
| Fila 2 | Home · Lista · Atrás (círculos pequeños) |
| Centro | Cruceta circular segmentada + OK turquesa |
| Izquierda | Balancín vertical de volumen (VOL + / VOL −) |
| Derecha | Balancín vertical de pista (PISTA + / PISTA −) |
| Multimedia | Aleatorio · Retroceso · Play/Pausa (destacado) · Avance · Repetir · Stop |
| Teclado | 1-9, BAND, 0, EQ en teclas circulares |

El lienzo usa coordenadas **fraccionarias (0..1)** respecto al tamaño
disponible, así el diseño se conserva en cualquier resolución u orientación.

`DefaultRemoteFactory.CANVAS_ASPECT = 0.54` define la relación ancho/alto y
garantiza que un botón circular tenga lados iguales en píxeles.

---

## 5. Gestión de gestos (crítico)

El problema original: los botones transmitían en `ACTION_DOWN` y consumían el
evento, así que cualquier scroll disparaba infrarrojos.

Contrato actual de `IrButton`:

| Gesto | Resultado |
|---|---|
| Tocar y soltar | **1 comando**, al soltar |
| Deslizar (supera `touchSlop`) | **0 comandos** |
| Cruzar varios botones deslizando | **0 comandos** |
| Cancelar el gesto | **0 comandos** |
| Mantener pulsado (volumen/pista) | Repetición tras 350 ms |
| Mantener pulsado (otros) | Menú contextual tras 600 ms |
| Modo edición | **0 comandos** (input deshabilitado) |

Implementación:

- El botón **no consume el DOWN**, para que el contenedor pueda hacer scroll.
- Seguimiento manual del puntero con `awaitPointerEvent()`.
- Si `distance > viewConfiguration.touchSlop` → cancela sin consumir.
- Si otro componente consumió el evento (pager/scroll) → cancela.
- Hundimiento visual retrasado 70 ms: en un scroll el botón nunca se hunde.
- `inputEnabled` separa «visible» de «reacciona al tacto» para el editor.

Verificado con 6 pruebas instrumentadas de Compose (`performTouchInput`) y con
`scripts/test_gestures.sh` (70 deslizamientos → 0 transmisiones).

---

## 6. Motor infrarrojo

### Arquitectura

```
core/ir/
├── IrSignal.kt              Señal sellada: Nec | Raw
├── NecCode.kt               Parseo, complemento, decimal, hexadecimal
├── NecEncoder.kt            Tiempos NEC nominales
├── RawEncoder.kt            RAW ↔ microsegundos, decodificación NEC
├── IrTransmitter.kt         Interfaz + AndroidIrTransmitter
├── IrTransmissionManager.kt Mutex, repetición, feedback
└── IrTxRecorder.kt          Registro verificable (solo debug)
```

### Tiempos NEC

| Elemento | Microsegundos |
|---|---|
| Cabecera | 9000 / 4500 |
| Bit 0 | 560 / 560 |
| Bit 1 | 560 / 1690 |
| Cierre | 560 |
| Repetición | 9000 / 2250 |

### Garantías

- `ConsumerIrManager.transmit()` **siempre** fuera del hilo principal.
- `Mutex` serializa las transmisiones: nunca dos simultáneas.
- La repetición se cancela al soltar, pasar a segundo plano o entrar al editor.
- Los patrones NEC se calculan al vuelo (no hace falta caché: 67 enteros).
- La frecuencia de repetición (110 ms) es independiente de los 120 Hz de UI.

### Orden de bits

Las capturas del export de IR Blaster decodifican en **MSB-first**
(`8e3da57f` → `807FE817`). Ese es el orden por defecto del perfil, porque es el
que ya funciona en el radio del propietario.

### Confirmación física

`ConsumerIrManager` aceptar una transmisión **no confirma** que el equipo
reaccionó. La app distingue:

- «Transmisión aceptada» → respuesta del teléfono.
- «Confirmado» → el propietario vio la reacción en el radio.

---

## 7. Editor visual

### Acceso

Lápiz (✏️) del encabezado. El control mantiene su apariencia real; no se
convierte en una matriz de cuadros.

### Interacción

| Acción | Resultado |
|---|---|
| Un toque en un botón | Selecciona **y abre** sus propiedades |
| Arrastrar el botón | Lo mueve (coordenadas relativas) |
| Arrastrar una esquina | Redimensiona desde ese vértice |
| Deslizar horizontal | Cambia de página |
| Tocar zona libre | Deselecciona |
| Flechas ← → | Navegación explícita entre páginas |

### Rendimiento del arrastre

El gesto se resuelve en la **fase de capa** con `graphicsLayer`
(`translationX/Y`, `scaleX/Y`). No hay recomposición ni medida por fotograma:
solo se persiste en Room al terminar (`onDragEnd`).

### Funciones

- Crear botón (barra superior **+ Botón**), abre su editor directamente.
- Duplicar, eliminar, bloquear, ocultar.
- Capas: traer al frente / enviar al fondo.
- Alinear (6 modos) y distribuir horizontalmente.
- Deshacer / rehacer (40 pasos).
- Páginas: crear, renombrar, duplicar, reordenar, eliminar.
- Restaurar diseño por defecto.
- Salir avisa si hay cambios sin guardar.

### Panel de propiedades

Una sola vista desplazable, sin pestañas internas:

1. **Vista previa** en vivo del botón.
2. **Texto en el botón** — lo que se dibuja.
3. **Descripción de la función** — **no se dibuja**; identifica el botón al
   exportar y lo enlaza con la notificación.
4. Icono, colores (fondo/icono/texto/borde), forma, tamaño.
5. **Código infrarrojo** (ver sección 8).
6. **Opciones avanzadas** desplegables: rotación, opacidad, borde, radio,
   tamaños, contenido, repetición, vibración, oculto, bloqueado,
   estado de verificación, orden de bits, **acción en la notificación**.

---

## 8. Editor de código infrarrojo

### Selector visible

```
┌─────────────────┬────────────────────────┐
│  NEC (32 bits)  │  RAW (microsegundos)   │
└─────────────────┴────────────────────────┘
```

### Formatos aceptados

| Entrada | Interpretación |
|---|---|
| `807F12ED` | Trama NEC completa |
| `0x807F12ED` | Igual, con prefijo |
| `80 7F 12 ED` | Igual, con espacios |
| `12` | Byte de comando; se completa con la cabecera `807F` |
| `2155811565` | Decimal sin signo de 32 bits |
| `8892 4446 572 1638 …` | Captura RAW (≥ 8 valores en µs) |

La detección RAW exige ≥ 8 valores y que ≥ 90 % estén entre 50 y 20000 µs, así
que `80 7F 12 ED` nunca se confunde con RAW.

### Conversión en ambos sentidos

**NEC → RAW**: usa el codificador real, no una aproximación. La señal generada
es idéntica a la que se transmite en NEC.

```
807F28D7  →  9000 4500 560 1690 560 560 … (67 valores)
```

**RAW → NEC**: `decodeNecMsbFirst` y `decodeNecLsbFirst` recuperan la trama si
la captura corresponde a NEC de 32 bits. La app informa qué orden usó.

Verificado con 5 pruebas de ida y vuelta: `807F12ED`, `807FD02F`, `807F52AD`…
se recuperan idénticos.

### Acciones

Copiar · Pegar · **Probar señal** · Convertir NEC → RAW · Interpretar RAW → NEC

> «Probar señal» es la **única** transmisión permitida desde el editor.

---

## 9. Laboratorio IR

Pantalla independiente para descubrir funciones desconocidas sin recompilar.

### Prueba individual

- Selector de protocolo, frecuencia, cabecera, byte de comando.
- Trama hexadecimal, complemento calculado, decimal.
- Patrón RAW generado (67 valores).
- Botón TRANSMITIR y navegación anterior/siguiente.
- Cuadrícula de los 256 bytes con estados por color:
  - Verde: confirmado · Rojo: descartado · Amarillo: pendiente
  - Gris: sin probar · Azul: seleccionado
- Filtros: todos, sin probar, confirmados, descartados, pendientes, pares, impares.
- Contextos: General, USB, Bluetooth, Radio, DVD, Home, Configuración, Archivos.
- Bytes descartados históricos precargados: `62 72 C2 D2 F2 32 38 30 90 B0`.

### Prueba por lotes (10 de 10)

La app envía **10 comandos consecutivos** (uno cada 700 ms) y permite marcar
cuál funcionó:

1. Ajusta el lote con **◀ Lote anterior** / **Lote siguiente ▶**
   (muestra el rango actual, p. ej. `00 – 09`).
2. **PROBAR 10 COMANDOS** — se ve el progreso «Enviando 3/10…» y el byte activo
   se resalta en la cuadrícula.
3. Toca el byte que hizo efecto → escribe el nombre de la función →
   **Guardar como confirmado**.
   - El byte elegido se guarda como `CONFIRMED` con su nombre.
   - Los otros 9 se guardan como `DISCARDED` con la nota «Lote XX–YY».
4. Si ninguno funcionó: **Ninguno funcionó (descartar los 10)**.

> El lote no puede confirmar por sí solo que el radio obedeció: solo el
> propietario lo ve. Por eso la app pregunta cuál pitó en lugar de asumirlo.

### Diálogo de resultado

Reemplazado por una **hoja inferior desplazable**. El `AlertDialog` anterior
tenía dos filas de botones que se cortaban en pantallas de 1116 px y dejaban
«Cancelar» y «Añadir al control» tapados.

Ahora:

- Contenido desplazable (nombre + notas, máximo 380 dp).
- Acciones en dos filas + botón Cancelar de ancho completo.
- `imePadding()` para que el teclado no tape los campos.

---

## 10. Notificación de control

Al abrir la app aparece una notificación persistente con tres acciones:

```
┌────────────────────────────────────────┐
│ Soundstream VR-651B                    │
│ Controles del mando por infrarrojos    │
│      ⏮        ▶        ⏭               │
└────────────────────────────────────────┘
```

### Cómo se enlaza cada botón

1. Editor → toca el botón que quieras usar (p. ej. Play/Pausa).
2. **Opciones avanzadas** → **Acción en la notificación**.
3. Elige `Play / Pausa`, `Pista anterior` o `Pista siguiente`.
4. Guardar.

La notificación busca en el perfil activo la primera celda con ese rol y envía
su comando. Si no hay ninguno asignado, la acción no hace nada.

### Detalles técnicos

- `MediaNotificationService` (foreground service, tipo `mediaPlayback`).
- Canal `remote_controls_v2` con `IMPORTANCE_DEFAULT`: el canal anterior usaba
  `IMPORTANCE_LOW` y este ROM (RedMagic/Nubia) lo archivaba en «Administrar», de
  modo que los controles no se veían. La importancia de un canal no se puede
  cambiar tras crearlo, por eso se crea uno nuevo y se borra el antiguo.
- `MediaSessionCompat` + `MediaStyle` con 3 acciones en vista compacta.
- `startForegroundService` al abrir, retirada al desactivar el ajuste.
- Permiso `POST_NOTIFICATIONS` solicitado una vez en Android 13+.
- Ajuste en **Ajustes → Notificación de control**.

### Descripción de función

El campo **Descripción de la función** del editor no se dibuja en el mando:
sirve para saber qué es cada botón. Al exportar se guarda en el campo `image`
del formato IR Blaster (si cabe en 48 caracteres y no parece un icono), y al
reimportar se restaura en `functionName`.

---

## 11. Catálogo de iconos

- **Material Symbols completo, offline**: 4304 nombres, 4004 codepoints únicos.
- Fuente variable subseteada a `res/font/material_symbols.ttf` (764 KB).
- Índice en `assets/icons/material_symbols_codepoints.txt`.
- Licencia Apache 2.0 en `assets/licenses/MaterialSymbols-LICENSE.txt`.
- Búsqueda con alias en español (`volumen` → `volume`, `atrás` → `arrow_back`,
  `encendido` → `power`…).
- Selector con categorías, favoritos y recientes.
- `SymbolIcon` con fallback: si el icono no existe, dibuja la inicial del texto.

---

## 12. Selector de color

- Cuadrado saturación/brillo, barra de tono, transparencia.
- Entrada hexadecimal (`#RRGGBB`, `#AARRGGBB`, 3 dígitos).
- Paletas predefinidas.
- Vista previa en tiempo real.
- Aplicable a fondo, icono, texto y borde de cualquier botón.

---

## 13. Persistencia

### Room

```
profiles ──┬── pages ── elements (styleJson + cellsJson)
ir_test_results (por perfil, byte y contexto)
custom_icons
macros
```

- Guardado **transaccional**: perfil + páginas + elementos en una sola operación.
- UUID estables.
- `fallbackToDestructiveMigrationOnDowngrade()` como red de seguridad.

### DataStore

Tema, háptica, cuadrícula, pantalla encendida, pantalla completa, perfil activo,
última página, colores, iconos favoritos/recientes, **modo de frecuencia**,
**monitor de rendimiento**, **notificación multimedia** y **versión de diseño**.

### Migración de diseño

`DesignMigration` aplica el rediseño **una sola vez** y conserva lo importante:

1. Parte del diseño nuevo.
2. Reinyecta los códigos y estados de verificación del perfil anterior,
   emparejando por rol + etiqueta, `sourceId` o etiqueta.
3. **No** rescata componentes compuestos (cruceta, teclado, balancines) para
   evitar duplicados.
4. Rescata solo botones sueltos que el usuario añadió y que no existen ya en el
   diseño nuevo.
5. Nunca cambia el identificador del perfil.

---

## 14. Importación y exportación

### Formatos

1. **IR Blaster** (`irblaster.share`, versión 1).
2. **Nativo** (`dil.remoteir.backup`): conserva posiciones, estilos, páginas,
   iconos, estados de verificación y descripciones.

### Campos IR Blaster soportados

`schema`, `version`, `kind`, `remotes`, `buttons`, `id`, `code`, `rawData`,
`frequency`, `protocol`, `protocolParams`, `necBitOrder`, `image`, `isImage`,
`iconCodePoint`, `iconFontFamily`, `iconFontPackage`, `iconColor`,
`buttonColor`.

### Reglas de importación

- Prioridad: `protocolParams.hex` → `code` decimal → `rawData`.
- Si hay código **y** RAW, se conserva la captura y el hex calculado queda como
  alternativa.
- `image` se interpreta como descripción de función si no parece un icono.
- Vista previa antes de importar; nunca sobrescribe controles existentes.

### SAF

`ActivityResultContracts.OpenDocument` para importar y `CreateDocument` para
exportar (`contentResolver.openOutputStream(uri, "wt")`).

---

## 15. Fluidez y rendimiento

### Frecuencia de actualización

- `preferredRefreshRate` + `preferredDisplayModeId` (misma resolución nativa).
- `View.setRequestedFrameRate` en API 35+.
- Ajustes: Automático · 60 Hz · 90 Hz · 120 Hz · Máxima.
- Solo se muestran las frecuencias que el panel reporta.
- Redisposición correcta al volver a primer plano.

### Monitor de rendimiento

`FrameStatsMonitor` con `FrameMetrics`:

- Hz de pantalla, FPS, P50/P95/P99, jank %, fotogramas totales.
- Se actualiza como máximo 2 veces por segundo.
- Desactivado por defecto; sin pulsos cuando la interfaz está quieta.

### Optimizaciones aplicadas

| Cambio | Motivo |
|---|---|
| Sin `BoxWithConstraints` por botón | Era un SubcomposeLayout por botón (25+ por página) |
| Sin `shadow()` por botón | Un nodo de render por botón |
| Delegado en `graphicsLayer` | Arrastre sin recomposición |
| `drawWithCache` en cuadrícula y cruceta | Trazados calculados una vez |
| Feedback aislado en su composable | Una pulsación no recompone el lienzo |
| `beyondViewportPageCount = 1` | Precompone la página vecina |
| R8 en release | 11,9 MB → 2,1 MB |

### Mediciones reales (NX769J, Android 16)

Carga: 8 flings entre página 1 y 2, `dumpsys gfxinfo framestats`.

| Métrica | Antes (debug) | Después (R8 release) |
|---|---|---|
| Frecuencia activa | 120 Hz | 120 Hz |
| P50 | 25,62 ms | **7,95 ms** |
| P95 | 95,62 ms | **23,61 ms** |
| P99 | 185,09 ms | **24,69 ms** |
| Jank (gfxinfo) | 55,53 % | **2,67 %** |

**Limitación honesta:** `gfxinfo framestats` solo expone datos en este
dispositivo con builds release `profileable`; en debug las cifras son peores por
la instrumentación de Compose. No se alcanza 8,33 ms en todos los fotogramas:
componer una página completa de 25+ botones durante un cambio de página sigue
costando más que el presupuesto a 120 Hz.

---

## 16. Estructura del código

```
app/src/main/java/com/dilson/remoteir/
├── MainActivity.kt                  Activity única, refresco y notificación
├── RemoteIrApplication.kt           Contenedor de dependencias + seeding + migración
├── core/
│   ├── display/                     Frecuencia de refresco y monitor de frames
│   ├── ir/                          Motor infrarrojo
│   └── notification/                Servicio de notificación multimedia
├── data/
│   ├── database/                    Room
│   ├── dao/                         Consultas
│   ├── entities/                    Tablas
│   ├── preferences/                 DataStore
│   ├── repository/                  Perfiles y resultados
│   └── serialization/               JSON nativo + IR Blaster
├── domain/model/                    Perfiles, elementos, celdas, estilos,
│                                    comandos, migración de diseño
└── ui/
    ├── components/                  IrButton, Haptics, formas, HUD
    ├── editor/                      Editor visual, propiedades, código IR, colores
    ├── icons/                       Catálogo Material Symbols
    ├── laboratory/                  Laboratorio IR
    ├── remote/                      Pantalla principal y componentes
    ├── settings/                    Ajustes
    ├── theme/                       Paleta y tipografía
    ├── transfer/                    Importar / exportar
    ├── AppViewModel.kt
    └── DilApp.kt                    Navegación
```

---

## 17. Perfil Soundstream VR-651B

### Códigos confirmados por el propietario

| Función | Código |
|---|---|
| Volumen + | `807F12ED` |
| Fuente / Mode | `807F10EF` |
| Silencio | `807FD02F` |
| Bajo / Brillo | `807F0AF5` |
| Loudness | `807F7A85` |
| Scan / AMS | `807FE817` |
| Play / Pausa | `807F52AD` |
| Aleatorio | `807FE21D` |
| Repetir A-B | `807FC03F` |
| 0 | `807FA25D` |
| 1 | `807F18E7` |
| 2 | `807F22DD` |
| 3 | `807FF00F` |
| 4 | `807F8A75` |
| 5 | `807F50AF` |
| 6 | `807F7887` |
| 7 | `807F708F` |
| 8 | `807FCA35` |
| 9 | `807F58A7` |

### Discrepancias conservadas

| Función | Export IR Blaster | Documento | Estado |
|---|---|---|---|
| Encendido | `807F28D7` | `807F807F` | Pendiente, ambas guardadas |
| Pista anterior | `807F48B7` | — | Pendiente |
| Pista siguiente | `807FB847` | — | Pendiente |

Los códigos decimales del export **no coinciden** con los hexadecimales del
documento (p. ej. Vol+ decimal `2155815645` = `807F22DD`), por eso se conservan
las alternativas y se marcan como pendientes hasta confirmación física.

### Capturas RAW originales

| ID | Decodifica como (MSB-first) | Función |
|---|---|---|
| `8e3da57f` | `807FE817` | Scan / AMS |
| `1c3bfa4c` | `807FD827` | Desconocida |
| `72eaf65f` | `807FE21D` | Aleatorio |

Se conservan como RAW porque son señales reales del mando original. En el
editor se puede ver su hex equivalente y convertirlas con «Interpretar RAW → NEC».

### Páginas del perfil

1. **Principal** — el mando rediseñado.
2. **Funciones** — 24 funciones secundarias en rejilla.
3. **Capturas RAW** — las 3 capturas originales.

---

## 18. Pruebas

### Unitarias (47)

| Archivo | Cubre |
|---|---|
| `NecCodeTest` | Complemento, cabecera, decimal, parseo de 6 formatos |
| `NecEncoderTest` | 67 valores, tiempos, MSB/LSB, repetición |
| `RawEncoderTest` | Parseo, decodificación, validación |
| `IrTransmissionManagerTest` | 1 envío, repetición, soltar, fallos, serialización |
| `NecRawConversionTest` | Ida y vuelta NEC ↔ RAW |
| `CodePasteDetectionTest` | Detección de RAW pegado, normalización |
| `IrBlasterImportTest` | Importación de los JSON reales, exportación |

### Instrumentadas (6)

`GestureInstrumentedTest` con `performTouchInput` y transmisor falso:

| Prueba | Esperado | Resultado |
|---|---|---|
| Toque simple | 1 transmisión | ✅ |
| Deslizar sobre el botón | 0 | ✅ |
| Deslizar sobre 10 botones | 0 | ✅ |
| Mantener pulsado | ≥ 3 (repetición) | ✅ |
| Soltar tras mantener | 0 adicionales | ✅ |
| Cancelar gesto | 0 | ✅ |
| Modo edición | 0 | ✅ |

```bash
# Ejecutar directamente en un serial (evita el fallo por entradas ADB duplicadas)
adb -s SERIAL shell am instrument -w \
  -e class com.dilson.remoteir.GestureInstrumentedTest \
  com.dilson.remoteir.test/androidx.test.runner.AndroidJUnitRunner
```

### En dispositivo

`scripts/test_gestures.sh` verifica 7 escenarios con el registro
`files/tx_log.txt` (leído con `run-as`, porque este ROM tiene `logd`
deshabilitado y `logcat` no devuelve nada).

---

## 19. Permisos

| Permiso | Uso |
|---|---|
| `TRANSMIT_IR` | Emisor infrarrojo |
| `VIBRATE` | Respuesta háptica |
| `POST_NOTIFICATIONS` | Notificación de control (Android 13+) |
| `FOREGROUND_SERVICE` | Servicio de notificación |
| `FOREGROUND_SERVICE_MEDIA_PLAYBACK` | Tipo del servicio |

No se usan permisos de red: la app funciona completamente offline.

---

## 20. Limitaciones conocidas

1. **Confirmación física**: el software nunca puede saber si el radio obedeció.
   Solo el propietario valida, y así se refleja en los estados.
2. **Funciones sin código**: Atrás, Izquierda, Derecha, Enter, Band, EQ,
   llamadas, Bluetooth aparecen con indicador ámbar y sin código inventado; se
   descubren desde el Laboratorio.
3. **Jank a 120 Hz**: componer una página completa durante un cambio de página
   excede los 8,33 ms. Medido 2,67 % de jank en release.
4. **RAW sin función conocida**: `1c3bfa4c` (`807FD827`) sigue sin identificarse.
5. **Macros e iconos personalizados**: los modelos y tablas existen (tablas
   `macros`, `custom_icons`), pero aún no tienen interfaz.

---

## 21. Licencias

El catálogo Material Symbols se empaqueta localmente bajo Apache 2.0:
`app/src/main/assets/licenses/MaterialSymbols-LICENSE.txt`.

El código de la aplicación es de uso privado del propietario.
