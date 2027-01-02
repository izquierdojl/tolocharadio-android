# Data Model: Diseño visual y usabilidad (0068)

Esta feature **no introduce entidades persistentes ni cambios de datos**: no hay cambios
en Room, DataStore, DTOs ni en el contrato con el servidor (FR-021). Lo siguiente describe
los conceptos presentacionales que gobiernan el diseño, con sus valores y transiciones.

Los identificadores `Entidad.campo` de la columna «Campo canónico» son la referencia que
las tareas deben citar como `` `data-model.md` Entidad.campo `` para cubrir cada campo
restringido (verificado en el análisis de la feature).

## Sistema visual (tokens)

Definido una sola vez en el tema y consumido por todas las pantallas; no se persiste.

| Campo canónico | Valores | Dónde vive |
|---|---|---|
| `SistemaVisual.tipografía` | 11 estilos con peso/tamaño/interlineado fijos (D1 de research.md) | `core/ui/theme/Theme.kt` |
| `SistemaVisual.espaciado` | `micro 4 · small 8 · medium 12 · large 16 · xl 24 · xxl 32` (dp) | `core/ui/theme/TolochaSpacing.kt` (nuevo) |
| `SistemaVisual.formas` | Escala actual del tema (8/12/12/16/24), sin cambios | `Theme.kt` |
| `SistemaVisual.superficies` | `cardContainer`, `cardBorder`, `cardPlaceholder`, `playerContainer`, `playerBorder`, `chromeDivider`, indicadores de navegación — existentes de `0061` | `core/ui/theme/TolochaColors.kt` |
| `SistemaVisual.movimiento` | Navegación ≤200 ms; fundidos ~200 ms; escala al pulsar 0.92 sin rebote; indicador de salto ~800 ms; prohibido superar ~250 ms salvo la expansión propia de hojas; vuelta atrás (pop y predictivo) fundido breve sin desplazamiento, salida ~150 ms y entrada ~190 ms (FR-029) | Piezas comunes en `core/ui/components/` y transiciones del `NavHost` |
| `SistemaVisual.háptica` | Breve y solo en play/pausa y saltos (Q5) | Controles de reproducción |
| `SistemaVisual.reduccionMovimiento` | Derivado de la escala de animación del sistema; leído una vez por composición | Ayudante componible de UI (D6) |

Reglas de validez: contraste AA en ambos temas (SC-002), área táctil mínima 48 dp en todo
control (incluidas las secundarias del episodio, hoy en 44 dp), estados nunca solo por color.

## Pantalla / sección

Cada superficie navegable comparte los atributos siguientes; el inventario completo y su
comprobación están en [contracts/ui-visual-contract.md](contracts/ui-visual-contract.md).

- `Pantalla.cabecera`: título (escala común) + subtítulo descriptivo breve + acciones de la
  sección a la derecha. Obligatoria en secciones de contenido; adaptada en inicio pública
  y formulario de servidor.
- `Pantalla.estructura`: márgenes desde la escala de espaciado; agrupación en secciones con
  título + descripción breve en gestión (ajustes, estadísticas).
- `EstadoInterfaz.transiciones` (sin persistencia):
  `cargando → contenido | vacío | error`; `vacío/error → cargando` al reintentar.
  El estado `cargando` de listas reserva el espacio del contenido final (sin saltos).
- `Pantalla.acciones`: sin cambios de destino; cambian presentación, jerarquía y confirmación.
- `MenuLateral.entradaGraficas` (FR-028, revisión 2026-12-18): en el menú lateral
  desplegable de Material, entrada «Gráficas» inmediatamente anterior a «Configuración»
  (orden visible: Temporizador → Servidores → Gráficas → Configuración), con icono,
  etiqueta en una sola línea con elipsis si no cabe (nombre accesible completo) y área
  táctil ≥48 dp; al pulsarla cierra el menú y abre la pantalla de
  estadísticas del modo activo (`Routes.statsRoute(podcastMode)`) con la misma
  información, filtros, estados y acciones que ofrecía la fila retirada de Configuración.
  La fila «Gráficas» de Configuración deja de existir; el resto de entradas del menú
  conserva su orden y destino.
- `FilaPodcast.accionSuscripcion` (FR-027, revisión 2026-12-13): en la fila de
  directorio/ranking, icono solo circular (~24 dp, área táctil ≥48 dp) centrado en
  vertical a la derecha, sin pastilla ni texto visible; círculo con «＋» = pendiente,
  círculo relleno con «✓» en tono de marca = suscrito (distinguibles sin solo color). Sin texto visible en la fila, el
  nombre accesible lleva la acción completa con el programa («Suscribirse a …» / «Cancelar
  suscripción a …») y el estado anunciado. Sin línea de actividad, el icono sigue visible a
  la derecha. En la ficha del programa, la misma acción conserva su pastilla con texto
  («Suscribirse»/«Suscrito»), compacta e intrínseca.

## Estado de reproducción (existente, sin cambios de significado)

El ya modelado por el reproductor (`Idle/Cargando/Reconectando/Sonando/Pausado/Error`,
más Cast) sigue gobernando panel compacto, reproductor completo e indicadores. La mejora
solo añade presentaciones derivadas, sin nuevos estados de dominio:

- `EstadoReproducción.indicadorSonando`: icono de ecualización animado solo en `Sonando`;
  estático en el resto (FR-026).
- `EstadoReproducción.insigniaDirecto`: insignia «En directo» del reproductor de radio,
  punto pulsante solo en `Sonando`; «Pausado» estática en pausa.
- `EstadoReproducción.indicadorSalto`: indicador efímero «−N s/+N s», estado local de UI,
  nace al saltar y muere solo (~800 ms); no altera la posición ni el estado del reproductor,
  no captura clics y no pierde pulsaciones rápidas consecutivas.

## Relaciones

- `Sistema visual` → aplicado por todas las pantallas y por los componentes
  comunes (cabeceras, tarjetas/filas, estados, reproductores).
- `EstadoInterfaz.transiciones` → determina la variante visible de cada pantalla según FR-007.
- `Estado de reproducción` → determina panel, reproductor completo e indicadores
  (sin cambios respecto a `0061`, FR-013).
