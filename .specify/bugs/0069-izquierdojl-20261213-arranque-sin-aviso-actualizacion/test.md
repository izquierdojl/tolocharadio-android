# Bug Verification: El aviso de versión nueva no aparece al abrir la app

- **Slug**: 0069-izquierdojl-20261213-arranque-sin-aviso-actualizacion
- **Tested**: 2026-12-13
- **Assessment**: ./assessment.md
- **Fix**: ./fix.md
- **Result**: partial

## Releases

- **v1.36.1** (2026-12-13): primera build con el fix, publicada al mergear la PR #66.
- **v1.36.2** (2026-12-13): release de prueba con el mismo código, para validar el
  aviso de actualización instalando desde v1.36.1.

## Summary

La verificación automática está en verde: la suite completa (1166 tests) pasa,
incluidos los 22 tests del controlador de actualizaciones y los nuevos casos de
disparo en primer plano, comprobación manual sin sellar, cancelación tras
publicar y fallo manual que conserva el aviso. La reproducción original en
dispositivo no se pudo ejercer (sin dispositivo físico, emulador sin servidor
configurado y build debug sin comprobación por FR-011), así que el fix no se
declara verificado de extremo a extremo.

## Checks Performed

| Check | Command / Action | Result | Notes |
|-------|------------------|--------|-------|
| Reproduction (post-fix) | Abrir la app en dispositivo con servidor configurado y release más nueva | not-run | Sin dispositivo físico; el emulador disponible no tiene servidor/credenciales configurados y la build debug no comprueba (FR-011). |
| New / updated tests | `./gradlew testDebugUnitTest --rerun-tasks` | pass | 177 suites, 1166 tests, 0 fallos; `AppUpdateControllerTest` 22 tests. |
| Regression suite | `./gradlew testDebugUnitTest --rerun-tasks` | pass | Misma ejecución completa; sin regresiones en el resto de suites. |
| Lint / type-check / build | `./gradlew detekt ktlintCheck lintDebug assembleDebug` | pass | `BUILD SUCCESSFUL`; detekt, ktlint, lint y APK debug sin errores. |

## Output Excerpts

```text
> Task :app:testDebugUnitTest
BUILD SUCCESSFUL in 1m 52s
33 actionable tasks: 33 executed

suites=177 tests=1166 failures=0 errors=0 skipped=0
AppUpdateControllerTest: tests="22" skipped="0" failures="0" errors="0"
```

```text
> Task :app:detekt
> Task :app:ktlintCheck
> Task :app:lintDebug
> Task :app:assembleDebug
BUILD SUCCESSFUL in 2m 12s
```

Tests relevantes al bug (todos en verde):

- `AppUpdateControllerTest::el disparador de aplicacion publica el aviso`
- `AppUpdateControllerTest::comprobacion automatica con version nueva avisa y sella la fecha`
- `AppUpdateControllerTest::la comprobacion manual no consume el plazo automatico`
- `AppUpdateControllerTest::cancelar tras publicar el aviso no deja la fecha sellada sin banner`
- `AppUpdateControllerTest::comprobacion manual sin red conserva el aviso ya conocido`
- `AppUpdateControllerTest::la comprobacion automatica no interrumpe una descarga en curso`

## Residual Risks

- La validación en dispositivo queda pendiente: banner al volver desde Home,
  «Ahora no», fallo manual sin red y comportamiento tras matar el proceso
  dentro de la ventana de 6 h.
- La comprobación automática se ejecuta en el scope de aplicación; si el
  proceso muere dentro de las 6 h posteriores a una comprobación, el estado
  `Available` se pierde y no hay consulta hasta que venza el plazo (no se
  persistió la última release conocida).
- El cambio de throttle a 6 h y el disparo en primer plano son una decisión de
  producto que enmienda FR-001 y la clarificación del 2026-12-12; conviene
  confirmarla en la revisión.
- Un sello futuro anómalo (reloj corregido hacia atrás) sigue bloqueando la
  comprobación hasta que el reloj lo alcance; queda como follow-up del fix.

## Recommendation

Hold — la verificación automática es concluyente, pero el síntoma original no
se ha reproducido/verificado en un dispositivo real. Validar en una build
release firmada con un servidor configurado: abrir la app, salir a Home y
volver, y confirmar que aparece el banner; después comprobar que «Comprobar
ahora» ya no silencia el arranque siguiente. Si el banner sigue sin aparecer,
capturar `adb logcat -s Actualizaciones` para leer el motivo (`skip=...`) antes
de reabrir el bug.
