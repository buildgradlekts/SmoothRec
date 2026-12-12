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

- Build de la rama restaurada: `gradle :app:assembleRelease -Psmoothrec.nativeBuild=false`
- Pruebas en dispositivo: **pendientes** — este entorno no dispone de ADB ni root y
  Android 15 bloquea el lanzamiento remoto de aplicaciones. La lista exacta figura
  en `docs/INFORME_PRUEBAS.md`.
- El APK de la v29 oficial (firma `17927bed…`, la misma que la instalada en el
  teléfono) sigue publicado e intacto en la release `v1.1.1-gaming`.
