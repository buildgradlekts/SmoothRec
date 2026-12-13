# Auditoría OTA — estado de la versión 30

**Revisión:** 2026-12-12
**Repositorio:** https://github.com/buildgradlekts/SmoothRec
**No se ha publicado ni activado OTA durante esta revisión.**

## Situación verificada en GitHub

| Dato | Estado comprobado |
|---|---|
| Endpoint OTA | `https://api.github.com/repos/buildgradlekts/SmoothRec/releases/latest` |
| Última release no-prerelease | [`v1.1.1-gaming`](https://github.com/buildgradlekts/SmoothRec/releases/tag/v1.1.1-gaming) |
| Versión/código publicado | `1.1.1-gaming` / 29 |
| Asset APK de producción | [`SmoothRec-1.1.1-gaming-code29.apk`](https://github.com/buildgradlekts/SmoothRec/releases/download/v1.1.1-gaming/SmoothRec-1.1.1-gaming-code29.apk) |
| SHA-256 asset y descarga | `a97d36dc84fa31d05ec9c8621c2edd1b70e59b0eddb3931ee166a55ec66b17af` |
| Candidata 1.1.2/code30 | No existe release, tag de ese nombre ni APK oficial |

El endpoint es dinámico de GitHub Releases. No se encontró un manifiesto JSON local ni una URL hardcoded de APK de versión candidata.

## Comportamiento del actualizador (código actual)

`UpdateManager` consulta el endpoint anterior:

- Excluye borradores y releases prerelease.
- El nombre presentado proviene de `tag_name`.
- Obtiene un código explícito de release/tag/asset; compara con el instalado y solo ofrece versiones superiores.
- Requiere URL HTTPS, hash SHA-256 publicado, package compatible, `minSdk` soportado y certificado coincidente con la aplicación instalada antes de instalar.
- Descarga/instalación requieren aceptación del usuario; Android abre su instalador.

Por tanto, el estado actual no ofrece 1.1.2. Tener `versionCode 30` en el checkout local no publica ni hace disponible esa versión.

## Preparación para futura publicación (no ejecutada)

Cuando el APK candidato haya superado validación:

1. Usar tag `1.1.2-CR7PR0MAX`, para que la app presente el `versionName` esperado.
2. Escribir `versionCode: 30` en las notas de la release.
3. Adjuntar un APK real del package `com.smoothrec.app`, compilado y firmado con la identidad oficial original. No usar una clave nueva ni el asset histórico `app-debug.apk` como APK de producción.
4. Confirmar que GitHub publica un digest SHA-256 real del asset.
5. Publicar solo como release normal (no draft/prerelease) tras resolver el conflicto del código30 descrito a continuación.

No usar `v30` como tag de esa futura release: el actualizador muestra el tag como nombre de versión, y la aplicación debería presentar `1.1.2-CR7PR0MAX`.

## Conflicto de seguridad/compatibilidad: code30 ya retirado

GitHub conserva `retirada-v30` como prerelease retirada. Su APK package `com.smoothrec.app` usa `versionCode 30`, pero su certificado SHA-256 (`5e1c5eefeae6a6e2031dfb8979dcf7e629d3e1cd2738f5062a60c9a684380fe3`) difiere de la firma estable (`17927bed24613406386d0c19f735e692d241668408c0fd6851b56dc8760553e9`). El APK retirado tiene hash verificado `0cf26ad5d9b808d85d9c8425ec1ab088baaf2340dbb18069c7fa7d520403cba0`.

La app estable code29 puede recibir una release code30 firmada con la clave correcta. Una instalación de la variante retirada code30 no puede recibir otra code30 mediante el flujo actual: `downloadedCode` debe ser estrictamente mayor que el instalado y Android también rechazaría una firma distinta. La documentación no debe prometer OTA de actualización a esos usuarios. Este conflicto necesita resolución de versión/recuperación antes de la publicación; aquí no se cambió código ni clave.

`retirada-v30-diag` también está marcada retirada y es un gemelo de diagnóstico, no la aplicación de producción. `test-restore-base` es prerelease y tiene package de prueba distinto. Ninguna de esas publicaciones se muestra como descarga vigente.

## Certificados y hashes verificados

Se descargaron los assets oficiales code29, code28, beta code26 y retirada code30. Los hashes calculados coincidieron con los `digest` de GitHub. Los tres APKs 29/28/26 comparten huella SHA-256 de certificado `17927bed24613406386d0c19f735e692d241668408c0fd6851b56dc8760553e9` (Android Debug); la retirada code30 tiene la huella distinta indicada arriba. El APK de 1.1.2 no existe, así que no se le asigna hash ni certificado.

## Datos de historial y trazabilidad

- `releases/latest`: v1.1.1-gaming, code29; comprobado contra GitHub el 2026-12-12.
- Release histórica v1.1.0-gaming: code28, no-prerelease.
- Release histórica 1.0.0-beta: code26; el nombre indica beta pero GitHub marca `prerelease=false`.
- Tags `v1.1.1-gaming`, `v1.1.0-gaming` y `1.0.0-beta` comparten commit `04bdeca`; las releases adjuntan APKs con códigos/hashes diferentes.
- Tags `v18`, `v19` y `v21` comparten commit `4477ce8`; las releases `v19` y `v21` ambas anuncian code21.
- La revisión de releases y tags devolvió una sola página en ambos casos (página 2 vacía).

Más detalles, historial cronológico y enlaces: [README — Repositorio y versiones](../README.md#repositorio-y-versiones) y [informe de discrepancias](INFORME_ACTUALIZACION_1.1.2.md).

## Alcance y validación

- No se modificaron URL OTA, instalación, firma, permisos ni subsistemas de grabación.
- No se creó release, no se hizo push y no se generó APK.
- Enlaces a release/asset de producción comprobados y APK code29 descargado para hash/certificado.
- No se probó actualización en un dispositivo: `adb` no está disponible.
- No se ejecutó compilación nueva; el bloqueo conocido es DNS al resolver `dl.google.com` para obtener AGP.
