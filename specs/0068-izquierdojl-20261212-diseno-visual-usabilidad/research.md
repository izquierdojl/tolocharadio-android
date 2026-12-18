# Research: Diseño visual y usabilidad (0068)

Decisiones de la Fase 0 (planificación). Todas reutilizan la base ya presente en el
proyecto (Compose BOM 2026.05.00, Material 3, Coil 2.6.0); ninguna añade dependencias.
Las APIs marcadas con «verificar al implementar» se contrastan compilando contra la
versión fijada en `gradle/libs.versions.toml` antes de dar la tarea por buena; si alguna
no compila, se aplica el fallback indicado sin cambiar el comportamiento visible.

## D1 — Escala tipográfica completa en el tema

- **Decision**: Definir explícitamente en `core/ui/theme/Theme.kt` los 11 estilos que las
  pantallas usan hoy (inventario: `headlineMedium`, `headlineSmall`, `titleLarge`,
  `titleMedium`, `titleSmall`, `bodyLarge`, `bodyMedium`, `bodySmall`, `labelLarge`,
  `labelMedium`, `labelSmall`), conservando los 5 valores ya afinados a la web y fijando
  los 6 restantes con la misma voz (titulares `SemiBold`, cuerpo `Normal`, etiquetas
  `Medium` salvo `labelSmall` de chips ya existente). Valores: headlineMedium 28/36,
  headlineSmall 24/32 con tracking −0.01, bodyLarge 16/24, bodyMedium 14/20, labelLarge
  14/20 `Medium`, labelMedium 12/16 `Medium`. Fuente: la del sistema, como hasta ahora.
- **Rationale**: Hoy solo hay 5 estilos definidos y el resto cae a los valores genéricos
  de la librería, que no comparten ni pesos ni tamaños con la identidad (hallazgo A1).
  Completar la escala en el tema corrige todas las pantallas de golpe sin tocar textos.
- **Alternatives considered**: (a) Dejar los estilos no definidos con los valores por
  defecto de la librería — rechazado: es justo la incoherencia actual. (b) Fuente
  personalizada para titulares — rechazado: la clarificación histórica del proyecto ya
  eligió la fuente del sistema y añadir una fuente es peso y deuda sin necesidad.

## D2 — Escala de espaciado como tokens propios

- **Decision**: Nuevo objeto `TolochaSpacing` en `core/ui/theme/` con la escala única
  `micro=4, small=8, medium=12, large=16, xl=24, xxl=32` (dp), y migración de los
  `padding`/separaciones de las pantallas alcanzadas a esos tokens. Los tamaños de
  controles/iconos y las alturas fijadas por `0061` no son espaciado y no migran.
- **Rationale**: Material 3 no trae escala de espaciado; el proyecto ya sigue el patrón
  de tokens semánticos propios (`TolochaColors`) para superficies. Valores fuera de
  escala hoy (2, 3, 6) se absorben en el token más próximo al migrar cada pantalla.
- **Alternatives considered**: (a) Constantes dispersas por pantalla — rechazado, es el
  problema A2. (b) Librería de diseño externa — rechazado por FR-022/constitución V.

## D3 — Superficie también en filas y bloques, no solo en tarjetas

- **Decision**: Extender el patrón ya aplicado a `StationCard` (fondo `cardContainer`,
  borde `cardBorder`, radio del tema) a las filas de lista (`StationListItem`, filas de
  podcast/episodio y filas propias de favoritas/historial/mis emisoras) mediante un
  modificador común de superficie en `core/ui/components/`, y agrupar ajustes/estadísticas
  en bloques con esa misma superficie. Sin tokens nuevos: se reutilizan los de `0061`.
- **Rationale**: Es el hallazgo A3/A8; el patrón existe y está probado en tarjetas, solo
  falta aplicarlo con un único punto de definición para que no diverja.
- **Alternatives considered**: (a) Componente de fila totalmente nuevo que sustituya a
  `ListItem` — rechazado: más superficie de regresión semántica y de pruebas que beneficio;
  se mantiene `ListItem` dentro de la superficie. (b) Dejar filas planas — rechazado por A3.

## D4 — Imágenes: fundido global de Coil y presentación híbrida (clarificación C)

- **Decision**: (1) Fundido de entrada global configurando el cargador de imágenes de la
  app en `TolochaApp.onCreate` con la vía de Coil 2.6.0 fijada (`Coil.setImageLoader` con
  `crossfade(200)`, antes de la primera carga; verificado contra el jar de la versión
  fijada al implementar — `SingletonImageLoader` no existe en 2.6). (2) Presentación híbrida:
  carátula de tarjeta 16:9 mantiene recorte para llenar el marco (paridad `0061`/web);
  fila, ficha y reproductores muestran la imagen entera sin recortar (`Fit`) sobre el fondo
  reservado `cardPlaceholder`, con el emblema como placeholder/error único a través de
  `StationArtwork` (que pasa a ser la única vía de imagen de emisora, eliminando el icono
  de radio de respaldo que hoy usa la lista).
