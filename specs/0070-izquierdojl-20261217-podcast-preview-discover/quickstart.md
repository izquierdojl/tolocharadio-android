# Quickstart: Validación de la previsualización de podcasts desde Descubrir

**Feature**: `0070-izquierdojl-20261217-podcast-preview-discover`
**Referencias**: [spec.md](spec.md), [plan.md](plan.md), [data-model.md](data-model.md),
[contracts/podcast-preview.md](contracts/podcast-preview.md)

## Requisitos previos

- Android SDK/JDK 17 configurados en `local.properties` (ver README).
- Dispositivo/emulador API ≥ 26 para los tests de UI instrumentados y la
  validación manual (`connectedDebugAndroidTest`).
- Para la validación manual con backend real: una instancia TolochaRadio con
  credenciales configuradas en la app y feeds RSS accesibles (caso correcto y
  caso de feed caído/URL inválida).

## Comandos de verificación automática

```bash
./gradlew assembleDebug
./gradlew testDebugUnitTest
./gradlew detekt ktlintCheck lintDebug
./gradlew connectedDebugAndroidTest   # requiere dispositivo/emulador
```

Tests nuevos/actualizados relevantes:
- Unitarios: `PodcastPreviewViewModelTest`, `EpisodePlayerViewModelTest`,
  `PodcastHomeViewModelTest`, `HomeShowViewModelTest`,
  `PodcastSubscriptionsRepoTest`, `EpisodesRepoTest`.
- UI: `DiscoverContentTest`, `TopChartsSectionTest`,
  `PodcastPreviewSheetTest`, `PodcastPreviewFlowTest`.
- Regresión de cola/reproductor: `EpisodeSessionCoordinatorTest`,
  `CurrentEpisodePublisherTest`, `QueueRepoTest`, `PodcastDtosTest`.

## Escenarios de validación funcional

1. **Abrir previsualización desde Descubrir (US1)**
   - En Podcasts → Descubrir, con resultados de búsqueda o ranking de
     populares, tocar una tarjeta o su título.
   - Resultado esperado: se muestra la hoja «Previsualización» con indicador
     de carga y luego portada, título, autor, descripción breve y como máximo
     10 episodios (si el servidor devuelve 20, no aparecen más de 10) con
     fecha, duración y progreso si existe.
   - Tocar el botón/icono de suscripción de la tarjeta: debe ejecutar/alternar
     la suscripción existente y NO abrir la previsualización.

2. **Reproducir desde la previsualización (US2)**
   - Con un podcast no suscrito, pulsar «Reproducir» en un episodio.
   - Resultado esperado: suena con el reproductor de podcasts existente y el
     mini-player lo muestra; en Cola aparece «En reproducción» y, si había un
     episodio anterior no completado, pasa al principio de «A continuación».
   - Pulsar «Pausar» y «Reproducir» sobre la misma fila alterna sin duplicar
     ni reordenar la cola. Ante error de reproducción, la fila muestra
     «Reintentar» y reintenta.
   - La fila no ofrece favorito, cola, listas, descarga ni apertura de ficha;
     tocar la fila fuera del botón no hace nada.
   - Con reproducción en curso, abrir y cerrar la previsualización: el audio
     continúa y la cola mantiene su orden.

3. **Suscribirse desde la previsualización (US3)**
   - Abrir la previsualización de un podcast no suscrito y pulsar
     «Suscribirse».
   - Resultado esperado: pasa a «Suscrito» (deshabilitado) con confirmación
     visible; la tarjeta de Descubrir muestra «Suscrito» y la portada de
     Podcasts refleja la suscripción al volver/recargar.
   - Con la red simulada caída o respuesta de error: se muestra error en la
     hoja y el botón conserva «Suscribirse»; la hoja sigue abierta.
   - Con un podcast ya suscrito: «Suscrito» y no ejecuta ninguna baja.

4. **«Ver todos» y ficha existente (US4)**
   - Pulsar «Ver todos» en la previsualización.
   - Resultado esperado: se cierra la hoja y se abre la ficha existente del
     podcast; con el usuario no suscrito la ficha conserva todas sus acciones
     (suscribirse, reproducir, favorito, cola, descarga, etc.) sin cambios y
     la reproducción en curso no se interrumpe.

5. **Carga, error, reintento y cierre accesible (US5)**
   - Abrir un feed lento: se ve «Cargando podcast…» dentro de la hoja; cerrar
     con el botón/atrás/gesto/toque fuera sigue funcionando.
   - Abrir una URL inválida o feed caído: se ve «No se pudo cargar el podcast»
     con el mensaje en español y las acciones «Reintentar» y «Cerrar»; la
     hoja no se cierra sola. Al reintentar con el feed disponible se muestra
     el contenido.
   - Cerrar por botón («Cerrar previsualización»), gesto/atrás o toque fuera:
     vuelve a Descubrir con la tarjeta de origen visible y el estado de la
     lista conservado; una respuesta tardía no reabre la hoja.
   - Cerrar durante carga/suscripción no deja estados obsoletos ni reabre la
     vista.

## Validación técnica adicional

- Verificar en `git diff` que no se han tocado `PodcastsApi` (salvo lo
  existente), DTOs de red, `SetCurrentEpisodeBody`, `QueueRepo`,
  `PodcastShowScreen`, `PodcastShowViewModel` ni el backend.
- Verificar ausencia de dependencias/módulos nuevos en `app/build.gradle.kts` y
  `gradle/libs.versions.toml`.
- Verificar que los textos visibles y errores están en español y que no se
  registran credenciales ni PII en logs.
