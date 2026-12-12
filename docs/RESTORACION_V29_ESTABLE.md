# Restauración controlada a la versión estable 1.1.1-gaming (versionCode 29)

> Rama: `restore/v1.1.1-gaming-code29-stable`
> Base de código: `main` @ `c7dc7c4` (árbol `04bdeca` "release: SmoothRec 1.0.0 beta"),
> que es **el último árbol sin Liquid Glass** existente en el repositorio.

Este documento explica qué se restauró, qué **no** se pudo restaurar y por qué,
con evidencia verificable. No se ha inventado ninguna funcionalidad.

---

## 1. Punto de partida: la v29 oficial nunca estuvo en el repositorio

| Comprobación | Resultado |
|---|---|
| `versionCode 29` en todo el historial git (`git log --all -S`) | **0 coincidencias** — la secuencia real es 26 → 27 → 30 |
| 18 etiquetas y todas las ramas remotas | ninguna referencia a la v29 (`v1.1.1-gaming` → `04bdeca` = código **26**) |
| Objetos inalcanzables, reflog, stash | sólo un blob suelto ajeno; ningún commit de la v29 |
| Barrido de los 451 blobs del repo | **0** apariciones de `com.smoothrec.app.gaming` |
| Assets de la release `v1.1.1-gaming` | sólo el APK; no existe ZIP de fuentes |

**Conclusión:** el APK v29 se compiló desde un árbol local que nunca se subió al
repositorio. No existe una fuente exacta que "restaurar".

## 2. Qué se restauró: la base pre-Liquid-Glass

La v29 fue reconstruida **forense desde su propio APK**. Resultado:

| Inventario | v29 oficial | Base `main` (`04bdeca`) |
|---|---|---|
| Clases DEX totales | 1.390 | 1.370 (**96,4 %** idénticas) |
| Drawables | 52 | **52 / 52 idénticos byte a byte** |
| Atributos `sr*` | 26 | 26 |
| Paquete `ui/liquidglass` | **ausente** | **ausente** |
| AGP con el que se compiló | 8.7.3 | 8.7.3 (`build.gradle.kts`) |
| Kotlin / Java | 2.0.21 / 17 | 2.0.21 / 17 |

La base restaurada es, por tanto, **la v29 sin el bloque "Gaming Intelligence 2.0"**
(20 clases y 53 cadenas que jamás se versionaron) y con el sistema de Liquid Glass
introducido después **completamente eliminado**.

### 2.1 Cambios aplicados a la base (2 ficheros)

| Fichero | Cambio | Motivo |
|---|---|---|
| `app/build.gradle.kts` | `versionCode 26 → 29`, `versionName 1.0.0-beta → 1.1.1-gaming` | Restituir la identidad pública exacta de la v29 estable |
| `gradle.properties` | Se elimina `android.aapt2FromMavenOverride=/data/user/0/ai.antigem/...` | Esa ruta es de otro dispositivo (Termux) y no existe aquí; el aapt2 ARM64 del SDK lo configura globalmente PocketDev. Se añade `-XX:MaxMetaspaceSize` para evitar el OOM de Metaspace observado en builds anteriores |

**No se ha tocado ningún otro fichero de código.** Verificado con
`git diff 04bdeca --stat`: 2 ficheros, 3 líneas.

## 3. Lo que NO se ha restaurado (y por qué)

| Ausente | Evidencia | Decisión |
|---|---|---|
| 20 clases `gaming.*` / `GamingPerformance*` / `SheenDrawable` | El inventario de clases del APK v29 las contiene; **ninguna** existe en el historial git, ni como blob ni como objeto suelto | **No se inventan.** Reconstruir 20 clases a partir de bytecode DEX sin fuente no es una restauración fiable: produciría código no auditado con el nombre de la v29 |
| 53 cadenas `gaming_*` | Presentes en `resources.arsc` de la v29, ausentes en `strings.xml` de la base | Ídem: los **recursos** sí se podrían copiar, pero sin las clases que los consumen la app no referenciaría nada, y un APK con recursos huérfanos no es la v29 |
| Actualizador OTA de la v29 (`/releases?per_page=30`, sin filtro de `prerelease`) | Extraído del **bytecode real** del DEX de la v29 | La base usa `/releases/latest` con filtro explícito de `draft`/`prerelease`. Se **conserva la versión de la base** (más restrictiva y segura); documentado en el informe de diferencias |

