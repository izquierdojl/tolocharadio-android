# Contrato visual de UI: Diseño visual y usabilidad (0068)

Contrato de presentación que la implementación debe cumplir en todas las pantallas
alcanzadas. «MUST» = verificable en la revisión visual y en las pruebas de UI existentes
actualizadas. Los valores concretos de tokens viven en
[data-model.md](../data-model.md) y [research.md](../research.md).

## 1. Tokens obligatorios

- Tipografía: solo los 11 estilos de la escala común (D1); prohibido texto con estilos
  fuera de la escala en las pantallas alcanzadas.
- Espaciado: solo la escala `4/8/12/16/24/32` para márgenes, rellenos y separaciones de
  las pantallas alcanzadas; excepciones documentadas en el plan (alturas del panel `0061`,
  tamaños de icono/control).
- Superficie: toda tarjeta, fila, bloque de ajustes/estadísticas y hoja usa fondo, borde y
  radio del tema en claro y en oscuro; prohibidos colores literales fuera del tema en lo
  alcanzado (incluidos los gráficos, que pasan a los tonos del tema).
- Marca: paleta verde-bosque/ocre y emblema de sierra; sin color dinámico del sistema.

## 2. Cabeceras y estructura por pantalla

| Pantalla | Contrato |
|---|---|
| Explorar, Favoritas, Historial, Mis emisoras | Título + subtítulo existentes + acciones de sección, escala común |
| Inicio podcast, Descubrir, Suscripciones, Cola, Listas, Favoritos podcast | La misma estructura adaptada (título, subtítulo cuando describa, acciones) |
| Ficha de programa (show) | Cabecera título/subtítulo y bloques con la superficie común |
| Inicio pública | Emblema + propuesta de valor breve + acción principal destacada |
| Servidor (alta/edición) | Marca y contexto, ayudas por campo, error junto al campo; mismo flujo |
| Configuración | Secciones agrupadas con título y descripción; cada opción con etiqueta y valor/estado; sin fila «Gráficas» (FR-028) |
| Menú lateral desplegable | Temporizador, Servidores, Gráficas y Configuración, en ese orden; «Gráficas» inmediatamente antes de «Configuración» (FR-028) |
| Servidores | Activo distinguible sin depender solo del color |
| Estadísticas (radio y podcast) | Bloques con superficie común; leyendas/etiquetas legibles en ambos temas |
| Descargas | Filas con superficie/progreso según el patrón común |

## 3. Imagen y placeholder

- Tarjeta 16:9: imagen recortada para llenar el marco (sin deformar); sin imagen, emblema
  de reserva centrado.
- Fila, ficha y reproductores: imagen **entera sin recortar** (`Fit`) sobre el fondo
  reservado del tema; sin imagen válida, el mismo emblema de reserva.
- Mientras carga, el hueco reserva su tamaño final y la imagen entra con fundido (~200 ms).
- Emisoras: una sola vía de imagen (emblema si falta favicon o es personalizada); el icono
  genérico de radio como respaldo de lista desaparece.

## 4. Componentes y controles

- **Tarjetas/filas**: superficie y borde comunes también en lista (hoy planas); la emisora
  en reproducción se reconoce en tarjeta y fila con insignia no basada solo en el color;
  el botón de reproducir se comporta como en `0061` (reproduce/alterna sin abrir ficha).
- **Fila de directorio/ranking de podcast** (FR-027, revisión 2026-12-13): la suscripción
  es solo un icono circular (~24 dp) centrado en vertical a la derecha, sin pastilla ni
  texto visible, con área táctil ≥48 dp; título y metadatos ocupan casi todo el ancho entre
  la portada y el icono (la línea de actividad no se parte en líneas extra por la acción).
  Círculo con «＋» = pendiente de suscribir; círculo relleno con «✓» en tono de marca = ya
  suscrito (distinguibles por el glifo y el relleno, no solo por el color). Mismo comportamiento de
  alternancia al pulsar; nombre accesible completo con el programa («Suscribirse a …» /
  «Cancelar suscripción a …») y estado anunciado («Suscrito»/«No suscrito»). Sin línea de
  actividad, el icono sigue visible a la derecha. En la ficha del programa se conserva la
  pastilla con texto «Suscribirse»/«Suscrito», compacta e intrínseca.
