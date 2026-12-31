# Implementation Plan: Compartir episodios y podcasts

**Branch**: `0076-izquierdojl-20261231-compartir-episodio-podcast` | **Date**: 2026-12-31 | **Spec**: [spec.md](./spec.md)

## Summary

Añadir «Compartir» a episodios y podcasts con el panel de Android (`ACTION_SEND`, texto). El enlace es la web
pública del programa (`PodcastSummary.link`, ya presente en el contrato). La composición del texto es lógica pura
de dominio; la interfaz la invoca mediante un `CompositionLocal`, como ya hace «Añadir a lista».

## Technical Context

**Language/Version**: Kotlin, JVM target 17
**Primary Dependencies**: Compose Material 3, Hilt, Coroutines (sin dependencias nuevas)
**Storage**: N/A
**Testing**: JUnit, MockK, Turbine, kotlinx-coroutines-test
**Target Platform**: Android, minSdk 26, targetSdk 37
**Project Type**: app móvil, módulo único `app`
**Performance Goals**: panel inmediato con datos en memoria; como máximo 2 s si hay que consultar el programa
**Constraints**: sin credenciales, URL del servidor ni `feedUrl` en el texto; sin cambios de backend
**Scale/Scope**: 5 puntos de entrada de interfaz y una función de texto

## Constitution Check

| Principio | Estado | Nota |
|---|---|---|
| I. MVVM + Clean | Cumple | Texto y resolución en `domain`; `ViewModel` sin `Context`; el `Intent` se lanza desde Compose. |
| II. Stack | Cumple | Compose, Hilt, corrutinas y `Flow`. |
| III. Test-first | Cumple | Tests rojos antes de implementar en `domain` y `ViewModel`. |
| IV. Errores | Cumple | Si la consulta falla se comparte sin enlace; la cancelación no se traga. |
| V. YAGNI | Cumple | Sin dependencias, módulos ni endpoints nuevos. |
| Seguridad | Cumple | No añade destinos de red; la única petición va a la instancia configurada. |

Revisión tras el diseño: sin violaciones.

## Project Structure

```text
specs/0076-.../
├── plan.md, research.md, data-model.md, quickstart.md
└── contracts/share-content.md

app/src/main/java/com/izquierdojl/tolocharadio/
├── domain/podcasts/ShareContent.kt                 # nuevo: texto y filtro de enlace
├── domain/podcasts/ResolveSharePodcastUseCase.kt   # nuevo
├── feature/podcasts/share/ShareViewModel.kt        # nuevo
├── feature/podcasts/share/ShareProvider.kt         # nuevo: provee LocalShare y abre el panel
├── core/ui/components/ShareLocal.kt                # nuevo: LocalShare
├── core/ui/components/ShareTarget.kt               # nuevo: qué se comparte
├── core/ui/components/EpisodeActionsSheet.kt       # fila «Compartir», contenido desplazable
├── feature/podcasts/sheet/EpisodeSheet.kt          # icono junto al título
├── feature/podcasts/player/EpisodeFullPlayerSheet.kt
├── feature/podcasts/show/PodcastShowScreen.kt      # cabecera
└── feature/podcasts/preview/PodcastPreviewSheet.kt # junto a «Suscribirse»

app/src/test/java/com/izquierdojl/tolocharadio/
├── domain/podcasts/ShareContentTest.kt
├── domain/podcasts/ResolveSharePodcastUseCaseTest.kt
└── feature/podcasts/share/ShareViewModelTest.kt
```

`EpisodeActionProviders` (en `ShareProvider.kt`) agrupa en la raíz `ShareProvider` y `AddToListProvider`.

**Structure Decision**: módulo único, organizado por feature.

## Complexity Tracking

Sin violaciones.
