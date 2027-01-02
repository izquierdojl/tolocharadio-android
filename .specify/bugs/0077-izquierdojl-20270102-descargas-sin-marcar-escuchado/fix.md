# Bug Fix: Los episodios descargados no quedan marcados como escuchados

- **Slug**: 0077-izquierdojl-20270102-descargas-sin-marcar-escuchado
- **Fixed**: 2027-01-02
- **Assessment**: ./assessment.md
- **Status**: applied

## Summary

La app lee ahora `200 {"progress": null}` como «sin progreso» y no como un error. Así un
episodio descargado nunca empezado ya no activa la protección de FR-015 y su posición,
tiempo escuchado y finalización llegan al servidor.

## Changes

| File | Change | Notes |
|------|--------|-------|
| `app/src/main/java/com/izquierdojl/tolocharadio/data/remote/api/PodcastsApi.kt` | modified | `PodcastProgressLookup` con `progress` nulo para el `GET` |
| `app/src/main/java/com/izquierdojl/tolocharadio/data/repo/ProgressRepo.kt` | modified | `load` devuelve `Ok(null)`; conserva el caso `404` |
| `app/src/test/java/com/izquierdojl/tolocharadio/data/repo/ProgressRepoTest.kt` | added test | deserialización real de la respuesta |
| `app/src/test/java/com/izquierdojl/tolocharadio/domain/podcasts/EpisodeSessionCoordinatorTest.kt` | added test | finalización de un descargado |

## Tests Added or Updated

- `ProgressRepoTest::load sin progreso guardado en el servidor devuelve null` — fallaba
  antes del arreglo con `JsonDecodingException` en `$.progress`.
- `EpisodeSessionCoordinatorTest::local sin progreso en el servidor informa la finalizacion`
  — fija el envío de `completed = true`. Simula el repositorio, así que ya pasaba antes.
- `ProgressRepoTest::load mapea el progreso` — adaptado al tipo nuevo.

## Local Verification

- `./gradlew testDebugUnitTest detekt ktlintCheck lintDebug assembleDebug` → correcto;
  1284 tests, 0 fallos.
- Manual: no se ha probado en dispositivo.

## Deviations from Assessment

Ninguna.

## Follow-ups

- Probar en el móvil con `/speckit-bug-test`.
- Marcar a mano los episodios escuchados antes del arreglo.
- Abrir otro bug para el progreso sin conexión y la marca en «Descargas».
