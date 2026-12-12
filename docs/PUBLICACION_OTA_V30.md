# Publicación real de SmoothRec versionCode 30 (OTA)

Fecha: 2026-12-12 · Rama: `1.1.1-gaming` (commit `a9f7c8f`) · Repo: `buildgradlekts/SmoothRec`

## Release creada (sin tocar la 29)

- Tag: **v30** → https://github.com/buildgradlekts/SmoothRec/releases/tag/v30
- Release id: 479157214 · no draft, no prerelease → es la `latest`
- Tag apunta al commit `a9f7c8f212f35774b5f1c6da94a82facb1eeef4d` (rama `1.1.1-gaming`, subida a origin)
- Release 29 (`v1.1.1-gaming`, asset `...-code29.apk`) verificada intacta tras la publicación

## Assets

| Asset | Tamaño | SHA-256 |
|---|---|---|
| `SmoothRec-1.1.1-gaming-code30.apk` | 1.406.803 B | `0cf26ad5d9b808d85d9c8425ec1ab088baaf2340dbb18069c7fa7d520403cba0` |
| `SmoothRec-1.1.1-gaming-code30.apk.sha256` | 100 B | (contiene el hash anterior) |

Descarga: https://github.com/buildgradlekts/SmoothRec/releases/download/v30/SmoothRec-1.1.1-gaming-code30.apk

## Cómo se generó el APK

1. `gradle :app:assembleRelease -Psmoothrec.nativeBuild=false` → BUILD SUCCESSFUL (sin NDK en el entorno; el code 29 publicado tampoco lleva `.so`)
2. `zipalign -f -p 4` → `apksigner sign` con `/root/.android/debug.keystore` (alias `androiddebugkey`) → esquemas **v1+v2+v3** verificados
3. Firma: cert SHA-256 `5e1c5eefeae6a6e2031dfb8979dcf7e629d3e1cd2738f5062a60c9a684380fe3` (debug keystore de este entorno PocketDev, la misma con la que se firma la build instalada desde aquí)

## Verificación del APK

- `aapt2 dump badging`: `package: name='com.smoothrec.app' versionCode='30' versionName='1.1.1-gaming'`, minSdk 23, targetSdk 35
- `apksigner verify --verbose`: Verifies (v1/v2/v3 true)
- SHA-256 local = digest que calcula GitHub del asset = SHA-256 al re-descargar el asset (bytes idénticos)

## Metadatos que consume UpdateManager (verificados contra la API real)

`GET https://api.github.com/repos/buildgradlekts/SmoothRec/releases/latest` devuelve:

- `tag_name = v30` → `UpdateVersion.explicitCode` = **30** (también `versionCode: 30` en las notas)
- asset `.apk` HTTPS con `digest: sha256:0cf26ad5...` y `SHA-256: 0cf26ad5...` en las notas → `extractSha256` = hash correcto
- `30 > 29` (instalado) → `CheckResult.Available`
- `verifyDownloadedApk` exigirá: sha256 del descargado == `0cf26ad5...`, package `com.smoothrec.app`, code 30 > instalado, code == 30, minSdk ≤ dispositivo y **firma intersecta con la instalada**

## Nota sobre la firma

El APK está firmado con la debug keystore de este entorno (`5e1c5eef...`). Eso instala limpio sobre cualquier build firmada con esa misma clave (las builds locales de este workspace). El asset code 29 publicado en GitHub fue firmado en otra máquina con otro certificado debug (`17927bed...`); si el teléfono tuviera instalada esa build concreta, Android rechazaría la update por firma y haría falta la clave privada correspondiente, que no existe en este entorno (auditado: solo `/root/.android/debug.keystore`).
