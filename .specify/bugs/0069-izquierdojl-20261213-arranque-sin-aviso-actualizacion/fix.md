# Bug Fix: El aviso de versión nueva no aparece al abrir la app

- **Slug**: 0069-izquierdojl-20261213-arranque-sin-aviso-actualizacion
- **Fixed**: 2026-12-13
- **Assessment**: ./assessment.md
- **Status**: applied

## Summary

La comprobación automática ya no vive solo en `MainActivity.onCreate`: se
dispara en `onStart` (arranque en frío y vuelta desde Home u otra app) y corre
en el scope de aplicación, así que una recreación de la Activity no la cancela.
El throttle baja de 24 h a 6 h, la comprobación manual deja de sellar ese plazo
y un fallo manual ya no borra un aviso conocido (el error se muestra solo en
«Acerca de»). Además, el aviso se publica antes de sellar la fecha, para que
una interrupción no consuma el plazo sin banner.

## Changes

| File | Change | Notes |
|------|--------|-------|
| `app/src/main/java/com/izquierdojl/tolocharadio/MainActivity.kt` | modified | Elimina el disparo de `onCreate`; llama a `lanzarComprobacionAutomatica()` en `onStart`. |
| `app/src/main/java/com/izquierdojl/tolocharadio/feature/updates/AppUpdateController.kt` | modified | `checkOnColdStart()` → `checkAutomatic()`; disparador en scope de aplicación; publica `Available` antes de sellar; no comprueba durante descarga/manual; la manual no sella y conserva el aviso; `manualError`; `@Volatile` para el estado compartido; logs de motivo. |
| `app/src/main/java/com/izquierdojl/tolocharadio/domain/updates/UpdateCheckDecider.kt` | modified | Throttle de 24 h → 6 h. |
| `app/src/main/java/com/izquierdojl/tolocharadio/data/local/InstancePrefs.kt` | modified | KDoc: el sello es solo de la comprobación automática; se retira la promesa de normalizar futuros que el decider no aplica. |
| `app/src/main/java/com/izquierdojl/tolocharadio/feature/settings/SettingsViewModel.kt` | modified | Expone `updateManualError`. |
| `app/src/main/java/com/izquierdojl/tolocharadio/feature/settings/SettingsScreen.kt` | modified | Pasa `manualError` a la sección de «Acerca de». |
| `app/src/main/java/com/izquierdojl/tolocharadio/core/ui/components/AppInfoDialog.kt` | modified | Nuevo `ActualizacionSeccionUi.manualError`; el error manual se muestra sin ocultar el aviso. |
| `app/src/test/java/com/izquierdojl/tolocharadio/feature/updates/AppUpdateControllerTest.kt` | updated | 6 tests nuevos/renombrados (ver abajo). |
| `app/src/test/java/com/izquierdojl/tolocharadio/domain/updates/VersionComparisonTest.kt` | modified | Nombre del test del decider actualizado al plazo automático. |
| `specs/0066-.../spec.md` | modified | Clarificación 2026-12-13 y FR-001 revisados. |
| `specs/0066-.../research.md` | modified | D5 (disparadores), D6 (manual no sella) y D9 (6 h). |
| `specs/0066-.../quickstart.md` | modified | Validación manual y casos mínimos alineados. |
| `specs/0066-.../data-model.md` | modified | `lastCheckMs` solo automático; transiciones. |
| `specs/0066-.../contracts/internal-interfaces.md` | modified | Firma de `checkAutomatic`, `lanzarComprobacionAutomatica` y `manualError`. |
| `specs/0066-.../contracts/github-releases-api.md` | modified | Throttle de 6 h en la nota de límite de GitHub. |
| `specs/0066-.../plan.md` | modified | Resumen y chequeo de constitución alineados con el FR-001 revisado. |

## Diff Highlights (optional)

```kotlin
// AppUpdateController: publicar antes de sellar + disparador de aplicación
val disponible = release.tag != descartada && esNueva(release)
_state.value = if (disponible) UpdateUiState.Available(release) else UpdateUiState.Idle
prefs.setLastUpdateCheckMs(ahora)

fun lanzarComprobacionAutomatica() {
    scope.launch { runCatching { checkAutomatic() } }
}
```

