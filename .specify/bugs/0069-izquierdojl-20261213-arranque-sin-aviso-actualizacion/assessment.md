# Bug Assessment: El aviso de versión nueva no aparece al abrir la app

- **Slug**: 0069-izquierdojl-20261213-arranque-sin-aviso-actualizacion
- **Created**: 2026-12-13
- **Source**: texto pegado en el chat (reporte del usuario); sin URL ni traza
- **Verdict**: valid
- **Severity**: medium

## Report (verbatim or summarized)

> Revisa una cosa, al iniciar la apliación nunca informa de nueva versión aunque
> la haya. Si lo hago desde configuración lo hace perfectamente. Igual si lo
> hace pero al cambiar rapido de pantalla lo borra, investiga este tema.

Contexto verificado: la feature es la spec
`specs/0066-izquierdojl-20261212-actualizacion-github-releases/`. En la fecha
del reporte la última release publicada es `v1.36.0` (2026-12-13) y ese mismo
día se publicaron `v1.33.0`–`v1.36.0`, con el asset estable `tolocharadio.apk`
presente (comprobado contra la API de GitHub).

## Symptom

Al abrir la app (con una release más nueva publicada y la preferencia
«Comprobar actualizaciones al abrir la app» activa) no aparece el banner
«Nueva versión X disponible». La comprobación manual desde Configuración →
Acerca de → «Comprobar ahora» sí encuentra y muestra la versión. El usuario
también percibe que, si el aviso llega a aparecer, un cambio rápido de pantalla
lo hace desaparecer.

## Reproduction

1. Tener instalada una build release anterior a la última publicada (por
   ejemplo `v1.35.0` con `v1.36.0` ya publicada) y la preferencia automática
   activa (defecto: `true`).
2. Ir a Home (o a otra app) y volver a abrir TolochaRadio desde el icono con el
   proceso vivo: no hay consulta ni banner. Con `launchMode="singleTask"` la
   Activity existente recibe `onNewIntent`, no `onCreate`, y la comprobación
   automática solo se lanza en `onCreate`.
3. Alternativa: forzar un arranque en frío. Si hubo una comprobación correcta
   en las 24 h anteriores —automática **o manual**— el throttle la descarta y
   tampoco hay banner.
4. Ir a Configuración → Acerca de → «Comprobar ahora»: la versión nueva
   aparece. Esa comprobación manual vuelve a sellar `update_last_check_ms`, de
   modo que el siguiente arranque en frío también queda silencioso 24 h.
5. [NEEDS CLARIFICATION: confirmar en el dispositivo si la preferencia
   automática está activa y si hay etiqueta descartada con «No avisar de esta
   versión» (`update_dismissed_version`); cualquiera de las dos suprime el
   banner de forma legítima y también produce el síntoma.]

## Suspected Code Paths

- `app/src/main/java/com/izquierdojl/tolocharadio/MainActivity.kt:94` y
  `:165-168` — el único disparo automático está en `onCreate`, dentro de
  `lifecycleScope`; `onNewIntent` (`:208-212`) solo atiende notificación y
  acceso directo. Volver a la app con la Activity viva no comprueba nada.
- `app/src/main/java/com/izquierdojl/tolocharadio/feature/updates/AppUpdateController.kt:129-144`
  — `checkOnColdStart()` aplica tres puertas (`isDebug`, preferencia y
  throttle) y sale en silencio sin tocar el estado, que arranca en `Idle` en
  cada proceso nuevo.
- `AppUpdateController.kt:163` — `checkManual()` también llama a
  `prefs.setLastUpdateCheckMs(...)`: una comprobación manual consume el plazo
  automático (decisión de `research.md` D6), por lo que el arranque siguiente
  queda silenciado 24 h.
- `AppUpdateController.kt:134-138` — entre el sellado de la fecha (`:135`) y la
  publicación de `Available` (`:138`) hay dos suspensiones
  (`setLastUpdateCheckMs` y `dismissedUpdateVersion.first()`). Si el
  `lifecycleScope` se cancela en esa ventana (rotación o muerte de la
  Activity), la fecha queda sellada y el banner no llega a publicarse.
