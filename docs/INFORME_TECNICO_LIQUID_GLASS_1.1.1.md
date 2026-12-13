# Informe técnico — SmoothRec 1.1.1 Gaming: sistema Liquid Glass integral

Registro de un checkout de desarrollo anterior, no de la release estable: nombre local `1.1.1-gaming`, `versionCode 30`, paquete `com.smoothrec.app`. La release estable oficial 1.1.1 usa código 29; no deben confundirse.

## 1. Objetivo cumplido

Se implementó un sistema de diseño Liquid Glass **nativo, centralizado y reutilizable** para toda la
interfaz, inspirado en los conceptos de la referencia indicada (superficies translúcidas, reflejos,
iluminación cenital, respuesta táctil, profundidad), adaptado a Android nativo sin copiar código web.

## 2. Arquitectura del motor

Nuevo paquete `com.smoothrec.app.ui.liquidglass` (11 archivos, sin dependencias externas):

| Archivo | Responsabilidad |
|---|---|
| `LiquidGlassEngine.kt` | Motor central: instala el fondo de cristal, construye superficies (degradado translúcido + brillo cenital + reflejo diagonal + borde luminoso + línea interior), ripple, blur trasero acotado, respuesta táctil de presión y liberación de recursos (`release`). |
| `LiquidGlassTheme.kt` | Resuelve la paleta completa (`Palette`) desde los atributos del tema activo (claro/oscuro/sistema) + utilidades de color. |
| `LiquidGlassStyle.kt` | `LiquidGlassVariant` (SURFACE, CARD, BUTTON, CHIP, CHIP_SELECTED, NAV, NAV_INDICATOR, DIALOG, FIELD, PILL, ICON_BUTTON, OVERLAY, OVERLAY_BUTTON) y `LiquidGlassStyle` con la receta visual de cada variante. |
| `LiquidGlassSurface.kt` | Vista reutilizable: modo contenedor (fondo de cristal) y modo backdrop ambiental (degradado + manchas difusas + luz cenital + blur real solo en API 31+). |
| `LiquidGlassButton.kt` | Chips/botones: superficie, estado seleccionado, color de texto y feedback táctil idempotente. |
| `LiquidGlassCard.kt` | Tarjetas (ajustes, grabación, calidad, resolución, FPS, audio, marca de agua, dispositivo, estadísticas) + reflejo dinámico. |
| `LiquidGlassNavigation.kt` | Barra inferior translúcida con lente indicadora deslizante animada y shimmer, con guards de ciclo de vida. |
| `LiquidGlassSwitch.kt` | Interruptores y SeekBar con paleta del tema, estados seleccionado/deshabilitado y animación de conmutación. |
| `LiquidGlassDialog.kt` | Diálogos: ventana transparente, dim ambiental (`srScrim`), animaciones de entrada/salida compartidas y raíz de cristal. |
| `LiquidGlassAnimations.kt` | Animaciones unificadas (fade, slide, pop de selección, barrido de reflejo) + respeto a "reducir movimiento" + autodestrucción al desenganchar la vista. |
| `LiquidGlassFallback.kt` | Capacidades del dispositivo: `RenderEffect` solo desde API 31, radio de blur limitado a 80 px y superficie de respaldo con degradados para API 23–30. |

Las clases legadas `ui/GlassBackdrop`, `ui/GlassBackdropView` y `ui/GlassReflection` quedaron como
**delegados finos** sobre el motor: una única fuente de verdad, sin lógica visual duplicada.

## 3. Cobertura por pantalla

- **Principal (MainActivity)**: fondo de cristal, píldora de estado, FAB, tarjeta de perfil,
  fila de actualización, tarjeta de monitor, navegación inferior con lente de cristal animada
  (`LiquidGlassNavigation`), reflejos de entrada omitidos durante la grabación.
