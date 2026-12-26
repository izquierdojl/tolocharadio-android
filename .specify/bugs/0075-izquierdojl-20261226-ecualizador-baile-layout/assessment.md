# Bug Assessment: el ecualizador de «sonando» hace bailar la pantalla

- **Slug**: 0075-izquierdojl-20261226-ecualizador-baile-layout
- **Created**: 2026-12-26
- **Source**: pasted text
- **Verdict**: valid
- **Severity**: low

## Report (verbatim or summarized)

> En la pantalla de episodios, si se está reproduciendo, sale un icono como de ecualizador, pero hace que baile la pantalla, por alguna actualización dinamica de tamaño o similar, y hace un efecto un poco feo. Solucionalo o utiliza algún recurso que haga que no se mueva

## Symptom

Mientras algo está sonando, el indicador de ecualizador cambia de tamaño de forma continua y arrastra al contenido vecino. Se espera que las barras se animen sin mover nada a su alrededor.

## Reproduction

1. Abrir una lista con filas de emisora (Historial, Favoritos, Mis emisoras o Explorar en modo lista).
2. Reproducir una emisora de la lista.
3. Observar que la fila activa y las que tiene debajo oscilan en bucle.

El reporte habla de la «pantalla de episodios», pero las filas de episodio (`EpisodeRow`, `EpisodeCardUi`) no pintan ningún ecualizador: el único de la app es `EqualizerBars`, dentro de `StationPlaybackBadge`, que solo usan las emisoras.
El usuario confirmó el 2026-12-26 que se refiere a las `EqualizerBars`.

## Suspected Code Paths

- `app/src/main/java/com/izquierdojl/tolocharadio/core/ui/components/StationPlaybackBadge.kt:EqualizerBars()` — cada barra aplica `Modifier.height(5 + 8 * fraction)`, con `fraction` animada en bucle.
- `StationPlaybackBadge.kt:StationPlaybackBadge()` — el contenedor no reserva un tamaño fijo; además cada estado usa un tamaño distinto (12, 13 o 14 dp).
- Usos compactos afectados: `CommonUi.kt` (`StationListItem`), `HistoryScreen.kt`, `FavoritesScreen.kt` y `CustomStationsScreen.kt` (lista y cuadrícula).

## Root Cause Hypothesis

La animación modifica la altura de layout de las barras, no solo su dibujo. El badge compacto mide la barra más alta más 8 dp de relleno, es decir, entre ~16,6 y 21 dp, mientras que la línea del título (`titleSmall`) mide 20 dp. En cada ciclo el badge supera la altura del texto y la fila crece y encoge ~1 dp, lo que desplaza lo que hay debajo. También provoca recomposición y medida en cada fotograma. Confianza: **high**.

## Proposed Remediation

**Preferred**: dibujar las barras en un `Canvas` de tamaño fijo y leer la animación solo en la fase de dibujo. Se reserva el mismo hueco (14 dp) para todos los estados y se ajusta el relleno compacto a 3 dp, de modo que el badge mida 20 dp, igual que la línea del título, y tampoco haya salto al empezar a sonar.

**Alternatives**:
- Icono estático `GraphicEq`: elimina el movimiento, pero pierde el indicador animado de la spec 0068 (FR-026).
- Envolver el `Row` actual en una caja de tamaño fijo: corrige el salto, pero sigue midiendo y recomponiendo en cada fotograma.

**Files likely to change**:
- `app/src/main/java/com/izquierdojl/tolocharadio/core/ui/components/StationPlaybackBadge.kt`
- `app/src/androidTest/java/com/izquierdojl/tolocharadio/core/ui/components/StationPlaybackBadgeTest.kt`

**Tests to add or update**:
- El badge en `Playing` conserva la misma altura a lo largo de un ciclo de animación.
- El badge compacto mide lo mismo en todos los estados visibles.

## Risks & Considerations

- Cambio solo visual; sin efecto en API, datos ni reproducción.
- Se deben conservar la descripción accesible y las barras estáticas con reducción de movimiento.

## Open Questions

Ninguna.