- **Rationale**: El fundido global es un solo punto de configuración frente a 15 llamadas;
  Coil ya es dependencia actual, no se añade ninguna. El híbrido es lo aprobado en la
  clarificación (logos reconocibles de cerca, cuadrícula con presencia).
- **Alternatives considered**: (a) Fundido por petición en cada `AsyncImage` — viable como
  fallback, pero dispersa la decisión y es fácil que una pantalla nueva lo olvide.
  (b) `SubcomposeAsyncImage` con placeholder compuesto en cada sitio — rechazado: más
  código por pantalla que el beneficio frente a `error/fallback` + fondo reservado actual.

## D5 — Movimiento: componentes reutilizables, sin elemento compartido real

- **Decision**: (1) Apertura mini-player → reproductor completo: fundido+escala breve de
  carátula/título y aparición del contenido (continuidad percibida, cláusula de repliegue
  de FR-025), NO elemento compartido real: este exige envolver panel y hoja en un mismo
  registro de transiciones compartidas, y hoy viven en ramas distintas del shell
  (panel en el `Scaffold`, hoja de radio dentro del propio panel y la de episodio en el
  grafo), reestructurar eso es riesgo sin ganancia visible sobre el fundido+escala.
  (2) Pieza común de «escala al pulsar» (`Modifier` con `graphicsLayer` + fuente de
  interacción, muelle sin rebote perceptible: escala 0.92) para play/pausa, saltos,
  favorito y play de tarjeta; el tamaño de layout no cambia. (3) `animateItem()` de la
  librería de listas al reordenar en cola y suscripciones (favoritas ya lo usa; misma API
  presente). (4) Navegación: fundido + micro-desplazamiento vertical de ~8 dp en 200 ms
  dentro de la envolvente de `0061`. (5) Iconos de estado (play/pausa, volumen,
  favorito, velocidad, cargar/error) con fundido en todas las superficies, extendiendo
  el `Crossfade` que hoy solo tiene el panel de radio.
- **Rationale**: Todo son APIs de la base de animación ya en el BOM; el repo ya usa
  `animateItem` y `Crossfade`, se trata de aplicarlos con un criterio único (FR-005).
  Escala por `graphicsLayer` no provoca re-layout ni tirones de scroll.
- **Alternatives considered**: (a) Elemento compartido real tarjeta/panel → ficha/player —
  rechazado por coste/riesgo descrito en (1) y porque la hoja ya anima su entrada.
  (b) Librería de animación/gestos — rechazado por FR-022. (c) Animaciones con rebote
  marcado — rechazado por clarificación Q4 (tono sutil).

## D6 — Reducción de animaciones del sistema, hoy inexistente en el código

- **Decision**: Crear el mecanismo que falta (la spec `0061` lo suponía pero no se
  implementó; hoy no hay lectura alguna en el código): un ayudante componible en la
  capa de UI que lee la escala de duración de animaciones del sistema
  (`Settings.Global.ANIMATOR_DURATION_SCALE`) una vez por composición y expone
  «reducir movimiento». Con él activo: navegación sin micro-desplazamiento (fundido
  instantáneo/corte), ecualizador y punto pulsante estáticos, y escalas/fundidos
  sustituidos por el cambio directo. Las hojas conservan su animación propia del sistema.
- **Rationale**: Sin lectura alguna, FR-005/SC-009 serían inverificables. La lectura es
  de solo lectura, sin permisos, y se centraliza en un sitio consumido por navegación,
  insignia y reproductor (tres consumidores reales, cumple YAGNI).
- **Alternatives considered**: (a) Fiarlo a que la plataforma escale las animaciones —
  rechazado: no se aplica a duraciones `tween` fijadas en código. (b) Ajuste propio en
  la app — rechazado: duplica una preferencia del sistema y crea otra opción que mantener.

## D7 — Háptica breve acotada reutilizando el mecanismo actual

- **Decision**: Vibración de confirmación solo al pulsar play/pausa y saltos ±15/30 s
  (clarificación Q5), con el tipo semántico de confirmación de la librería de UI
  (`Confirm` si compila contra la versión fijada; en su defecto `TextHandleMove`, que ya
  es el que usan los arrastres del repo y por tanto está verificado en este proyecto).
  Sin permisos: la háptica de UI no los requiere y respeta el ajuste del sistema.
- **Rationale**: Es el mismo mecanismo ya presente en 4 ficheros de arrastre; acotarlo a
  las acciones «a ciegas» del reproductor cumple FR-024 sin molestar en el resto.
- **Alternatives considered**: (a) `LongPress` (usado en arrastres) para botones —
  rechazado como primera opción por ser un efecto pensado para pulsación mantenida;
  queda como segundo repliegue si `Confirm` no estuviera. (b) Vibrador directo del
  sistema — rechazado: permiso y despliegue innecesarios frente a la API de UI.

## D8 — Indicador de ecualización y de salto efímero (solo UI)

