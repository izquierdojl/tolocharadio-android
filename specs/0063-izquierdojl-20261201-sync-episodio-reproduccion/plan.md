# Implementation Plan: episodio en reproducción sincronizado

**Branch**: `0063-izquierdojl-20261201-sync-episodio-reproduccion` | **Date**: 2026-12-01 | **Spec**: [spec.md](./spec.md)

**Input**: Feature specification from `/specs/0063-izquierdojl-20261201-sync-episodio-reproduccion/spec.md`

## Summary

Consumir el «episodio en reproducción» del servidor 0.45.0: restaurarlo en pausa,
mantener al día un reproductor parado, publicarlo al reproducir, informar progreso
solo con cambios, separar cerrar de parar, avanzar con la cola del servidor y
rehacer la vista de cola. La orquestación pasa del `ViewModel` a un coordinador
singleton y el controlador gana el estado «cargado en pausa sin fuente»
([research.md](./research.md)).

## Technical Context

**Language/Version**: Kotlin (JVM target 17), Android `minSdk` 26, `targetSdk` 37

**Primary Dependencies**: Compose Material 3, Media3, Hilt, Retrofit + kotlinx.serialization, Coroutines/Flow. Ninguna nueva.

**Storage**: N/A (estado en memoria y servidor; sin migraciones)

**Testing**: JUnit4, kotlinx-coroutines-test, Turbine, MockK; Compose UI test para la vista de cola

**Target Platform**: Android 8+

**Project Type**: mobile-app (módulo único `app`)

**Performance Goals**: episodio restaurado visible en < 3 s con red; sondeo de 30 s solo en primer plano sin audio

**Constraints**: player confinado a Main; sin PII en logs; compatibilidad con servidores < 0.45.0

**Scale/Scope**: un episodio actual por usuario; cola <= 200

## Constitution Check

*GATE: evaluado antes de Phase 0 y revisado tras Phase 1.*

| Principio | Cumplimiento |
|---|---|
| I. MVVM + Clean | Reglas en `domain` (política, sesión, coordinador); `ViewModel` sin `Context`; puertos para no depender de `feature` ni invertir capas desde `data`. ✅ |
| II. Stack | Compose M3 y Media3; sin dependencias nuevas; autenticación por servidor intacta. ✅ |
| III. Test-First | Test en rojo antes de cada pieza de `domain`/`data`/`ViewModel`, un caso por regla. ✅ |
| IV. Streaming robusto | Nuevo estado sellado `Cued`; fallos de sincronización silenciosos pero registrados sin PII; reintentos acotados al ticker. ✅ |
| V. YAGNI | Sin push, sin `previous`, sin persistencia; se elimina código muerto de la cola. ✅ |

Notas: el controlador ya vive en `domain` con dependencias de Media3 (deuda
preexistente, no se amplía: las piezas nuevas son Kotlin puro). Los `catch` que
ignoran errores de sincronización se limitan a `ApiResult.Err`.

## Project Structure

### Documentation (this feature)

```text
specs/0063-izquierdojl-20261201-sync-episodio-reproduccion/
├── spec.md · plan.md · research.md · data-model.md · quickstart.md
├── contracts/current-episode.md
├── checklists/requirements.md
└── tasks.md
```

### Source Code (repository root)

```text
app/src/main/java/com/izquierdojl/tolocharadio/
├── data/remote/{api/PodcastsApi.kt, dto/PodcastDtos.kt}
├── data/repo/{QueueRepo.kt, ProgressRepo.kt, servers/ServerRepository.kt}
├── domain/podcasts/
│   ├── CurrentEpisodeSyncPolicy.kt      (nuevo, puro)
│   ├── ListenSession.kt                 (nuevo, puro)
│   ├── EpisodeWriteQueue.kt             (nuevo)
│   ├── CurrentEpisodePublisher.kt       (nuevo)
│   ├── CurrentEpisodeSynchronizer.kt    (nuevo)
│   ├── EpisodeSessionCoordinator.kt     (nuevo)
│   ├── RadioOccupancy.kt                (nuevo, puerto)
│   ├── EpisodePlaybackController.kt     (Cued y eventos externos)
│   └── QueueOrder.kt · QueueBadge.kt · EpisodePlaybackUseCases.kt
├── domain/servers/ActiveAccountListener.kt (nuevo, puerto)
├── di/EpisodeSessionModule.kt           (nuevo, bindings)
├── feature/player/{PlayerViewModel,RadioPlaybackService,ActiveStationHolder,HeadsetControlsController}.kt
├── feature/podcasts/{EpisodePlayerViewModel,EpisodeActionsViewModel}.kt
├── feature/podcasts/queue/{QueueViewModel,QueueScreen,QueueNowPlayingCard,QueueBadgeViewModel}.kt
└── core/ui/navigation/TolochaNavGraph.kt

app/src/test/java/...        (espejo de lo anterior)
app/src/androidTest/java/.../feature/podcasts/queue/QueueScreenTest.kt
```

**Structure Decision**: módulo único, feature `podcasts` existente.

## Complexity Tracking

Sin violaciones que justificar.
