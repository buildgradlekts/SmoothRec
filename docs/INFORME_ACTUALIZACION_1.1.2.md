# SmoothRec — informe de repositorio, versiones, OTA y firma

**Verificación realizada:** 2026-12-12
**Repositorio oficial:** https://github.com/buildgradlekts/SmoothRec
**Estado local:** rama de trabajo `congenial-meme`, HEAD `a9f7c8f`; no se cambió de rama.

## Conclusiones de versión

- Última release estable ofrecida por la API `releases/latest`: **1.1.1 Gaming Intelligence 2.0**, `versionCode 29`, tag `v1.1.1-gaming`. Publicada el 2026-12-05 y marcada por GitHub como no-prerelease.
- Release inmediatamente anterior: **1.1.0 Gaming Intelligence 2.0**, `versionCode 28`, tag `v1.1.0-gaming`.
- Candidata local: **1.1.2-CR7PR0MAX**, código 30, pendiente de validación. No hay release ni tag con ese nombre, ni asset APK que pueda descargarse.
- No se ha creado ni publicado una release, ni activado OTA, ni realizado push.

## Historial verificado

Se consultaron releases y tags del repositorio oficial, incluidas todas las páginas devueltas por la API (página 2 vacía). Las releases históricas que constan son: 1.1.1/código 29; 1.1.0/28; 1.0.0-beta/26; 0.7.1/21; 0.7.0/18; 0.6.0/17; 0.5.9/16; 0.5.8/15; 0.5.7/14; 0.5.6/13; 0.5.5/12; 0.5.4/11; 0.5.3/10; 0.5.2/9. Las fechas, nombres y enlaces están en la tabla de [README](../README.md#5-historial-de-versiones-publicadas).

La release beta `1.0.0-beta` se titula beta, pero GitHub marca `prerelease=false`. La etiqueta `v19` tiene una release que repite el código 21 de `v21`; no se presenta como código 19.

## Verificación de APKs y certificados

Se descargaron los assets oficiales y se comparó el hash calculado con el digest de GitHub. Se leyó el certificado PKCS#7 de `META-INF/*.RSA`; `jarsigner -verify` terminó con código 0 en los APKs indicados.

| Asset real | SHA-256 APK comprobado | SHA-256 certificado | Resultado |
|---|---|---|---|
| [1.1.1 code29](https://github.com/buildgradlekts/SmoothRec/releases/download/v1.1.1-gaming/SmoothRec-1.1.1-gaming-code29.apk) | `a97d36dc84fa31d05ec9c8621c2edd1b70e59b0eddb3931ee166a55ec66b17af` | `17927bed24613406386d0c19f735e692d241668408c0fd6851b56dc8760553e9` | Android Debug |
| [1.1.0 code28](https://github.com/buildgradlekts/SmoothRec/releases/download/v1.1.0-gaming/SmoothRec-1.1.0-gaming-code28.apk) | `368750d93e319b77140e3de087a44f5dde683c42227226b9b67f41f5a277f01d` | `17927bed24613406386d0c19f735e692d241668408c0fd6851b56dc8760553e9` | Android Debug |
| [1.0.0-beta code26](https://github.com/buildgradlekts/SmoothRec/releases/download/1.0.0-beta/app-debug.apk) | `455ba5bbc1e0c79d9a67bc66de79f19b45d546e0bd021176ba9d3499a9db8288` | `17927bed24613406386d0c19f735e692d241668408c0fd6851b56dc8760553e9` | Android Debug; asset histórico de beta |
| [Variante retirada code30](https://github.com/buildgradlekts/SmoothRec/releases/tag/retirada-v30) | `0cf26ad5d9b808d85d9c8425ec1ab088baaf2340dbb18069c7fa7d520403cba0` | `5e1c5eefeae6a6e2031dfb8979dcf7e629d3e1cd2738f5062a60c9a684380fe3` | Android Debug; firma diferente; retirada |

Los tres APKs históricos 29/28/26 comparten certificado comprobado. Eso acredita compatibilidad de identidad de firma entre esos archivos, no garantiza compatibilidad con dispositivos o instalaciones no probadas. El APK retirado de código 30 no comparte firma con la estable y la release lo identifica como no recomendable. No se verificó un certificado para 1.1.2 porque aún no hay APK candidato publicado.

El `jarsigner` de Java verificó la firma JAR. No se dispone de `apksigner` en el entorno para afirmar qué esquemas adicionales v2/v3 incluye cada archivo.

## Discrepancias de tags, commits y releases

1. Los tags `v1.1.1-gaming`, `v1.1.0-gaming` y `1.0.0-beta` apuntan al mismo commit `04bdeca00532d3b98328e35740fae91b9314bb1e`. El commit se titula “release: SmoothRec 1.0.0 beta”, aunque los assets publicados anuncian códigos 29, 28 y 26. Los APKs reales se distinguen por los hashes anteriores; el tag por sí solo no identifica el binario.
2. Los tags `v18`, `v19` y `v21` apuntan al mismo commit `4477ce82c9a25b967d643eecb298d6d0233c315c`. `v19` anuncia código 21, al igual que `v21`.
3. El commit local/remoto `a9f7c8f` contiene cambios de OTA y versionCode 30; el tag `v30` apunta a este commit. En GitHub existe además una release **retirada** `retirada-v30`, publicada el 2026-12-12, cuyo título la identifica como variante Liquid Glass de 1.1.1; sus notas reportan cierres al iniciar en algunos dispositivos. Su APK package `com.smoothrec.app` tiene código 30 y certificado diferente de la versión estable. `retirada-v30-diag` también está retirada y se describe como gemelo de diagnóstico, no como app de producción.
4. La release prerelease `test-restore-base` describe otro APK de prueba con package `com.smoothrec.app.restoretest`, no actualizable sobre el package de producción.
5. No se confirmó release estable para los códigos 22–25 ni 27. No se inventan entradas para rellenar esos huecos.

### Riesgo de OTA del código 30

El actualizador requiere que `downloadedCode > installedCode`, y Android requiere firma compatible para actualizar conservando datos. Una futura release code30 podría actualizar la estable code29, pero **no sería ofrecida por el OTA a quien tenga instalada la variante retirada code30**: el código no sería mayor y la firma tampoco coincide. Este conflicto debe resolverse antes de anunciar que code30 puede actualizar todas las instalaciones. No se cambió el actualizador ni se publicó nada.

## Sistema OTA observado

- No se encontró un manifiesto JSON local. `UpdateManager` consulta exclusivamente `https://api.github.com/repos/buildgradlekts/SmoothRec/releases/latest`.
- La respuesta verificada fue `v1.1.1-gaming`; la release anuncia código 29 y contiene el APK real enlazado arriba.
- El nombre de versión que presenta la app viene del `tag_name`; el código se obtiene de declaraciones explícitas, como `versionCode: 30`, en notas/asset/tag.
- Si no hay releases/asset instalable, el actualizador no ofrece una nueva APK. Excluye borradores/prereleases, exige URL HTTPS, hash, paquete correcto, Android compatible, código superior y firma igual a la instalada.
- Para preparar la futura release: solo cuando haya pasado validación, tag `1.1.2-CR7PR0MAX`, notas `versionCode: 30`, un APK real firmado con el certificado oficial y hash publicado por GitHub. Este informe no ejecuta esos pasos.

## Compatibilidad y alcance

El proyecto declara minSdk 23, targetSdk/compileSdk 35, Java 17 y Kotlin 2.0.21. En el checkout las herramientas son Gradle 8.11.1 y AGP 8.11.0; difieren de la base solicitada originalmente (Gradle 8.9 / AGP 8.7.3). No se modificaron versiones de herramientas, dependencias, firma, OTA ni subsistemas de grabación durante esta fase.

Las referencias de compilación a beta que permanecen en documentación de 2026-12-02 son registros históricos, no enlaces de producción. No se han eliminado esos informes.

## Pruebas y limitaciones

- Hashes oficiales v29, v28, beta v26 y variante retirada v30 contrastados contra el `digest` de GitHub.
- Huellas de certificados calculadas desde APKs descargados; compatibilidad confirmada entre los archivos v29/v28/v26.
- Enlaces de releases y assets incluidos en la vista README comprobados en GitHub. No se publicó la vista en GitHub Pages.
- No se intentó compilar en esta fase; la compilación anterior seguía bloqueada por falta de resolución DNS de `dl.google.com` al descargar AGP.
- No hay `adb`; no se validó instalación real ni se verificó el APK candidato (no existe).
- Se añadió una vista HTML/CSS estática responsive, sin JavaScript, dependencias o imágenes. El proyecto no configura GitHub Pages.
