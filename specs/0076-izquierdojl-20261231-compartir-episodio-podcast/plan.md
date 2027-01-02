# Implementation Plan: Compartir episodios y podcasts

**Branch**: `0076-izquierdojl-20261231-compartir-episodio-podcast` | **Date**: 2026-12-31 (entrega 1), 2027-01-02 (entrega 2) | **Spec**: [spec.md](./spec.md)

> Lo que sigue hasta «Entrega 2» describe la entrega 1, ya implementada. Sus restricciones sobre la URL del servidor y el backend rigen solo el modo solo texto.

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

---

# Entrega 2: enlaces compartidos

## Summary

Si el servidor declara `features.podcastSharing`, «Compartir» abre un diálogo (caducidad, aviso, posición opcional), crea el enlace en el servidor y abre el panel de Android. Configuración gana «Enlaces compartidos». Si no lo declara, sigue el texto de la entrega 1. Los puntos de entrada no cambian: todos pasan por `LocalShare`.

## Technical Context

**Language/Version**: Kotlin, JVM target 17
**Primary Dependencies**: Retrofit, kotlinx.serialization, Compose Material 3, Hilt, Coroutines (sin dependencias nuevas)
**Storage**: ninguno; el enlace y su clave solo en memoria
**Testing**: JUnit, MockK, Turbine, kotlinx-coroutines-test
**Target Platform**: Android, minSdk 26, targetSdk 37
**Project Type**: app móvil, módulo único `app`
**Performance Goals**: el diálogo se abre al instante con la capacidad en caché; máximo 2 s si hay que consultarla
**Constraints**: un enlace por confirmación; mensaje del servidor visible en los errores; requiere servidor con la función
**Scale/Scope**: 3 endpoints, 1 diálogo, 1 pantalla

## Constitution Check

| Principio | Estado | Nota |
|---|---|---|
| I. MVVM + Clean | Cumple | Composición de URL y detección de red privada en `domain`; repositorio en `data`; `ViewModel` sin `Context`. |
| II. Stack | Cumple | Compose M3, Retrofit, Hilt. |
| III. Test-first | Cumple | Tests rojos antes en `domain`, `data` (DTO y errores) y `ViewModel`. |
| IV. Errores | Cumple | Desde 3.3.1, un 403 de función desactivada no es un fallo de credenciales. Errores tipados y registrados, 422 con texto genérico y acceso a la edición del servidor ante fallo de credenciales. |
| V. YAGNI | Cumple | Sin dependencias ni módulos nuevos; sin caché de la lista. |
| Seguridad | Cumple | Sin destinos de red nuevos. El enlace lleva una clave de contenido, no una credencial de la cuenta; no se persiste ni se registra. |

Revisión tras el diseño: sin violaciones. La lista de endpoints de la constitución no incluye los de enlaces; conviene una enmienda PATCH con `/speckit-constitution`, sin bloquear la entrega.

## Project Structure

Rutas bajo `app/src/main/java/com/izquierdojl/tolocharadio/`.

```text
data/remote/api/SharesApi.kt                 # nuevo: crear, listar, retirar
data/remote/dto/ShareDtos.kt                 # nuevo
data/remote/dto/AuthDtos.kt                  # features.podcastSharing
data/repo/SharesRepo.kt                      # nuevo: conserva el mensaje del servidor
data/repo/SystemRepo.kt                      # capacidad `sharing`
core/network/ApiResult.kt                    # variante que conserva el mensaje
di/NetworkModule.kt                          # provee SharesApi y la base efectiva
domain/podcasts/ShareLink.kt                 # nuevo: URL, texto, red privada
domain/podcasts/EpisodeSessionCoordinator.kt # posición del episodio cargado
feature/podcasts/share/ShareViewModel.kt     # decide modo y crea el enlace
feature/podcasts/share/ShareProvider.kt      # abre el panel
feature/podcasts/share/ShareLinkDialog.kt    # nuevo
feature/podcasts/share/ShareErrorLogger.kt   # nuevo: registro de errores de enlaces
feature/settings/SharedLinksScreen.kt        # nuevo
feature/settings/SharedLinksViewModel.kt     # nuevo
feature/settings/SettingsScreen.kt           # entrada «Enlaces compartidos»
feature/settings/SettingsViewModel.kt        # capacidad `sharing`
core/ui/navigation/Routes.kt, TolochaNavGraph.kt
```

Tests espejo en `app/src/test/`.

**Structure Decision**: se amplía `ShareViewModel` y `ShareProvider`; no se crea un segundo mecanismo de compartir.

## Complexity Tracking

Sin violaciones.
