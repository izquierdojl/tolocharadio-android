# Bug Assessment: Los episodios descargados no quedan marcados como escuchados

- **Slug**: 0077-izquierdojl-20270102-descargas-sin-marcar-escuchado
- **Created**: 2027-01-02
- **Source**: pasted text
- **Verdict**: valid
- **Severity**: high

## Report (verbatim or summarized)

> Si un episodio ha sido descargado, no se marca como reproducido, revisa y afecta a algo
> más de sincronización con el servicio.

Aclaraciones del usuario: ayer escuchó uno descargado, entero y con conexión, y no quedó
marcado. Usa las descargas para ahorrar datos.

## Symptom

Un episodio descargado, sin progreso previo, se escucha entero con conexión y no queda
marcado como reproducido. El servidor no recibe posición, tiempo escuchado ni
finalización.

## Reproduction

1. Descargar un episodio que nunca se haya empezado.
2. Reproducirlo hasta el final con buena conexión.
3. Recargar la lista: sigue pendiente.

Comprobado con un test temporal: `ProgressRepo.load` ante `200 {"progress":null}` devuelve
`Err(Unknown: Expected start of the object '{', but had 'n' ... at path: $.progress)`.
No se ha ejecutado el flujo completo en un dispositivo.

## Suspected Code Paths

Rutas bajo `app/src/main/java/com/izquierdojl/tolocharadio/`.

- `data/remote/api/PodcastsApi.kt`: `PodcastProgressWrapper(val progress: PodcastProgressValue)`
  no admite `null`.
- `data/repo/ProgressRepo.kt`, `load`: solo trata el `404` como «sin progreso».
- Servidor (`apps/api/src/routes/podcasts.ts`, `GET .../progress`): responde
  `200 {"progress": null}` si no hay progreso.
- `domain/podcasts/EpisodeSessionCoordinator.kt`, `startFromList`:
  `positionUnknown = local && lookup is Err && episode.progress == null` deja
  `reports = false` y no se envía nada, tampoco `completed = true`.

## Root Cause Hypothesis

La app no sabe leer la respuesta «sin progreso» del servidor y la toma por un error. En
streaming no tiene efecto, porque `local` es falso y se informa igual. En un descargado
activa la protección de FR-015 (spec 0064) y silencia toda la sesión de escucha. Afecta a
cualquier descargado sin progreso previo, desde «Descargas» o desde cualquier lista.

Confianza: **alta**.

## Efectos en la sincronización

En esas escuchas no llega al servidor la posición, el tiempo escuchado (estadísticas) ni
la finalización. El final natural sí quita el episodio de la cola por otra vía
(`queue.remove`).

## Proposed Remediation

**Preferred**: permitir `progress` nulo en la respuesta del `GET` y devolver `Ok(null)`.
Usar un tipo propio para el `GET`, porque `PUT` y `POST` siempre devuelven objeto.
Conservar el caso `404`. FR-015 no cambia: sigue protegiendo los fallos reales.

**Alternatives**:
- Que el servidor responda `404`: obliga a cambiar servidor y web, y no arregla
  instalaciones ya desplegadas contra versiones antiguas del servidor.

**Files likely to change**:
- `data/remote/api/PodcastsApi.kt`
- `data/repo/ProgressRepo.kt`
- `app/src/test/java/com/izquierdojl/tolocharadio/data/repo/ProgressRepoTest.kt`

**Tests to add or update**:
- `load` con el JSON `{"progress":null}`, deserializado con `TolochaJson`, devuelve
  `Ok(null)`. Los tests actuales simulan la API y solo cubren el `404`.
- Descargado sin progreso previo, con conexión: informa progreso y finalización.

## Risks & Considerations

- Cambio pequeño y sin migraciones.
- Lo ya escuchado no se puede recuperar; hay que marcarlo a mano.

## Otros problemas detectados (fuera de este arreglo)

Vistos en el código, sin reproducir. Conviene tratarlos en otro bug.

- Sin conexión, el progreso no se guarda para enviarlo después: se pierde.
- «Descargas» no muestra si un episodio está escuchado.
- Portada, ficha y favoritos solo recargan por `progressChanged` si están en pantalla;
  pueden mostrar datos antiguos tras escuchar desde «Descargas».

## Open Questions

- Ninguna para el arreglo.
