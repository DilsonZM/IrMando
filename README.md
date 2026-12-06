# DIL Remote IR

Aplicación Android nativa (Kotlin + Jetpack Compose + Material 3) para controlar
el **Soundstream VR-651B** por infrarrojos. Funciona completamente offline, sin
telemetría ni cuentas.

- Paquete: `com.dilson.remoteir`
- minSdk 26 · compileSdk/targetSdk 35
- Emisor: `android.hardware.ConsumerIrManager` (NEC 38 kHz y RAW)

---

## Requisitos del entorno

| Componente | Versión usada |
|---|---|
| JDK | 17 (Temurin `jdk-17.0.21+9`) |
| Gradle | 8.9 (wrapper incluido) |
| AGP | 8.7.3 |
| Kotlin | 2.0.21 |
| Compose BOM | 2024.12.01 |
| Android SDK | platforms 35, build-tools 35.0.0 |

> No uses JDK 21+ ni el `java` del sistema si apunta a una versión distinta:
> AGP 8.7 exige JDK 17.

Configura la ruta del SDK en `local.properties`:

```properties
sdk.dir=/ruta/a/Android/Sdk
```

## Compilación

```bash
export JAVA_HOME=$HOME/.jdks/jdk-17.0.21+9
./gradlew assembleDebug
```

APK resultante: `app/build/outputs/apk/debug/app-debug.apk`

## Pruebas

```bash
./gradlew testDebugUnitTest
```

Cobertura actual: 29 pruebas unitarias sobre codificación NEC, complementos,
conversión decimal/hexadecimal, orden de bits, RAW, generación de los 256
comandos e importación/exportación de los JSON reales de IR Blaster.

## Instalación en el teléfono

Depuración inalámbrica (Fedora):

```bash
./scripts/connect.sh                 # ver dispositivos
./scripts/connect.sh IP:PUERTO       # conectar
./scripts/connect.sh --pair IP:PUERTO CODIGO
```

Despliegue completo con un solo comando:

```bash
./scripts/deploy.sh
```

Scripts disponibles:

| Script | Función |
|---|---|
| `scripts/connect.sh` | Emparejar/conectar por ADB inalámbrico |
| `scripts/build.sh` | Compilar el APK debug |
| `scripts/install.sh` | Instalar conservando datos (`install -r`) |
| `scripts/run.sh` | Abrir la aplicación |
| `scripts/logcat.sh` | Logcat filtrado |
| `scripts/screenshot.sh` | Captura de pantalla |
| `scripts/deploy.sh` | Compilar + instalar + abrir |

Los scripts detectan el serial correcto cuando ADB muestra entradas mDNS
duplicadas del mismo teléfono.

## Estructura

```
app/src/main/java/com/dilson/remoteir/
├── core/ir/             Motor infrarrojo (NEC, RAW, transmisor, gestor)
├── domain/model/        Perfiles, elementos, estilos, comandos
├── data/                Room, DataStore, repositorio, import/export
└── ui/                  remote · editor · laboratory · settings · transfer
```

## Notas sobre los códigos IR

- Las capturas RAW del export de IR Blaster decodifican en **MSB-first**
  (`8e3da57f` → `807FE817`). El perfil usa ese orden por defecto.
- `807F12ED` (Volumen +) se genera y transmite correctamente; verificado en el
  Laboratorio IR y por transmisión real.
- Los códigos con discrepancia entre hexadecimal y decimal se guardan con su
  alternativa y quedan en estado **Pendiente** hasta confirmación física.
- Que `ConsumerIrManager` acepte una transmisión **no confirma** que el equipo
  haya reaccionado: solo el propietario puede validarlo en el radio.

## Licencias

El catálogo Material Symbols se empaqueta localmente:
`app/src/main/assets/licenses/MaterialSymbols-LICENSE.txt` (Apache 2.0).
Índice de nombres y codepoints: `app/src/main/assets/icons/`.
