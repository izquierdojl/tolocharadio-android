# Contrato de UI: Listas y Descubrir

## Rutas

| Ruta | Pantalla | Barra inferior |
|------|----------|----------------|
| `podcasts/lists` | Índice «Listas» | destino **Listas** |
| `podcasts/lists/{listId}` | Detalle de lista personalizada | «Listas» seleccionada |
| `podcasts/favorites` | Favoritos (existente) | «Listas» seleccionada |
| `downloads` | Descargas (existente, spec 0064) | «Listas» seleccionada |

Barra de podcast: `Inicio · Descubrir · Suscripciones · Cola · Listas` (icono de lista; ya no hay «Favoritos»). La barra de radio no cambia (clarificación 1).

## Índice «Listas»

- Cabecera de sección + acción «Nueva lista».
- Filas fijas, siempre primero y sin menú de edición: **Favoritos** (contador) y **Descargas** (contador y espacio ocupado).
- Debajo, filas de listas personalizadas: nombre, descripción (1 línea) y «N episodios»; pulsar abre el detalle; menú «⋮»: Editar, Eliminar.
- Estados: cargando, vacío de personalizadas («Crea tu primera lista» + acción), error con reintento, sin conexión (caché, solo lectura, aviso «Puede estar desactualizado»; «Nueva lista» y «⋮» deshabilitados o con aviso de red).
- Etiqueta «Listas» de la barra sin recortar con letra grande y 5 destinos.

## Detalle de lista

- Título, descripción, «N episodios», acciones **Reproducir lista**, Editar, Eliminar (con confirmación).
- Episodios en lista o tarjetas (reutiliza `EpisodeRow`/`EpisodeCard`), con asa de arrastre para ordenar y «Quitar de la lista» (no toca favorito/descarga/cola, FR-013).
- «Reproducir lista» vacía → aviso «La lista no tiene episodios»; cola intacta.
- Conflicto de orden → recarga y aviso.

## Hoja «Añadir a lista»

- Se abre desde `EpisodeActionsSheet`, la ficha del episodio y el reproductor completo.
- Muestra las listas personalizadas con marca en las que contienen el episodio; tocar alterna (sin cerrar); «Nueva lista» crea y añade.
- Sin conexión: se muestra la caché en solo lectura y las acciones avisan de la falta de red.

## Menú de hamburguesa

Sin entrada «Descargas». Contiene temporizador, Servidores y Configuración. Configuración tampoco tiene la fila «Gestionar descargas» (conserva los ajustes de retención): «Listas» es el único acceso.

## Descubrir

`PodcastSearchRow` (búsqueda y ranking) añade, bajo autor/categoría, una línea meta que se omite entera si no hay datos:

```text
📅 Últ. episodio 03 dic 2026 (hace 6 días) · 120 episodios · [~semanal]
[Sin actividad reciente]        # solo si el último episodio supera 1 año; la fecha se destaca
```

Cada dato se omite por separado si falta; nunca se muestra «null» ni huecos.

## Pruebas de UI críticas (instrumentadas)

1. Barra de podcast muestra «Listas» y no «Favoritos»; la de radio sigue con «Favoritos».
2. «Añadir a lista» desde una fila: marca, alterna y crea.
3. «Listas» sin conexión muestra la caché y bloquea las ediciones con aviso.