## 4. Motor de grabación: intacto

Los 24 ficheros del motor de grabación, encoder, muxer, audio, JNI y C++ son
**byte a byte los de `04bdeca`**. Huella del árbol completo:

```
404c378bc560eb9dc223716e7a6280080327cf6ddb36faf9674f5a9a5590eae3
```

(comando: `git ls-tree -r 04bdeca app/src/main/java/com/smoothrec/app/{capture,encoder,muxer,audio} app/src/main/cpp | sha256sum`)

### 4.1 Verificación contra el APK v29 oficial (comparación de DEX)

Clases `com.smoothrec.app` en los DEX: **v29 = 349 · APK restaurado = 347**
(diferencia = las 2 clases `GamingFormat`, nunca versionadas).

Paquete `ui/` **idéntico** en ambos APK:

| Clase | v29 | Restaurado |
|---|---|---|
| `ui/GlassBackdrop`, `GlassBackdropView`, `GlassReflection`, `LocaleHelper`, `ThemeHelper` | ✅ | ✅ |
| `ui/SheenDrawable` | ✅ | ✅ |
| `ui/GamingFormat` | ✅ | ❌ (nunca versionado) |
| **`ui/liquidglass/*`** | ❌ | ❌ |

Referencias a `liquidglass` en el DEX: **0 en ambos**.

Motor de grabación, comparación clase a clase:

| Paquete | v29 | Restaurado | Diferencias |
|---|---|---|---|
| `audio/` | 30 | 30 | 0 (solo numeración de lambda sintética) |
| `encoder/` | 24 | 23 | 1 (`ExternalSyntheticBackport0`, artefacto del compilador) |
| `muxer/` | 6 | 5 | 1 (ídem) |
| `capture/` | 52 | 43 | 9: 5 son el bloque `GamingPerformance*` (nunca versionado) y 4 son lambdas sintéticas |

`capture/ProcessMetricsMonitor.kt` **sí existe** en la fuente base (verificado) y
`ScreenCaptureService` conserva sus métodos (`onCreate`, `onStartCommand`,
`startForeground`, `stopSelf`, `release`, `onConfigurationChanged`…). Las únicas
diferencias de nombres son sufijos `$$ExternalSyntheticLambdaN`, que dependen del
orden de compilación y **no** son código fuente.

**Conclusión:** el motor de grabación de la base restaurada es el de la v29 sin el
bloque `gaming.*` añadido. Ninguna clase de captura, encoder, muxer o audio se ha
reescrito, degradado ni «modernizado».

## 5. Toolchain

| Componente | Base restaurada | Nota |
|---|---|---|
| AGP | 8.7.3 | **El mismo con el que se compiló la v29** (verificado en `app-metadata.properties` del APK publicado) |
| Gradle wrapper | 8.11.1 | Coherente con AGP 8.7.3. La rama v30 era **incoherente** (AGP 8.11.0 exige Gradle ≥ 8.13 y el wrapper era 8.11.1 → `./gradlew` no compilaba) |
| Kotlin | 2.0.21 | Idéntico |
| Java | 17 | Idéntico |
| compileSdk / minSdk / targetSdk | 35 / 23 / 35 | Idénticos |
| Dependencias externas | **ninguna** | Sin cambios |

## 6. Canal OTA

Verificado con el simulador construido sobre los **5 regex extraídos del bytecode
real de la v29** (`evidencia/sim_updater.py`):

```
/releases/latest  ->  v1.1.1-gaming  (code 29)     <- canal estable
instalado 26 -> OFRECE v1.1.1-gaming
instalado 28 -> OFRECE v1.1.1-gaming
instalado 29 -> ya está al día
instalado 30 -> ya está al día
```

La v30 y la v30-diag quedaron **RETIRADAS** (prerelease + etiqueta `retirada-v*` +
cuerpo sin código explícito), sin borrar ninguna release, etiqueta ni APK histórico.

## 7. Estado y pruebas

### 7.1 Build (ejecutado)

