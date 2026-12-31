# Research: compartir episodios y podcasts

## Origen del enlace
- **Decisión**: `PodcastSummary.link`, filtrado.
- **Motivo**: decisión de producto (opción A). El servidor lo devuelve en sus resúmenes de programa (`toSummary`) y puede ser nulo.
- **Descartado**: ficha en la instancia propia (revela el servidor y exige cuenta); página pública nueva (cambia el backend); `feedUrl` (puede llevar claves).

## Programa desconocido o incompleto
- En favoritos, cola o listas el programa puede ser `null`; desde descargas el reproductor recibe un resumen mínimo (`feedUrl` vacío, sin `link`).
- **Decisión**: en ese caso usar la suscripción en memoria y, si no está, `EpisodesRepo.detail(podcastId)` con límite de 2 s. Si falla, compartir con lo que haya.
- **Descartado**: compartir solo el título (no identifica el programa); consultar siempre (espera innecesaria).

## Filtro del enlace
- **Decisión**: aceptar solo http/https con host, sin usuario en la URL, distinto de `feedUrl` y con host distinto del servidor activo.
- **Límite conocido**: no se detecta una clave incluida en la ruta o consulta de la web que publique el propio programa.

## Mecanismo de interfaz
- **Decisión**: `LocalShare` + `ShareViewModel`, igual que `LocalAddToList`.
- **Descartado**: pasar callbacks por todas las pantallas; ampliar `EpisodeActionsViewModel`, que ya acumula responsabilidades.

## Ubicación en la ficha de episodio
- **Decisión**: icono junto al título.
- **Motivo**: la fila de acciones tiene hasta 9 botones de 38 dp; otro no cabría en 360 dp de ancho.

## Lugares sin botón
Cola, descargas y filas de la vista previa no tienen menú ni ficha. Un episodio de cola o descargas se puede compartir desde el reproductor al reproducirlo.
