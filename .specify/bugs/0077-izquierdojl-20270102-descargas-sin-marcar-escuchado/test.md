# Bug Verification: Los episodios descargados no quedan marcados como escuchados

- **Slug**: 0077-izquierdojl-20270102-descargas-sin-marcar-escuchado
- **Tested**: 2027-01-02
- **Assessment**: ./assessment.md
- **Fix**: ./fix.md
- **Result**: partial

## Summary

La causa (la app no leía `{"progress": null}`) está corregida y cubierta por un test, sin
regresiones en los checks ejecutados. La reproducción en un dispositivo no se ha hecho.

## Checks Performed

| Check | Command / Action | Result | Notes |
|-------|------------------|--------|-------|
| Reproduction (post-fix) | descargar, escuchar entero y recargar | not-run | `adb devices` sin dispositivos |
| New / updated tests | `testDebugUnitTest --rerun-tasks` | pass | `ProgressRepoTest` 10/10, `EpisodeSessionCoordinatorTest` 46/46 |
| Regression suite | `testDebugUnitTest --rerun-tasks` | pass | 1284 tests, 0 fallos, 0 omitidos |
| Lint / type-check | `detekt ktlintCheck lintDebug` | pass | |
| Build | `assembleDebug` | pass | |
| Instrumented tests | `connectedDebugAndroidTest` | not-run | sin dispositivo |

## Output Excerpts

Antes del arreglo (registrado durante `/speckit-bug-fix`):

```
load sin progreso guardado en el servidor devuelve null
expected:<Ok(value=null)> but was:<Err(error=Unknown(message=Unexpected JSON token at offset 12 ...
```

Después: los comandos de la tabla terminan con código 0.

## Residual Risks

- El flujo completo (descarga, reproducción y envío al servidor real) no está probado.
- La respuesta `{"progress": null}` se ha tomado del código del servidor, no de una
  petición al servidor desplegado.
- Fuera de este arreglo: progreso sin conexión, marca en «Descargas» y recarga de listas.
  Por lo último, una lista puede tardar en mostrar la marca hasta recargarla.

## Recommendation

Mantener abierto hasta probar en el móvil: descargar un episodio no empezado, escucharlo
entero, recargar la ficha o mirar la web y comprobar que aparece reproducido.

## Cierre

2027-01-02: el usuario decide cerrar el bug y validarlo con el uso real de la APK
publicada. El resultado sigue siendo `partial`. Si vuelve a fallar, informará para
reabrirlo.
