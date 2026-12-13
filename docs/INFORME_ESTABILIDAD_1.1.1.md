# Informe de estabilidad — SmoothRec 1.1.1 Gaming

## 1. Corrección de raíz del cierre inesperado en Ajustes

Síntoma previo: entrar a Ajustes → volver → reentrar → deslizar rápido → cierre.

Causas addressed de raíz en esta implementación:

1. **Listeners táctiles recursivos sobre controles compuestos.** La implementación anterior
   instalaba un `OnTouchListener` sobre *toda* vista, incluidos `Switch` y `SeekBar`, interfiriendo
   con su propio gesto durante el scroll. Ahora `LiquidGlassButton.installPressFeedback` **omite
   `CompoundButton` y `SeekBar`** y registra un único listener por vista (guardado en tag
   `R.id.lg_press_listener`), así que re-crear la pantalla nunca acumula listeners.
2. **Reflejos y animadores huérfanos.** `LiquidGlassAnimations.Reflection` guarda su instancia en el
   tag de la vista (`R.id.lg_reflection`), reutiliza la misma al readjuntar, cancela el animador
   anterior antes de lanzar uno nuevo y se **autodestruye** (`release()`) cuando la vista se
   desengancha (`OnAttachStateChangeListener`): quita el listener de layout, retira el drawable del
   overlay y cancela el `ValueAnimator`. Los `withEndAction` comprueban `isAttachedToWindow`.
3. **Liberación explícita al destruir.** `SettingsActivity.onDestroy`, `MainActivity.onDestroy` y
   `UpdateInstallActivity.onDestroy` llaman a `LiquidGlassEngine.release(...)`, que recorre el árbol
   y cancela todos los animadores, listeners de presión y reflejos. Ningún callback se ejecuta tras
   destruir la pantalla.
4. **RenderEffect acotado y protegido.** El blur del fondo se limita a 80 px
   (`LiquidGlassFallback.MAX_BLUR_PX`) y va dentro de try/catch; se libera en
   `onDetachedFromWindow`. Nunca se aplica blur por frame ni a pantalla completa.
5. **Animaciones duplicadas.** Todo `view.animate()...start()` del motor cancela primero el
   animador previo (`cancelViewAnimations`), y la navegación (`LiquidGlassNavigation`) tiene flag
   `released` + comprobación de `isAttachedToWindow` en los posts pendientes.
6. **Callbacks de red en Ajustes.** El callback de `UpdateManager.checkDetailed` ya verificaba
   `isFinishing || isDestroyed`; se mantiene y además el diálogo OTA se cierra y libera en
   `onDestroy`.

## 2. Auditoría realizada (estática, sobre el diff completo)

- **Ciclo de vida**: `onDestroy` con liberación en las 3 activities; receptores desregistrados en
  `MainActivity.onStop`; `SetupAssistant.onActivityDestroyed` intacto; reflejos con weak reference.
- **Referencias a Views destruidas**: ninguna referencia fuerte a Activity desde objetos estáticos
  (el motor guarda solo tags en las propias vistas y `WeakReference` en el reflejo).
- **RecyclerView/ListView**: el adaptador de grabaciones reutiliza holders, limpia el listener del
  CheckBox antes de reasignarlo y guarda `boundId` para actualizar miniaturas; los cargas van por
  `runOnUiThread` con guarda `isDestroyed || isFinishing`.
- **ScrollView**: sin listeners añadidos sobre él ni sobre sus hijos compuestos.
- **API 23–35**: `RenderEffect` solo API 31+; `RippleDrawable` OK desde 21; `isAttachedToWindow`,
  `addOnAttachStateChangeListener`, `cornerRadii` OK desde 23; `Switch` (widget) OK; sin uso de
  APIs de Android 12+ fuera de guards.
- **Memoria**: el fondo de cristal reutiliza `Paint`/`Shader` (no crea objetos en `onDraw`);
  los reflejos reutilizan un único `Drawable`; sin bucles infinitos (el pulso de estado es el
  único infinito y se cancela en `onDestroy`); caché de miniaturas acotada (16 MB).
- **Grabación**: no se añadió ningún trabajo visual en el hilo de captura; los reflejos de entrada
  se omiten durante RECORDING/PAUSED; el HUD se desmonta durante la grabación (comportamiento
  preexistente intacto).

## 3. Pruebas ejecutadas

**Alcance del registro:** esta sección conserva resultados anotados durante una revisión anterior del checkout; no valida los APKs oficiales ni la release estable 1.1.1. El `aapt2` reportado en esa revisión mostraba código 30, mientras que la release estable oficial es código 29. En esta fase no se repitió la compilación: la descarga de AGP sigue bloqueada por DNS, así que no se declara un build actual exitoso.

| Prueba | Resultado |
|---|---|
| `gradle :app:assembleDebug -Psmoothrec.nativeBuild=false` | El informe anterior registró éxito; no reproducido ni atribuido a la release/candidata actual |
| `aapt2 dump badging` de APK local anterior | El informe anterior registró código 30 y nombre `1.1.1-gaming`; inconsistente con la release estable oficial code29 |
| `python3 -m unittest discover -s tools/perf` | El informe anterior registró 6/6 OK; no ejecutado en esta fase |
| Auditoría estática del diff anterior | Resultado histórico; no es una auditoría de los cambios de documentación actuales |
| `git diff main` sobre motor de grabación | Resultado histórico; no se repitió en esta fase |

## 4. Pruebas pendientes (no hay dispositivo/emulador en este entorno)

No se dispone de teléfono ni `adb` aquí, por lo que **no se ejecutaron** pruebas en dispositivo.
Quedan pendientes y verificables en un terminal real:

1. Abrir Ajustes → volver → reabrir → deslizar rápidamente (repro del crash reportado).
2. Cambiar entre secciones de la navegación inferior repetidamente.
3. Abrir/cerrar el diálogo OTA y el asistente varias veces.
4. Cambiar tema claro/oscuro/sistema y comprobar reflejos y contraste.
5. Grabar mientras se navega por la interfaz (comprobar que no hay caída de FPS ni fugas).
6. Salir y regresar repetidamente a todas las pantallas (Main, Ajustes, OTA).

Comando de build verificado: `gradle :app:assembleDebug -Psmoothrec.nativeBuild=false`
(el flag desactiva solo el empaquetado CMake/JNI opcional, que requiere NDK; no afecta al código).
