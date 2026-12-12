# SmoothRec — Grabador de pantalla para Android

Grabador de pantalla desarrollado principalmente en **Kotlin** con Android SDK. Incluye una biblioteca C++ opcional vía Android NDK/JNI para evaluar la mezcla PCM; Kotlin continúa siendo la implementación predeterminada y alternativa.

- `applicationId`: `com.smoothrec.app`
- Rama `1.1.1-gaming`: `versionCode 30` · `versionName 1.1.1-gaming` (sistema Liquid Glass integral, OTA en código 30)
- `minSdk 23` · `targetSdk 35` · `compileSdk 36` · JVM 17
- Android NDK `27.2.12479018` · CMake `3.22.1`; JNI opcional, desactivado por defecto.
- Interfaz con sistema de diseño **Liquid Glass** centralizado (`com.smoothrec.app.ui.liquidglass`): motor único de superficies translúcidas, reflejos, iluminación, respuesta táctil y animaciones, con respaldo para API 23-30 y `RenderEffect` acotado en Android 12+.
- Salida en MP4 dentro de `Movies/SmoothRec` mediante MediaStore.

## Repositorio y versiones

| Repositorio | Uso | Última release |
|---|---|---|
| [`buildgradlekts/SmoothRec`](https://github.com/buildgradlekts/SmoothRec) | Repositorio oficial y única fuente del actualizador | **1.0.0-beta · código 26** |

### Descarga actual

- APK directo (1.0.0-beta): https://github.com/buildgradlekts/SmoothRec/releases/download/1.0.0-beta/app-debug.apk
- Página de la release: https://github.com/buildgradlekts/SmoothRec/releases/tag/1.0.0-beta
- SHA-256: `455ba5bbc1e0c79d9a67bc66de79f19b45d546e0bd021176ba9d3499a9db8288`
- Firma: certificado `Android Debug`, con la huella SHA-256 `17927bed24613406386d0c19f735e692d241668408c0fd6851b56dc8760553e9`, la misma que las versiones anteriores, por lo que Android permite actualizar sin desinstalar.

Para instalar un APK descargado fuera de Play Store, Android puede pedir autorizar **“Instalar aplicaciones desconocidas”**. No desinstales la versión anterior si quieres conservar los vídeos y las preferencias.

> El build de pruebas usa la ruta Kotlin; JNI permanece desactivado mientras se esperan mediciones en dispositivo.

## Interfaz

- Superficies translúcidas con bordes luminosos discretos, esquinas redondeadas y reflejos suaves en tarjetas y controles.
- Botones de opciones con estilos diferenciados para selección y respuesta táctil ripple.
- Barra inferior flotante con indicador de sección seleccionada; conserva las acciones y destinos existentes.
- Variantes de cristal para los temas claro y oscuro, sin dependencias externas. En Android 12+ el fondo se difumina con `RenderEffect` (desenfoque real); en versiones anteriores se usan degradados suaves equivalentes. El fondo es estático y los reflejos se omiten durante la grabación para no afectar a los FPS.
- Perfiles rápidos Ligero, Equilibrado y Calidad; la estimación de tamaño por hora es orientativa y se mantiene disponible el ajuste detallado.
- Biblioteca con búsqueda, orden por fecha/tamaño/duración y selección múltiple para compartir o borrar.
- El editor de vídeo está en desarrollo y no está disponible en esta beta.
- Avisos opcionales por poco espacio (menos de 1 GB) o temperatura grave; el usuario puede activar la detención segura al quedar menos de 250 MB libres. No se cambian FPS ni calidad automáticamente.
- Mosaico opcional de Ajustes rápidos (Android 7+): abre SmoothRec; el permiso de captura del sistema sigue siendo obligatorio.
- Botones de Ajustes con respuesta táctil y selección animada.

## Actualizaciones OTA

SmoothRec consulta únicamente la API oficial de GitHub Releases de `buildgradlekts/SmoothRec` (`https://api.github.com/repos/buildgradlekts/SmoothRec/releases/latest`). No usa Google Play, Tiendas alternativas ni repositorios históricos.

- Compara el `versionCode` publicado con el instalado; si la release no lo declara, compara la etiqueta semántica sin inventar códigos.
- Muestra una hoja inferior Liquid Glass con versión instalada, versión nueva, tamaño, notas de la release y acciones **Actualizar / Más tarde / No volver a preguntar**.
- La descarga es reanudable y muestra progreso animado, tamaño, cancelación y errores de conexión claros.
- Antes de instalar exige SHA-256 publicado, nombre de paquete `com.smoothrec.app`, `versionCode` estrictamente mayor, `minSdk` compatible y la misma firma que la app instalada. Si falta el hash o algo no coincide, la instalación se detiene.
- Solo abre el instalador oficial de Android mediante `ACTION_VIEW` y `FileProvider`; nunca instala en silencio.
- La fila «Actualización lista para instalar» de Inicio comprueba el APK cacheado fuera del hilo principal y ofrece la instalación tras revalidarlo.

La beta se centra en la grabación, biblioteca, ajustes y actualización OTA. El editor de vídeo no está disponible en esta versión.

## Asistente de permisos (una sola vez)

El asistente visual se muestra únicamente la primera vez, o cuando se abre explícitamente desde la app:

- Explica audio, micrófono, captura de pantalla, notificaciones y optimización de batería con iconos y estado por paso.
- La aceptación se guarda de forma permanente en `SharedPreferences` (`smoothrec_setup`, clave `setup_acknowledged`).
- Ya no depende de `versionCode`, SDK, ajustes ni estado de permisos: actualizar la app no vuelve a mostrarlo.
- Las instalaciones que aceptaron el aviso con el formato anterior se migran automáticamente.
- Si el usuario revoca un permiso desde Ajustes de Android, no reaparece el recuadro: `MainActivity` solicita **solo el permiso que falta** cuando se pulsa Grabar.
- Hay una única instancia activa del diálogo, sin duplicados entre pantallas ni componentes.

## Motor de grabación

- `ProjectionHost`: **un solo `VirtualDisplay`** por consentimiento de `MediaProjection`. El callback se registra una vez, antes de crear el display; cada grabación solo cambia la Surface (`setSurface`) y su tamaño (`resize`). `onCapturedContentResize()` ajusta la proporción del contenido sin superar el tamaño del encoder.
- `CaptureSession`: orquesta captura → codificación → muxer → MediaStore. Al terminar, llama a `host.detach()` **antes** de liberar renderer y encoder.
- `HardwareVideoEncoder`: `MediaCodec` asíncrono con entrada Surface; callback instalado antes de `configure()` y repuesto tras cada `reset()`. El codec y la Surface se limpian con `try/finally` si el arranque falla.
- `EncoderFactory.createAndStart()`: prueba cada codificador H.264 (hardware primero, software como último recurso) hasta que uno arranca de verdad y libera el anterior si falla.
- `AacAudioEncoder`: el EOS se reintenta hasta encolarse y se confirma; `stop()` devuelve si el hilo terminó. Si el hilo AAC no acaba a tiempo, el MP4 se descarta en vez de publicarse incompleto.
- `Mp4Muxer`: escribe H.264 y AAC en MP4 sobre el descriptor de MediaStore; ruta estable sin copias de `ByteBuffer` y PTS monótonos por pista.
- La codificación H.264/AAC continúa en `MediaCodec` y la captura/render continúa en las APIs gráficas Android; no se duplicaron en C++.
- Finalización: `signalEndOfInputStream()`, drenado, `MediaMuxer.stop()/release()`, cierre del `ParcelFileDescriptor` y publicación con `IS_PENDING=0`.
- `MediaProjection.Callback`: la revocación del consentimiento cierra la sesión activa y libera el host.
- Servicio en primer plano tipo `mediaProjection` con notificación persistente y WakeLock con timeout.

### Configuración de grabación

| Parámetro | Valor |
|---|---|
| Resolución | Pantalla / 1080P / 720P, derivada de la relación de aspecto real |
| FPS | 60 / 30 como objetivo, no garantía |
| Audio | Audio interno / Micrófono / Interno + micrófono |
| Códec | H.264 (`video/avc`) |
| Perfil / nivel | High / AVC Level 5 |
| Bitrate | AUTO (3–24 Mbps según resolución y FPS) / 4 / 8 / 12 / 16 / 24 Mbps |
| AAC | 96 kbps estéreo o 64 kbps mono |
| Contenedor | MP4 |
| Almacenamiento | `Movies/SmoothRec` vía MediaStore |
| Por defecto | Pantalla · 60 FPS · audio interno |

También están disponibles el límite de duración **Ilimitado / 5 / 15 / 30 / 60 min** y la **pausa/reanudación** desde la interfaz, la notificación y la barra flotante.

`CaptureSizeResolver` consulta `VideoCapabilities` para validar tamaño, alineación y tasa. Si la combinación elegida no es compatible, prueba la misma tasa con menor resolución y después 30 FPS, avisa al usuario y refleja los valores aplicados en la notificación. Nunca se estira, recorta ni gira la imagen.

En el Redmi Note 13 4G (1080×2400), Pantalla y 1080P convergen en **864×1920** y 720P produce **720×1600**. En pantallas 1080×2160, 1080P produce **960×1920** y 720P **720×1440**.

No se escribe metadato de rotación: el encoder mantiene fijas las dimensiones de la grabación. En Android 14+, `onCapturedContentResize()` redimensiona el `VirtualDisplay` a la proporción del contenido compartido sin superarlas; el MP4 no cambia de resolución a mitad de grabación.

## Audio

- Audio interno mediante `AudioPlaybackCaptureConfiguration` sobre `MediaProjection` (API 29+).
- El formato PCM se detecta en tiempo de ejecución: se prueba estéreo a 48 kHz y se desciende a mono y/o 44,1 kHz si hace falta. Se comprueban `AudioRecord.getMinBufferSize()`, el estado real de `AudioRecord` y la existencia de un codificador AAC.
- La mezcla de interno + micrófono aplica ganancia y limitación suave para evitar saturación; ambas fuentes comparten reloj PCM y se codifican en una sola pista AAC sincronizada con el vídeo.
- `AudioMixer` conserva la lectura y sincronización en Kotlin. `NativeAudioMixer` ofrece una ruta JNI que procesa los arrays PCM ya llenados y no reserva buffers auxiliares en C++; el runtime JNI puede fijar o copiar los arrays. Valida las longitudes antes de acceder y libera los arrays al terminar. El mezclador nativo está **desactivado por defecto** porque todavía no se ha medido en un dispositivo SmoothRec.
- Si una modalidad falla, se informa al usuario y se graba solo vídeo o la fuente disponible.
- Se han probado con sondas de API reales el codificador `c2.android.aac.encoder`, 48 kHz estéreo y el muxer AAC.

## Rendimiento

Cambios aplicados al motor sin modificar la interfaz, el audio, las preferencias ni la calidad seleccionada:

- La ruta GL con marca de agua coalesce eventos de `SurfaceTexture`: si llegan varios frames mientras se renderiza, se conserva el más reciente y se descartan los obsoletos (`staleFramesDropped`). **No se bajan los FPS configurados.**
- Se eliminó el `glClear` de pantalla completa porque el quad OES cubre todo el viewport; `eglSwapInterval(0)` evita esperas a vsync en la superficie del encoder.
- `glViewport` y `glDisable(GL_BLEND)` se fijan en `initEgl()`: **2 llamadas de estado GL menos por frame**, con el mismo resultado visual.
- La comprobación del APK cacheado del actualizador se ejecuta en un hilo auxiliar y entrega el resultado al hilo principal, sin bloquear `onResume`.
- Las miniaturas se deduplican durante el scroll: una sola decodificación por grabación, con actualización de todas las filas visibles enlazadas a ese id.
- Los fallos de liberación de codec/Surface que antes se silenciaban ahora quedan registrados en el diagnóstico.
- Telemetría separada y real: `captureFps` mide frames entregados por `SurfaceTexture`; `effectiveFps` mide los PTS de MediaCodec. Se registran frames obsoletos, cola máxima, edad máxima del frame, huecos de PTS, escrituras lentas y estado térmico (`PowerManager`, API 29+).
- Contadores primitivos y snapshots publicados como máximo dos veces por segundo. La ruta estable del muxer no copia `ByteBuffer`.
- `ThermalMonitor` informa y puede avisar al usuario cuando el estado térmico es grave; nunca cambia resolución, bitrate ni FPS automáticamente.

Los datos se escriben en `Descargas/SmoothRec-diagnostico.txt` con líneas `Telemetría:` cada 10 s y un resumen `Rendimiento:` / `Temperatura final:` al detener. Además de FPS, frames descartados, huecos PTS, tiempos máximos de escritura y estado térmico, la línea de telemetría registra resolución, objetivo de FPS, fuente de audio, compilación/uso real del mezclador, CPU del proceso y PSS. La línea final `Mezclador:` confirma si se procesó al menos un bloque PCM mediante JNI. CPU/PSS se muestrean cada 10 s en un hilo auxiliar; el muestreo se detiene durante la pausa. `cpuProcesoPct` es porcentaje de un núcleo lógico, y `pssKb` es memoria proporcional del proceso en KiB. La comprobación de UI añade la línea `UI: miniaturas del lote anterior peticiones=N duplicadasEvitadas=M`. También se emite el broadcast `com.smoothrec.app.action.RECORDING_STATS`, ahora con extras para CPU/PSS. El overlay flotante muestra únicamente FPS reales del encoder.

**Limitación de medición:** con la marca de agua desactivada, `VirtualDisplay` escribe directamente en la Surface de MediaCodec y no hay un consumidor intermedio que cuente frames sin añadir una copia; en ese modo `captureFps` es `0` (no medido), nunca un valor estimado. Las mejoras de FPS/latencia deben compararse en dispositivo con las líneas `Telemetría:` y `Rendimiento:`; este entorno no tiene teléfono ni `adb`.

### Análisis offline con Python

Python 3.10+ se usa solo en el equipo de desarrollo: no forma parte del APK ni del bucle de grabación. El analizador usa únicamente la biblioteca estándar y genera un informe Markdown y, opcionalmente, las muestras normalizadas CSV:

```sh
python3 -m unittest discover -s tools/perf -p 'test_*.py'
python3 tools/perf/analyze_smoothrec.py \
  --input kotlin=/ruta/diagnostico-kotlin.txt \
  --input nativo=/ruta/diagnostico-nativo.txt \
  --report /ruta/comparacion.md \
  --csv /ruta/muestras.csv
```

El informe resume FPS de captura (cuando se mide), FPS del encoder, descartes, huecos PTS y entregas/escrituras lentas por minuto, CPU p95, PSS p95, máximos de edad/entrega/escritura, temperatura y desfase inicial informado por el muxer. Etiqueta cambios relativos de al menos 5% como señales para revisar, no como significancia estadística. El desfase inicial de PTS no prueba sincronía audiovisual perceptual; para esa conclusión también se debe inspeccionar el MP4 y reproducirlo.

Para evaluar el mezclador JNI, generar una sesión Kotlin con la compilación normal y otra con `-Psmoothrec.nativeMixer=true`, usando **audio Interno + micrófono**. Repetir y alternar las sesiones en el mismo dispositivo con resolución, FPS, bitrate, marca de agua, duración y condiciones térmicas equivalentes. Registrar también fabricante/modelo, versión Android y configuración seleccionada junto al informe. El script no puede verificar que esas condiciones sean idénticas.

`DeviceCompat.kt` registra en el diagnóstico el modelo, Android/One UI, códec y FPS soportados, sin bloquear funciones por dispositivo.

## Compilación

Con el wrapper incluido (Gradle 8.11.1, AGP 8.7.3, Kotlin 2.0.21):

```sh
./gradlew assembleDebug --offline --no-daemon
```

O con el Gradle del entorno:

```sh
gradle assembleDebug
```

Para compilar una variante de diagnóstico que habilita la ruta JNI del mezclador:

```sh
./gradlew assembleDebug -Psmoothrec.nativeMixer=true
```

En Android/Termux aarch64, el CMake x86_64 distribuido por el SDK no se puede ejecutar. Para crear el APK de pruebas con la alternativa Kotlin en ese host:

```sh
./gradlew assembleDebug --offline --no-daemon \
  -Psmoothrec.nativeBuild=false -Psmoothrec.nativeMixer=false
```

Ese paquete no incluye `.so` nativa y la mezcla Kotlin permanece activa. En hosts Android Studio de escritorio, el build normal sigue compilando la biblioteca C++; JNI continúa optativo hasta medirlo.

La compilación normal (`smoothrec.nativeMixer=false`, valor predeterminado) utiliza el mezclador Kotlin. Antes de activar JNI en una distribución hay que comparar ambas rutas en el mismo dispositivo con buffers PCM representativos y revisar CPU, duración del ciclo de mezcla, estabilidad y sincronización. El tiempo de mezcla aislado no demuestra por sí solo una mejora de FPS o autonomía.

APK generado: `app/build/outputs/apk/debug/app-debug.apk`. La beta `1.0.0-beta` (`versionCode 26`) usa la ruta Kotlin y el certificado Android Debug existente.

## Estado de verificación

- `python3 -m unittest discover -s tools/perf -p 'test_*.py'`: 6 pruebas del analizador aprobadas.
- `compileDebugKotlin` pasó con `smoothrec.nativeMixer=false` y `true`. `audio_mixer.cpp` compiló y enlazó como biblioteca arm64 Android API 23 usando CMake/Ninja de Termux y el sysroot del NDK.
- `assembleDebug` pasó en esta ronda con `-Psmoothrec.nativeBuild=false`; el APK beta (código 26) no contiene `.so` y usa la ruta Kotlin.
- `assembleDebug` normal no se pudo completar en este entorno: Android Gradle Plugin intenta ejecutar el CMake x86_64 del SDK, incompatible con el host Android/Termux aarch64. La compilación Gradle con C++ empaquetado queda pendiente en un host de escritorio.
- No hay dispositivo de prueba conectado; no se midieron CPU, latencia, FPS, consumo ni sincronización A/V de la ruta JNI. Por ello continúa desactivada por defecto y no se afirman mejoras de rendimiento.
- `test` de Android/Gradle: `NO-SOURCE`; no hay pruebas instrumentadas en el proyecto. El analizador offline tiene 6 pruebas Python.
- `lintDebug`: sin repetir en esta ronda; históricamente 17 errores y 100 avisos preexistentes.
- `UpdateVersion.kt` se compiló y ejecutó fuera de Android con 21 comprobaciones (comparación semántica, `versionCode` explícito, rechazo de `#42` como código, SHA-256 y datos reales de la release v21).
- El APK beta tiene `package='com.smoothrec.app'`, `versionCode='26'`, `versionName='1.0.0-beta'` y `minSdk='23'`, verificado con `aapt dump badging`.
- La firma SHA-256 del APK coincide con la release pública anterior: `17927bed24613406386d0c19f735e692d241668408c0fd6851b56dc8760553e9`.
- La huella del certificado debug coincide con la de las versiones publicadas: `17927bed24613406386d0c19f735e692d241668408c0fd6851b56dc8760553e9`, requisito para que el actualizador acepte el APK oficial.
- No hay teléfono ni `adb` en este entorno: **no se ha validado en dispositivo** la descarga/instalación OTA real, el desenfoque en Android 12+, la grabación simultánea de voz y audio interno, la estabilidad a 60 FPS en juegos ni las tres grabaciones seguidas en Android 14+.

## Pendientes

1. Estabilidad y grabación

- [ ] Validar tres grabaciones consecutivas en Android 14+ reutilizando correctamente el consentimiento de MediaProjection.
- [ ] Verificar pausa y reanudación sin corrupción del MP4.
- [ ] Comprobar rotación y cambios de tamaño en modo «Una app».
- [ ] Validar grabaciones prolongadas en segundo plano.
- [ ] Comprobar estabilidad real a 60 FPS durante sesiones de juego.
- [ ] Investigar y corregir cualquier cierre inesperado durante la grabación.

2. Encoder, audio y rendimiento

- [ ] Simular fallo del primer encoder y bloqueo de AAC; impedir publicar MP4 incompletos.
- [ ] Verificar sincronización de audio interno, micrófono y modo mixto.
- [ ] Validar funcionamiento de H.264 por hardware.
- [ ] Evaluar el control numérico libre de bitrate en kbps.
- [ ] Comprobar que los indicadores de FPS y DROP representen datos reales.

3. HUD de monitorización

- [ ] Validar FPS reales durante grabaciones y juegos.
- [ ] Verificar CPU y RAM del proceso.
- [ ] Comprobar temperatura disponible y diferenciar temperatura de batería y estado térmico Android.
- [ ] Validar DROP de captura y encoder sin confundir variaciones normales de FPS con fotogramas perdidos.
- [ ] Confirmar que el HUD no afecte al rendimiento ni a la estabilidad.

4. Interfaz y estabilidad

- [ ] Corregir posibles cierres al entrar, salir y volver a Ajustes.
- [ ] Validar Liquid Glass en desplazamientos rápidos y cambios de configuración.
- [ ] Comprobar animaciones y transiciones sin provocar fugas de memoria.
- [ ] Verificar modo gaming inteligente y confirmar que sus funciones realmente se ejecuten.
- [ ] Validar temas oscuro, claro y sistema, además de las traducciones.

5. Compatibilidad y almacenamiento

- [ ] Validar grabaciones prolongadas en Samsung Galaxy A17 / One UI.
- [ ] Comprobar políticas de batería y restricciones de segundo plano.
- [ ] Simular almacenamiento inferior a 1 GB y 250 MB.
- [ ] Verificar avisos, cierre seguro del MP4 y comportamiento de la opción de detener grabación.

6. Actualizaciones OTA

- [ ] Probar el flujo OTA completo en un dispositivo real.
- [ ] Verificar consulta de versiones, descarga y SHA-256.
- [ ] Validar firma del APK y apertura del instalador.
- [ ] Comprobar recuperación ante descargas interrumpidas.

7. Distribución y publicación

- [ ] Generar APK de versión estable.
- [ ] Verificar instalación y actualización desde versiones anteriores.
- [ ] Comprobar Google Play Protect.
- [ ] Actualizar documentación, capturas y registro de cambios.
- [ ] Verificar publicación y enlaces de descarga.

Importante: una compilación exitosa no significa que una función esté validada. Las tareas deben marcarse como completadas únicamente después de las pruebas correspondientes en dispositivos reales.

## Acerca de SmoothRec

- Creador y responsable del proyecto: **Keiner**.
- Asistencia de desarrollo e inteligencia artificial: **ChatGPT (OpenAI)**.
- Implementación y colaboración técnica: **OpenClaude y OpenCode**.
- TikTok: https://www.tiktok.com/@keinerxzv
- Instagram: https://www.instagram.com/keinerxzv_/
