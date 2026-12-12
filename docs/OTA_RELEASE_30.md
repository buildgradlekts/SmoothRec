# OTA — publicar la actualización versión 30 ("no llega" resuelto)

Fecha: 2026-12-11 · Rama: `1.1.1-gaming` · APK local: `versionCode='30' versionName='1.1.1-gaming'`

## Diagnóstico de "no llega"

El actualizador OTA **no lee el `versionCode` del build local**: consulta
`https://api.github.com/repos/buildgradlekts/SmoothRec/releases/latest` y compara
el código publicado ahí con el instalado en el teléfono.

Estado actual del servidor (verificado el 2026-12-11 contra la API de GitHub):

| Release | Tag | Código anunciado | Asset |
|---|---|---|---|
| latest | `v1.1.1-gaming` | **29** (`versionCode 29` en las notas) | `SmoothRec-1.1.1-gaming-code29.apk` |
| anterior | `v1.1.0-gaming` | 28 | `...-code28.apk` |
| beta | `1.0.0-beta` | 26 | `app-debug.apk` |

**No existe ninguna release que anuncie el código 30.** Por eso:

- Si el teléfono tiene instalado el código **29** (la release `v1.1.1-gaming`): `29 > 29` es falso → "Ya tienes la versión más reciente" → no llega nada.
- Si el teléfono tiene el build local **30** (sideload): `29 > 30` es falso → tampoco llega nada.

Cambiar `versionCode = 30` en `app/build.gradle.kts` solo afecta al APK que se compila
localmente; **no cambia lo que el OTA ofrece**. La fuente de verdad del OTA es la release de GitHub.

## Publicar la release 30 (pasos exactos)

1. Compilar el APK (ya hecho, verificado):

   ```bash
   gradle :app:assembleDebug -Psmoothrec.nativeBuild=false
   # app/build/outputs/apk/debug/app-debug.apk
   # package: name='com.smoothrec.app' versionCode='30' versionName='1.1.1-gaming'
   # minSdk 23, targetSdk 35
   ```

2. Renombrar el asset y crear la release (ejemplo con `gh`):

   ```bash
   APK=app/build/outputs/apk/debug/app-debug.apk
   cp "$APK" SmoothRec-1.1.1-gaming-code30.apk
   SHA=$(sha256sum SmoothRec-1.1.1-gaming-code30.apk | cut -d' ' -f1)
   # SHA real del build actual:
   # a90ef6f6f46f7ebbdd9917bc852ba4ab32b718dfb3f265b9a99d1096a7f42849
   # tamaño: 1786788 bytes

   gh release create v30 \
     --repo buildgradlekts/SmoothRec \
     --title "SmoothRec 1.1.1 · Gaming (OTA code 30)" \
     --notes "SmoothRec 1.1.1 Gaming — OTA

   versionCode: 30

   - Sistema Liquid Glass integral (motor centralizado com.smoothrec.app.ui.liquidglass).
   - Corrección del OTA: la clave de 'omitir' ahora incluye el versionCode y la
     comprobación periódica (cada 6 h) vuelve a notificar aunque se haya omitido
     una versión anterior del mismo tag.

   SHA-256: $SHA" \
     SmoothRec-1.1.1-gaming-code30.apk
   ```

   Requisitos que el actualizador impone sobre la release:

   - **No draft ni prerelease**: `/releases/latest` los excluye.
   - Tag `v30` (coincide con `^v(\d+)$` → código explícito 30) **o** línea
     `versionCode: 30` en las notas (ambos funcionan; con tag `v30` sobran las notas).
   - Un asset cuyo nombre termine en `.apk` con URL HTTPS (`browser_download_url`).
   - Hash: GitHub publica automáticamente `digest: sha256:...` en el asset; además
     la línea `SHA-256: <hex>` de las notas y/o un asset hermano `.apk.sha256` sirven
     de respaldo. Sin hash, la app **rechaza** la descarga (`update_verify_hash_missing`).

3. Firma: el APK está firmado con la **clave debug**, igual que las releases
   anteriores (v9…v1.1.1-gaming). `verifyDownloadedApk` exige que la firma del APK
   descargado coincida con la instalada. Si el teléfono tiene una instalación con
   otra firma, hay que desinstalarla primero (los vídeos en `Movies/SmoothRec` se conservan).

## Qué pasa en el teléfono tras publicar (flujo verificado en código)

1. Al abrir la app, `MainActivity.onCreate → UpdateManager.checkForPrompt` (sin límite
   de 6 h) compara `30 > instalado`:
   - instalado 29 (o menos) → `CheckResult.Available` → diálogo `UpdatePromptDialog`.
   - instalado 30 → `UpToDate` → no avisa (correcto).
2. `MainActivity.onResume → UpdateManager.checkIfNeeded` (ahora sí cableado; antes era
   código muerto) comprueba cada 6 h y publica la **notificación** de actualización.
3. En Ajustes → "Buscar actualización" (`checkDetailed`) muestra el estado y el botón
   Instalar, que abre `UpdatePromptDialog`.
4. Descarga reanudable (`UpdateDownloader`) y antes de abrir el instalador
   `verifyDownloadedApk` exige: SHA-256 correcta, tamaño ≥ 100 KB, mismo package,
   `downloadedCode > installedCode`, `downloadedCode == 30` (el anunciado), minSdk
   compatible y **misma firma**.

## Cambios app-side incluidos en esta rama (fix de "no llega")

- `UpdateManager.skipVersion` ahora guarda la clave `tag#versionCode` cuando el
  servidor publica código explícito: si se republica el mismo tag con código mayor,
  el aviso vuelve a mostrarse (antes, omitir `v1.1.1-gaming` bloqueaba ese tag para siempre).
- `UpdateManager.checkIfNeeded` (comprobación cada 6 h + notificación) estaba definida
  pero **nunca se llamaba**; ahora se invoca desde `MainActivity.onResume` y la
  notificación respeta la versión omitida.
- `UpdatePromptDialog` pasa el `versionCode` al omitir.

Ningún archivo del motor de grabación (`capture/`, `encoder/`, `muxer/`, `audio/`, `cpp/`) fue tocado.

## Verificación ejecutada en este entorno

- `gradle :app:assembleDebug -Psmoothrec.nativeBuild=false` → BUILD SUCCESSFUL (exit 0).
- `aapt2 dump badging app-debug.apk` → `versionCode='30' versionName='1.1.1-gaming'`, minSdk 23, targetSdk 35.
- SHA-256 del APK: `a90ef6f6f46f7ebbdd9917bc852ba4ab32b718dfb3f265b9a99d1096a7f42849` (1.786.788 bytes).
- Tests del repo (`tools/perf/test_analyze_smoothrec.py`): 6/6 OK.
- API de GitHub consultada en vivo: `releases/latest` = `v1.1.1-gaming` código 29 (confirmado que falta la release 30).

## Pendiente (requiere el repo/credenciales de GitHub y un dispositivo)

- Publicar la release `v30` con el APK anterior (paso 2 de arriba).
- En un teléfono con código 29 instalado: abrir la app → debe aparecer el diálogo de
  actualización a v30; si no, Ajustes → Buscar actualización → Instalar.
- Probar "No volver a preguntar" en v29-tag y republicar el mismo tag con código 30:
  el aviso debe reaparecer (gracias a la clave `tag#code`).
- Causa ambiental a tener en cuenta: la API de GitHub limita a 60 peticiones/hora por IP
  sin autenticar; si se excede responde 403 y la app muestra error de conexión
  (no "sin actualizaciones"). Con el build publicado esto no aplica en uso normal.