- **Decision**: (1) Ecualizador: 3 barritas animadas con transición infinita de la base
  de animación (sin temporizadores propios), solo en estado «sonando», dentro de la
  insignia existente y en el panel compacto; estático o ausente con reducción de movimiento
  (D6). Es un único elemento animando a la vez (la reproducción activa), coste despreciable.
  (2) Indicador «−N s/+N s»: estado local de UI en cada reproductor (mini y completo)
  que se muestra al saltar y se oculta solo tras ~800 ms reiniciando el temporizador en
  pulsaciones repetidas; el elemento no captura clics, así que los taps rápidos no se
  pierden. No toca el ViewModel ni la posición real: la barra/progreso ya refleja el salto.
- **Rationale**: Ambos son estados puramente visuales locales; no introducen temporizadores
  en segundo plano ni trabajo en `domain`/`data` (nada que cubrir con tests unitarios
  obligatorios; se prueban como flujo crítico de UI del reproductor).
- **Alternatives considered**: (a) Snackbar para el salto — rechazado: compite con el
  panel y llega tarde. (b) Ecualizador con lienzo y reloj propio — rechazado frente a la
  transición infinita declarativa, más simple y pausable con D6.

## D9 — Reproductor completo como hoja protagonista y suerte de las acciones secundarias

- **Decision**: Radio: hoja casi a altura completa abierta sin estado parcialmente
  expandido (`skipPartiallyExpanded=true`, igual que la hoja de episodio hoy) con carátula
  grande centrada con sombra suave (elevación ~8 dp, sombra declarativa de la base de UI),
  fondo degradado con los tonos del tema y la silueta de sierra existente a baja opacidad
  (≤0.20; se reutiliza `MountainWall` con el tema ya
  resuelto y se elimina su sobrecarga que leía el tema del sistema, código muerto según la
  constitución), insignia «En directo» con punto pulsante, y «plataforma» de controles
  (play relleno ≥64 dp + secundarias con icono y etiqueta breve en pastillas). Episodio:
  portada con sombra, plataforma de controles con play ≥64 dp, segundos visibles en los
  botones de salto manteniendo **exactamente** los `contentDescription` actuales (los tests
  de UI existentes buscan «Retroceder 5 segundos», etc.), velocidad en pastilla y
  secundarias a 48 dp mínimo (hoy 44).
- **Rationale**: Es la opción A de la clarificación Q2 ejecutada con piezas existentes;
  la hoja ya anima y apila la ficha de emisora en radio sin tocar navegación.
- **Alternatives considered**: (a) Pantalla completa/ruta nueva — rechazado en clarificación
  y por riesgo de navegación. (b) Fondo con color dominante extraído de la portada —
  rechazado: librería/algoritmo nuevo y coste por imagen para un degradado que el tema ya
  resuelve. (c) Mantener las secundarias solo-icono de 44 dp — rechazado: viola FR-004.

## D10 — Textos: tono común sin migración masiva a recursos

- **Decision**: Las pantallas alcanzadas ajustan sus textos visibles al tono común y los
  nuevos (ayudas de campos, insignias, etiquetas de secundarias) se escriben siguiendo el
  estilo local de cada pantalla (el repo mezcla literales y recursos). No se migra la app
  entera a recursos de texto en esta feature.
- **Rationale**: Una migración masiva sería otro cambio (y otro riesgo de regresión) que
  no pide el usuario; FR-008 solo exige tono único en lo alcanzado. Centralizar textos es
  una limpieza separable si algún día se aborda.
- **Alternatives considered**: Migración total a `strings.xml` — rechazado por alcance:
  convertiría una mejora visual en un refactorizado de 180 literales con pruebas nuevas.

## D11 — Gráficas como entrada del menú lateral (revisión FR-028, 2026-12-18)

- **Decision**: Trasladar el acceso a gráficas/estadísticas de la fila «Gráficas» de
  Configuración a `TolochaDrawerContent`: añadir un parámetro `onStats: () -> Unit` y un
  `NavigationDrawerItem` con etiqueta `menu_stats` («Gráficas») e icono
  `Icons.Filled.BarChart` de `material-icons-extended` (ya presente), ubicado entre
  «Servidores» y «Configuración». `TolochaNavGraph` lo conecta con `closeMenu()` y el
  mismo `Routes.statsRoute(podcastMode)` que usaba Configuración; la fila de Configuración
  y su callback `onStats` se eliminan. Se actualizan los KDocs afectados.
- **Rationale**: FR-028 pide el mismo destino, información y comportamiento con un único
  cambio de punto de entrada. Reutiliza rutas, pantallas, estados y el patrón visual del
  menú lateral existente; no añade dependencias, ViewModels ni lógica de dominio.
- **Alternatives considered**: (a) Mantener la fila en Configuración además del menú —
  rechazado: el usuario pidió quitarla de allí y duplicaría accesos. (b) Crear una ruta o
  pantalla nueva de estadísticas — rechazado: ya existen `STATS` y `PODCAST_STATS` con el
  mismo contenido y el modo activo. (c) Gestionar la navegación dentro de un ViewModel —
  rechazado: la navegación es responsabilidad de la capa UI/NavGraph y FR-021 prohíbe
  cambios de lógica innecesarios.