- `AppUpdateController.kt:154-160` — `checkManual()` pasa por `CheckingManual`
  y, si falla la red, deja `Error`. `UpdateBannerHost`
  (`UpdateBanner.kt:44-46`) solo pinta `Available`, así que un fallo manual
  transitorio borra un aviso ya conocido y no vuelve hasta otra comprobación.
- `app/src/main/java/com/izquierdojl/tolocharadio/data/local/InstancePrefs.kt:239-248`
  — preferencia automática (defecto `true`), sello de la última comprobación y
  etiqueta descartada. `:247-248` normaliza valores negativos pero no futuros,
  pese a que su KDoc y `data-model.md:28` dicen que un futuro se lee como `0`.
- `app/src/main/java/com/izquierdojl/tolocharadio/domain/updates/UpdateCheckDecider.kt:19-28`
  — ventana **móvil** de 24 h (`INTERVALO_MS`), no «una vez al día natural»; un
  sello futuro (reloj corregido hacia atrás) bloquea hasta que el reloj lo
  alcance.
- `app/src/main/java/com/izquierdojl/tolocharadio/core/ui/navigation/TolochaNavGraph.kt:139,260-275`
  — el banner vive en el `bottomBar` si `chromeVisible` y se difiere con
  full-player/Cast; la navegación normal no modifica el estado singleton.
- `app/src/main/java/com/izquierdojl/tolocharadio/feature/updates/UpdateBanner.kt:42-46`
  — visibilidad derivada de `Available` + `dismissedTag` + `diferido`; las
  acciones «Ahora no» / «No avisar» están en `:77-83`.

## Root Cause Hypothesis

**Confianza alta** en que el disparo automático no cubre el flujo real del
usuario; **confianza media** en cuál de las puertas concretas predomina en su
dispositivo.

1. El disparo vive solo en `MainActivity.onCreate`. Android reutiliza la
   Activity y el proceso al volver desde Home o desde otra app: `onCreate` no
   se ejecuta y `onNewIntent` no comprueba nada. Como el estado del aviso es
   solo memoria (`AppUpdateController._state`), cada proceso nuevo arranca en
   `Idle` y sin consulta no hay banner. La clarificación del 2026-12-12
   («solo arranque en frío») es, por tanto, la causa principal de que «abrir la
   app» casi nunca compruebe.
2. Aun con arranque en frío, el throttle móvil de 24 h —sellado también por la
   comprobación manual (`:163`) y por cualquier automática previa— descarta la
   consulta. En el bucle de verificación del usuario (abrir → no aviso →
   comprobar a mano → funciona → reiniciar) la comprobación manual sella el
   plazo y garantiza que el arranque siguiente tampoco avise. Con releases
   varias veces al día, esperar 24 h hace que el aviso casi nunca coincida con
   la release recién publicada.
3. «Lo borra al cambiar rápido de pantalla» no se explica por la navegación: el
   estado es un singleton y `TolochaNavGraph` no lo modifica. Las causas
   plausibles son (a) recreación o muerte del proceso con pérdida del estado en
   memoria más throttle activo, (b) un `checkManual()` fallido que sustituye
   `Available` por `Error`, o (c) cancelación del `lifecycleScope` entre el
   sellado y la publicación. Hace falta reproducirlo con logs; con la evidencia
   actual no se puede afirmar una única causa.

## Proposed Remediation

**Preferred**:

1. Disparar la comprobación automática también al volver a primer plano
   (`ON_START`/`ON_RESUME`, p. ej. `LifecycleEventEffect` en el shell o
   `onStart` de `MainActivity`), dejando el throttle como única puerta. Esto
   exige enmendar FR-001 y la clarificación del 2026-12-12, que hoy dicen «solo
   arranque en frío».
2. **No sellar** el plazo automático desde `checkManual()` (clave separada o
   sellar solo en la comprobación automática). La comprobación manual es una
   acción explícita del usuario y no debe consumir el cupo diario; así el
   arranque siguiente vuelve a consultar. Requiere ajustar `research.md` D6 y
   el test `comprobacion manual encuentra version aunque el throttle este
   vigente` (`AppUpdateControllerTest.kt:270-282`).
3. Acortar el throttle (por ejemplo 6–12 h) o pasarlo a **día natural**: el
   propósito de FR-001 («como mucho una vez al día») se mantiene, pero el aviso
   deja de quedarse desfasado 24 h cuando se publican varias releases al día.