```kotlin
// AppUpdateController: la manual ya no sella y conserva el aviso
if (release == null) {
    _manualError.value = MSG_FALLO_CONSULTA
    val conocida = ultimaRelease?.takeIf { esNueva(it) }
    _state.value =
        if (conocida != null) UpdateUiState.Available(conocida, desdeManual = true)
        else UpdateUiState.Error(MSG_FALLO_CONSULTA)
    return
}
```

```kotlin
// MainActivity: cubre frío y primer plano
override fun onStart() {
    super.onStart()
    appUpdateController.lanzarComprobacionAutomatica()
    notificationVm.updateAppState(AppState.FOREGROUND)
}
```

## Tests Added or Updated

- `AppUpdateControllerTest::el disparador de aplicacion publica el aviso` — el lanzador del scope de aplicación ejecuta la comprobación y deja `Available`.
- `AppUpdateControllerTest::cancelar tras publicar el aviso no deja la fecha sellada sin banner` — con `setLastUpdateCheckMs` suspendido, el estado ya es `Available` antes de cancelar.
- `AppUpdateControllerTest::la comprobacion manual no consume el plazo automatico` — manual + automática consultan dos veces y solo la automática sella.
- `AppUpdateControllerTest::comprobacion manual sin red conserva el aviso ya conocido` — el fallo manual mantiene `Available` y expone `manualError`.
- `AppUpdateControllerTest::comprobacion manual correcta limpia el error anterior` — `manualError` vuelve a `null`.
- `AppUpdateControllerTest::la comprobacion automatica no interrumpe una descarga en curso` — no pisa `Downloading`.
- `AppUpdateControllerTest::comprobacion manual encuentra version aunque el throttle este vigente` — ahora verifica que **no** sella la fecha.
- Renombrados `comprobacion automatica sin respuesta...` y `comprobacion automatica con version nueva...`; `VersionComparisonTest::decider respeta preferencia off y plazo automatico`.

## Local Verification

- Commands run: `./gradlew testDebugUnitTest detekt ktlintCheck lintDebug assembleDebug` → **BUILD SUCCESSFUL**.
- Result: 177 suites, **1166 tests, 0 fallos, 0 errores**; `AppUpdateControllerTest` 22 tests.
- Manual checks: no hay dispositivo/emulador conectado (`adb devices` vacío), así que no se pudo validar en dispositivo la vuelta desde Home ni el diálogo de «Acerca de». Queda pendiente en la verificación del bug.

## Deviations from Assessment

- Se aplicó el disparo en primer plano (remediación 1) aunque contradice la
  clarificación del 2026-12-12; se documentó como nueva clarificación del
  2026-12-13 y se actualizó FR-001. El assessment lo marcaba como pregunta
  abierta, pero era la única forma de cubrir el caso real de volver a la app
  con el proceso vivo.
- Se eligió **6 h** dentro del rango 6–12 h propuesto (4 consultas/día como
  máximo, muy por debajo de las 60/h de GitHub).
- Se amplió el alcance a `SettingsViewModel`, `SettingsScreen` y
  `AppInfoDialog` para poder mostrar el error manual sin borrar el banner
  (el assessment lo pedía funcionalmente, pero no listaba esos ficheros).
- No se cambió el comportamiento del decider para sellos futuros: se corrigió
  la documentación de `InstancePrefs`/`data-model` para reflejar que un futuro
  se interpreta como «aún no toca». Un reloj corregido muy hacia atrás sigue
  siendo un riesgo residual (ver follow-ups).
- Se actualizaron también `data-model.md`, `contracts/internal-interfaces.md`,
  `contracts/github-releases-api.md` y `plan.md` (resumen y chequeo de
  constitución) para que no contradigan el nuevo FR-001. `tasks.md` se deja
  como registro histórico de la implementación original.

## Follow-ups

- Verificar en dispositivo/emulador: abrir desde Home (proceso vivo), volver a
  primer plano tras 6 h, «Ahora no» y fallo manual sin red.
- Valorar persistir la última release conocida para rehidratar el banner tras
  muerte del proceso dentro de la ventana de 6 h (alternativa del assessment).
- Acotar los sellos futuros anómalos (reloj corregido hacia atrás) para que no
  bloqueen la comprobación indefinidamente.
- Revisar si «Ahora no» debe seguir oculto durante toda la vida del proceso
  ahora que la comprobación también ocurre al volver a primer plano.