```
gradle -I <init de entorno> :app:assembleRelease -Psmoothrec.nativeBuild=false
-> BUILD SUCCESSFUL in 9m 53s
```

El `init` de entorno solo añade `google()`/`mavenCentral()` al `buildscript` del
proyecto: el `init.d` global de PocketDev inyecta únicamente el Maven local, y
AGP 8.7.3 necesita dos transitivos que no están ahí
(`error_prone_annotations:2.18.0`, `j2objc-annotations:2.8`). **No forma parte del
proyecto versionado.**

### 7.2 Artefactos publicados

| Artefacto | SHA-256 | Nota |
|---|---|---|
| `SmoothRec-RESTORE-TEST.apk` | `b5ff4c1bc3bafdb05d5e2a296856aa45ce4f39dfa7bbc52fecb046ec163f0d93` | `applicationId com.smoothrec.app.restoretest`, code 29. **Convive con la v29**; no la sustituye |
| `SmoothRec-1.1.1-Gaming-Code29-RESTORE.zip` | `9e651c750c7608c2cd828e8e4b2f7cef825f3bcd4afd067780b350ce194609ee` | Código fuente completo de la rama (199 entradas) + APK firmado + este informe |

Publicados en la release **`test-restore-base`**, marcada como **Pre-release**
(por tanto invisible para `/releases/latest`).

### 7.3 Verificaciones ejecutadas

| Comprobación | Resultado |
|---|---|
| Build release de la rama restaurada | ✅ BUILD SUCCESSFUL |
| Build release de la variante paralela | ✅ BUILD SUCCESSFUL (8m 6s) |
| `aapt2 dump badging` del APK | `com.smoothrec.app.restoretest`, versionCode **29**, versionName `1.1.1-gaming`, minSdk 23, targetSdk 35 |
| Firma del APK | v1+v2+v3 verificadas, cert `5e1c5eef…` (clave debug local) |
| Referencias a `liquidglass` en el DEX | **0** (en el APK restaurado y en el v29 oficial) |
| Clases `com.smoothrec.app` | v29 = 349 · restaurado = 347 (las 2 de `GamingFormat`, nunca versionadas) |
| Paquete `ui/` | **idéntico** al del v29 oficial (incluida `SheenDrawable`) |
| Motor de grabación | sin reescrituras; solo clases `GamingPerformance*` ausentes y sufijos de lambdas sintéticas |
| `/releases/latest` | ✅ sigue siendo `v1.1.1-gaming` (code 29) |
| Simulador del actualizador v29 (regex del DEX real) | ✅ ofrece v29 a 26/28; "ya está al día" a 29/30 — **igual que antes de publicar** |
| Release estable `v1.1.1-gaming` | ✅ intacta (2 assets, prerelease=false) |
| Descarga real de los 3 APK/ZIP | ✅ HTTP 200 y SHA-256 idéntico al local |
| Paquete instalado en el teléfono | ✅ `com.smoothrec.app versionCode:29` — **sin tocar** |

### 7.4 Limitaciones y pruebas pendientes

1. **La clave de firma oficial `17927bed…` no existe en este entorno** (solo está la
   debug `5e1c5eef…`). Por eso el APK reconstruido **no puede instalarse encima de la
   v29**: la app oficial de la release `v1.1.1-gaming` (firma `17927bed…`) sí, y es la
   que debes usar para la instalación normal.
2. **El APK de prueba usa `applicationId com.smoothrec.app.restoretest`** precisamente
   para poder instalarse en paralelo y **no** interferir con la v29 del teléfono. Si se
   instala, aparecerá como *SmoothRec RESTORE TEST*.
3. **Pruebas en dispositivo pendientes** — este entorno no tiene ADB ni root y
   Android 15 bloquea el lanzamiento remoto de apps. Queda por verificar en el
   teléfono: arranque, Ajustes (abrir/cerrar 30 veces, scroll rápido), grabación
   (audio interno, micrófono, MP4, sincronización A/V) y el actualizador OTA.
4. Las 20 clases `gaming.*` y 53 cadenas `gaming_*` **no se han reconstruido**: no
   existen en el historial git y no es posible recrearlas fielmente desde el DEX.
   El APK restaurado es la v29 **sin** ese bloque, no una falsificación de él.