- **Ajustes (SettingsActivity)**: todas las tarjetas, los 41 chips seleccionables (estilo unificado
  vía `LiquidGlassButton.styleChip` + pop de selección), los 3 switches y la SeekBar de opacidad
  con paleta Liquid Glass, tarjeta OTA con reflejo, feedback táctil centralizado.
- **Grabaciones**: filas con tarjeta de cristal, miniaturas con borde de cristal, insignia de duración.
- **HUD flotante y overlay FPS**: bolita y barra expandida con cristal oscuro de alto contraste,
  botones con ripple (drawables `bubble_background`, `overlay_bar_background`, `overlay_button_background`,
  `fps_overlay_background`).
- **Diálogos**: `UpdatePromptDialog` (hoja OTA), `SetupAssistant` y `UpdateInstallActivity`
  usan `LiquidGlassDialog` + superficies del motor.
- **Temas**: claro, oscuro y del sistema; nuevos atributos `srGlassSurfaceStrong`, `srGlassSheen`,
  `srGlassInnerBorder`, `srScrim` definidos en ambos temas. La paleta de identidad (acentos
  `#7C5CFF`/`#5E3FE8`, rojo de grabación) se conserva.

## 4. Compatibilidad y rendimiento

- minSdk 23: `RenderEffect` se usa **solo** en API 31+ y protegido con try/catch; el radio se
  limita a 80 px (`LiquidGlassFallback.MAX_BLUR_PX`). En API 23–30 el "cristal" usa solo
  gradientes, bordes y sombras (fallback sin coste GPU).
- El fondo de ventana es **estático**: solo se redibuja al cambiar de tamaño, nunca por frame.
- No hay blur de pantalla completa por frame; los reflejos se omiten durante la grabación.
- Sin nuevas dependencias; sin trabajo en hilos extra; animaciones cortas que se cancelan antes
  de relanzarse y se desactivan con "reducir movimiento" del sistema.
- El motor de captura (servicio, encoder, muxer, audio, JNI/C++, frames, almacenamiento) **no fue
  modificado**: `git diff main` no toca `capture/`, `encoder/`, `muxer/`, `audio/`, `shortcut/`,
  `recording/`, `compat/` ni `src/main/cpp`.

## 5. Cambios de build (solo toolchain, no código del motor)

- AGP `8.7.3 → 8.11.0` (única versión completa en el repositorio Maven offline del entorno; el
  código fuente no usa APIs nuevas de AGP). Kotlin se mantiene en `2.0.21`.
- `compileSdk 35`, `targetSdk 35`, `minSdk 23`, Java 17 (sin cambios respecto a la beta).
- Se eliminó `android.aapt2FromMavenOverride` de `gradle.properties` (apuntaba a una ruta Termux
  inexistente; PocketDev configura globalmente el aapt2 ARM64 del SDK vía init.d).
- Memoria de build: `org.gradle.jvmargs` y `kotlin.daemon.jvmargs` ampliados (el daemon por
  defecto se quedaba sin Metaspace en este entorno).

## 6. Resultado de compilación

El bloque siguiente se conserva como un **resultado histórico documentado para aquel checkout local**; no demuestra que la release oficial 1.1.1 tuviera código 30 ni valida el candidato actual. No se repitió la compilación en esta fase. La descarga de AGP está bloqueada actualmente por DNS, por lo que aquí no se declara una compilación exitosa.

```
gradle :app:assembleDebug -Psmoothrec.nativeBuild=false
BUILD SUCCESSFUL in 8m 9s — 35 tasks
APK: app/build/outputs/apk/debug/app-debug.apk (1.7 MB)
aapt2 dump badging: package='com.smoothrec.app' versionCode='30' versionName='1.1.1-gaming'
minSdk 23 · targetSdk 35 · compileSdk 35
```

El informe anterior también registró `python3 -m unittest discover -s tools/perf` → 6/6 OK. No se volvió a ejecutar en la fase de información y versiones.