4. Ejecutar la comprobación en el **scope de aplicación** (o, como mínimo,
   publicar `Available` antes de sellar la fecha y leer las tres preferencias
   en una sola pasada) para que una cancelación de Activity no selle sin
   publicar.
5. En `checkManual()`, si falla la red y ya hay una `ultimaRelease` conocida,
   **conservar/restaurar `Available`** y mostrar el error solo en «Acerca de»;
   un fallo transitorio no debe borrar el banner.
6. Añadir un log de diagnóstico sin PII en las salidas tempranas
   (`op=coldStartCheck skip=debug|pref|throttle`) para confirmar en el
   dispositivo qué puerta está actuando.

**Alternatives**:

- Persistir la última release conocida (etiqueta, versión, tamaño, URL y
  digest) y reconstruir el banner en cada arranque sin consultar. Trade-off:
  más estado persistido y datos que pueden quedar obsoletos, pero el aviso es
  inmediato incluso sin red.
- Quitar el throttle y confiar en el límite de GitHub (60 req/h sin token) más
  una guarda en memoria. Trade-off: más peticiones y ruido de red, pero cumple
  la expectativa «siempre al abrir».

**Files likely to change**:

- `app/src/main/java/com/izquierdojl/tolocharadio/MainActivity.kt`
- `app/src/main/java/com/izquierdojl/tolocharadio/feature/updates/AppUpdateController.kt`
- `app/src/main/java/com/izquierdojl/tolocharadio/data/local/InstancePrefs.kt`
- `app/src/main/java/com/izquierdojl/tolocharadio/domain/updates/UpdateCheckDecider.kt`
- `specs/0066-izquierdojl-20261212-actualizacion-github-releases/spec.md`,
  `research.md` y `quickstart.md` (si se enmienda el disparo o el plazo)

**Tests to add or update**:

- La comprobación manual no consume el plazo automático y el siguiente
  `checkOnColdStart()` vuelve a consultar.
- Una cancelación entre el sellado y la publicación no deja la fecha sellada
  (fake de `InstancePrefs` que suspende en `setLastUpdateCheckMs`).
- Un `checkManual()` sin red conserva/restaura `Available` si ya había release.
- `UpdateCheckDecider`: límites del nuevo intervalo y sello futuro corrupto.
- (Si se adopta el disparo en primer plano) prueba de instrumentación o de
  coordinador extraído que verifique la llamada en `ON_START`.
- Prueba de que el banner sigue visible tras navegar entre destinos del shell,
  para descartar definitivamente el «borrado» por cambio de pantalla.

## Risks & Considerations

- Cambia un comportamiento acordado el 2026-12-12 (FR-001); hay que enmendar
  spec, research y quickstart, no solo el código.
- Más consultas a GitHub: el límite sin token es 60/h; un throttle corto sigue
  siendo holgado, pero «cada resume» sin throttle no lo sería.
- Persistir la release puede mostrar datos obsoletos si no se revalida con
  `esNueva`; nunca anunciar una versión igual o menor que la instalada.
- El banner vive en el `bottomBar`; mantener el diferido con full-player/Cast y
  no tapar mini-player ni barra de navegación.
- La consulta a GitHub debe seguir **sin** `Authorization` (constitución y
  FR de la 0066); no reutilizar el cliente autenticado.
- El fix no debe tocar credenciales, logs con PII ni el flujo de descarga.

## Open Questions

- [NEEDS CLARIFICATION: ¿se acepta comprobar al volver a primer plano con el
  proceso vivo, o se mantiene «solo arranque en frío»? Es la decisión que más
  cambia el resultado percibido.]
- [NEEDS CLARIFICATION: ¿cada cuánto puede consultarse GitHub? ¿24 h, día
  natural, 1 h? Con varias releases al día, 24 h móviles explican el «nunca».]
- [NEEDS CLARIFICATION: en el dispositivo afectado, ¿la preferencia automática
  está activa y no se pulsó «No avisar de esta versión»? Sin ese dato no se
  puede descartar una supresión legítima.]
- [NEEDS CLARIFICATION: el «borrado» al cambiar de pantalla, ¿ocurre sin matar
  el proceso? Si es así, reproducir con `adb logcat -s Actualizaciones` y
  anotar si el estado pasa por `CheckingManual`/`Error` o si el proceso se
  recrea.]