- **Chips de filtro y botón de velocidad**: estado seleccionado distinguible sin solo color;
  velocidad como pastilla con el valor actual.
- **Botones de salto**: muestran los segundos configurados (15/30) en el propio botón;
  se conservan intactos los nombres accesibles actuales («Retroceder N segundos»,
  «Avanzar N segundos») que usan las pruebas existentes.
- **Reproductor completo** (hoja inferior casi a altura completa, Q2):
  - Radio: carátula grande con sombra sobre degradado del tema + silueta de sierra sutil,
    insignia «En directo» (punto pulsante) / «Pausado», play/pausa relleno ≥64 dp,
    secundarias con icono + etiqueta breve (detener, silenciar, información).
  - Episodio: portada grande con sombra, metadatos de origen/duración, progreso con
    tiempos, play/pausa relleno ≥64 dp, saltos con segundos visibles, velocidad en
    pastilla, y favorito/lista/detener con área táctil ≥48 dp.
  - Ambos: mensajes y acciones de carga/error/reconexión y Cast sin cambios.
- **Entrada «Gráficas» del menú lateral** (FR-028, revisión 2026-12-18): `NavigationDrawerItem`
  con icono y etiqueta «Gráficas» en una sola línea con elipsis si no cabe (nombre
  accesible completo), área táctil ≥48 dp, situado entre «Servidores» y
  «Configuración»; al pulsarlo cierra el menú y abre las mismas estadísticas de radio o
  podcast del modo activo. La fila «Gráficas» desaparece de Configuración.
- **Panel compacto**: intactos los límites de `0061` (altura, dos líneas, acciones);
  gana confirmación animada de iconos y, en episodio, indicador de salto.

## 5. Movimiento, háptica y accesibilidad

- Al pulsar tarjetas, filas y botones principales: escala visual breve (0.92) sin cambio
  de layout y con el *ripple* habitual.
- Fundidos de estado/imagen y continuidad panel → reproductor (fundido+escala); sin
  rebotes marcados ni entradas escalonadas visibles (Q4).
- **Vuelta atrás entre pantallas** (FR-029, revisión 2027-01-02): fundido breve sin
  desplazamiento —saliente ~150 ms, entrante ~190 ms— tanto con botón atrás como con gesto
  predictivo y botón «Volver» de la pantalla (sin fundido/escala de ventana por defecto del
  predictivo); al avanzar se conserva el fundido con micro-desplazamiento actual.
- `animateItem` al recolocar en listas que permiten reordenar (favoritas, cola,
  suscripciones).
- Háptica breve **solo** en play/pausa y saltos (Q5); resto solo visual.
- Indicador «−N s/+N s» al saltar: visible ~800 ms, no captura clics ni pierde taps.
- Ecualizador animado solo mientras suena; estático con pausa/carga.
- Con reducción de animaciones del sistema: sin micro-desplazamientos, sin bucles
  (ecualizador/punto estáticos) y cambios directos; la información nunca depende solo
  del movimiento ni solo del color.
- Todo control ≥48 dp de área táctil; nombres accesibles completos con fuente al 200 % en
  320 dp (la elisión visual no recorta el nombre accesible).

## 6. Prohibido (frontera de la feature)

Cambiar flujos, rutas, destinos u orden de navegación (única excepción: la entrada
«Gráficas» del menú lateral en la posición fijada por FR-028, sin alterar el orden
relativo del resto); añadir pantallas, permisos, dependencias o módulos; tocar dominio,
datos, red, autenticación o reproducción/Cast; reabrir criterios de `0061`/`0039` (se
conservan y se extienden).
