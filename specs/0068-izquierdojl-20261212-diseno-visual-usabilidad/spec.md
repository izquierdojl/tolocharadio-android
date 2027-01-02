# Feature Specification: Diseño visual y usabilidad

**Feature Branch**: `0068-izquierdojl-20261212-diseno-visual-usabilidad` (creada desde
`main` en el checkout principal; el trabajo previo en worktree detached se trasladó a esta
rama a petición del usuario cuando quedó como único proceso en curso)

**Created**: 2026-12-12

**Status**: Done (2026-12-12; todo verificado + ajustes post-release del tono y de bordes/espaciado de las superficies de contenido como en la cola, revisados en emulador). Revisión 2026-12-13: la acción «Suscribirse»/«Suscrito» de las filas de directorio y ranking se reorganiza (FR-027) — cerrada (T047–T049, icono de círculo «＋»/«✓», verificada manualmente en emulador por el usuario). Revisión 2026-12-18: las gráficas y estadísticas salen de Configuración y pasan al menú lateral desplegable, como entrada inmediatamente anterior a Configuración (FR-028) — cerrada (T052–T055; gates y tests en verde, verificación manual en emulador por el usuario). Revisión 2027-01-02: al volver atrás, el fundido de ventana resulta brusco y debe ser más sutil (FR-029) — pendiente de implementar

**Input**: User description: "Analiza en profundidad el código del poryecto, y propn mejoras
estéticas visuales, de usabilidad, y de look and feel que hagan más atractivo y más
agradable el uso de la aplicación, a la vez que profesional. No debes romper la lógica ni
crear dependencias innecesarias que creen deuda técnica. Consulta la documentación y los
recursos que consideres oportuno."

## Clarifications

### Session 2026-12-12

- Q: ¿El rediseño visual debe limitarse a la escala tipográfica, los colores y los espaciados manteniendo la distribución actual de cada pantalla, o puede también reorganizar elementos dentro de pantallas concretas como la de inicio y los reproductores, sin cambiar los flujos ni la navegación? → A: B — Sistema visual más ajustes locales de distribución en las pantallas que la auditoría señala (inicio, reproductores, filas y gestión), sin cambiar flujos ni navegación; un rediseño libre de layouts queda fuera de alcance.
- Q: ¿El reproductor completo debe seguir abriéndose como hoja inferior sobre la aplicación, como hoy, o debe pasar a ocupar la pantalla completa sustituyendo temporalmente el contenido? (FR-011) → A: A — Mantener la hoja inferior en radio y episodio, llevándola casi a altura completa con el contenido protagonista; no se crea pantalla ni ruta nueva de reproductor.
- Q: ¿Las imágenes de emisoras y programas deben mostrarse enteras sin recortar, aunque quede fondo vacío del tema alrededor, o se pueden seguir recortando para llenar su marco, como ocurre hoy en las tarjetas? (FR-016) → A: C — Híbrido: imagen entera sin recortar en fila, ficha y reproductores; recorte 16:9 solo en la carátula de la tarjeta.
- Q: ¿Las animaciones deben ser discretas y profesionales, casi imperceptibles salvo el fundido de estados, o más expresivas, con rebotes y entradas escalonadas bien visibles al abrir pantallas y al pulsar controles? (FR-005) → A: A — Sutil y profesional: micro-escalas al pulsar, fundidos de estado e imagen y continuidad al reproducir; entradas escalonadas mínimas, sin rebotes marcados.
- Q: ¿Los controles de reproducción deben vibrar brevemente al pulsarlos para confirmar la acción sin mirar la pantalla, o basta solo la confirmación visual? (FR-024) → A: A — Vibración breve solo en play/pausa y saltos ±15/30 s; el resto de controles solo con confirmación visual.

### Session 2026-12-13

- Q: En las filas de directorio y de ranking de podcast, la acción «Suscribirse»/«Suscrito» ocupa el hueco derecho a casi toda la altura de la fila, con el texto pequeño y robando ancho al título y a los metadatos (que se parten en líneas extra): ¿debe mantenerse a la derecha centrada en vertical, pasar a una línea propia bajo los metadatos o reducirse a un icono sin texto? (FR-027) → A: Línea propia bajo los metadatos de actividad, alineada a la derecha y en pastilla compacta (sin estirarse a la altura de la fila); el título y los metadatos recuperan todo el ancho entre la portada y el borde. «Suscribirse» conserva protagonismo como acción pendiente y «Suscrito» se atenúa como estado ya logrado (con marca), sin depender solo del color. *(Decisión sustituida el mismo día tras revisar el emulador; véase la pregunta siguiente.)*
- Q: Revisada en el emulador la fila con la pastilla, esta sigue ocupando mucha pantalla: ¿puede sustituirse el texto por un icono o dibujo que ocupe menos en las filas? (FR-027) → A: Sí — en las filas de directorio/ranking, icono solo (~24 dp) centrado en vertical a la derecha, con zona táctil de 48 dp; círculo con «＋» = pendiente de suscribir, círculo relleno con «✓» en tono de marca = ya suscrito, distinguibles por el glifo y el relleno, no solo por el color. El nombre accesible conserva el verbo completo con el programa («Suscribirse a …» / «Cancelar suscripción a …») para compensar la pérdida de texto visible. En la ficha del programa se conserva la pastilla con texto, donde hay espacio y es el momento de decidir. *(Una primera implementación con campana se descartó al revisarla en el emulador: se leía como alarma/notificaciones, no como suscripción.)*

### Session 2026-12-18

- Q: Las gráficas y estadísticas están actualmente en Configuración (fila «Gráficas»): ¿dónde deben quedar y qué alcance tiene el cambio? → A: Quitarlas de Configuración y trasladarlas al menú principal Material (el lateral desplegable), como entrada inmediatamente anterior a «Configuración» (después de «Servidores»); debe abrir exactamente la misma información de estadísticas (radio y podcast según el modo activo) conservando el resto de entradas y su orden.

### Session 2027-01-02

- Q: Al volver atrás, hay un efecto como de desvanecimiento de ventana que queda un poco brusco: ¿debe suavizarse solo la vuelta atrás o también el avance entre pantallas? (FR-029) → A: Solo la vuelta atrás — al avanzar el fundido con micro-desplazamiento actual es correcto; al volver, fundido suave sin desplazamiento vertical perceptible y con la pantalla saliente desapareciendo antes que la entrante, para que no se note el doble translúcido ni la deriva de la ventana. *(Ajustado el mismo día tras revisar el emulador: retirada solo la deriva, el fundido cruzado seguía percibiendo igual con botón atrás y con gesto; el efecto molesto es el fundido en sí, así que primero pasó a corte inmediato; probado en emulador resultó demasiado brusco, y el criterio definitivo es un fundido breve sin desplazamiento (salida ~150 ms, entrada ~190 ms), también en el gesto predictivo —véase FR-029—.)*

## Auditoría previa (hallazgos que motivan esta spec)

La identidad visual ya existe (paleta verde-bosque/ocre, emblema de sierra, modo oscuro
por defecto, tarjetas y mini-player pulidos en las specs `0061` y `0039`, ambas cerradas).
Lo que falta no es una identidad nueva, sino **aplicarla de forma completa y uniforme**:
la auditoría del código actual encuentra una base sólida con remates inconsistentes.

| # | Hallazgo verificado en el código | Consecuencia visible |
|---|-------------------------------|----------------------|
| A1 | La escala tipográfica del tema solo redefine 5 estilos (títulos y texto pequeño); el resto de estilos usados en pantallas (cabeceras grandes, cuerpo mediano/grande, etiquetas medianas) cae a los valores genéricos del sistema. En la UI conviven al menos 11 estilos tipográficos distintos. | Titulares y cuerpos de unas pantallas se ven "de serie" junto a otros afinados a mano; la jerarquía cambia según la pantalla. |
| A2 | No hay escala de espaciado única: cientos de valores sueltos en las pantallas (predomina 16, pero aparecen 24, 32, 12, 6… sin criterio de tokens) y radios de esquina ad hoc pese a que el tema ya define una escala de formas. | Márgenes y ritmos verticales varían por pantalla; el conjunto se percibe artesanal. |
| A3 | Los tokens semánticos propios de superficie/borde solo se usan en tarjetas, panel y navegación (spec `0061`). El resto de pantallas usa colores de rol genéricos sin la separación tarjeta/panel/chrome. | Filas de lista radio se ven planas frente a las tarjetas; ajustes, servidor y estadísticas no comparten la misma profundidad visual. |
| A4 | El arte de la emisora sin favicon se resuelve de tres formas distintas (emblema grande centrado en tarjeta, miniatura circular en lista, icono genérico de radio en otra lista) y el favicon con imagen se recorta para llenar la tarjeta 16:9. | Placeholder inconsistente y logos recortados; la cuadrícula parece un collage. |
| A5 | El reproductor completo es una hoja sobria donde play y detener miden lo mismo y la carátula es pequeña (48), muy por debajo del protagonismo del mini-player ya pulido. | Al abrir el player no hay sensación de "pieza principal"; cuesta encontrar la acción primaria. |
| A6 | La primera impresión es mínima: la pantalla de inicio pública apenas tiene título, una frase y un botón (sin emblema ni identidad), y el formulario de servidor (primera pantalla real sin configurar) no muestra marca ni contexto. El componente decorativo de silueta de montañas existe pero no lo usa nadie. | La app se presenta pobre al abrirla por primera vez; se desperdicia el activo de marca ya creado. |
| A7 | Los estados de carga, vacío y error están resueltos pantalla a pantalla (spinner centrado con márgenes propios, mensajes sueltos), aunque existen componentes comunes de vacío/error adoptados solo en parte de las pantallas. Faltan en inicio, formulario de servidor, ajustes y ficha de programa. | Saltos de layout al cargar y mensajes con tono y estructura distintos. |
| A8 | Radio y podcast comparten estructura pero no acabado: las filas de podcast son listas planas sin superficie, las de radio en lista tampoco, y solo las tarjetas tienen borde/elevación. Los gráficos de estadísticas usan colores literales propios fuera del tema. | Dos mitades de la app con distinto nivel de pulido; riesgo de divergencia claro/oscuro en gráficos. |
| A9 | El movimiento se limita al fundido entre secciones; no hay criterio único de respuesta al pulsar tarjetas/filas ni de entrada de hojas y diálogos más allá del comportamiento por defecto. | La navegación se siente correcta pero estática; falta feedback de inmediatez. |
| A10 | Los textos visibles están escritos en cada pantalla con tono y longitud libres (solo una minoría usa recursos de texto centralizados) y no todas las secciones tienen título + subtítulo descriptivo. | Profesionalidad irregular: unas pantallas explican, otras solo etiquetan. |

| A11 | El feedback al pulsar reproducir, saltar ±15/30 s o marcar favorito es el de serie: en el player completo play/pausa y saltos miden lo mismo (sin botón principal dominante), las acciones secundarias del episodio miden 44 (bajo el mínimo táctil de 48), el icono cambia de golpe sin crossfade y no hay háptica (solo existe al arrastrar en listas). Los segundos del salto solo se anuncian en el nombre accesible, no se ven en el botón. | Pulsar los controles de reproducción se siente plano y poco preciso; no se confirma que el salto se ha aplicado. |
| A12 | Las imágenes cargan sin fundido (aparecen de golpe), al cambiar de emisora/episodio el panel cambia de golpe, la apertura mini-player → reproductor completo no tiene continuidad visual y `animateItem` solo anima la recolocación en favoritas. | Saltos visuales al cargar portadas, al cambiar de pista y al abrir el reproductor. |
| A13 | En las filas de directorio y ranking de podcast, la acción de suscripción vive en el hueco derecho de la fila: la pastilla ocupa casi toda la altura de la tarjeta, su texto se ve pequeño frente al contenedor y el hueco roba ancho útil, así que la línea de actividad («Últ. episodio …», «N episodios», «~frecuencia») se parte en dos líneas y el conjunto se lee desequilibrado (revisado en emulador, 2026-12-13). | La acción domina la tarjeta y desplaza a los datos que se escanean; el estado suscrito y el pendiente se ven idénticos salvo el texto. |
| A14 | La vuelta atrás reutiliza la misma transición de avance (fundido + micro-desplazamiento vertical `it/24`, 200/180 ms en `TolochaNavGraph`): al volver, la pantalla saliente y la entrante se funden a la vez y ambas se desplazan en vertical, como si la ventana se desvaneciera con deriva (revisado en emulador, 2027-01-02). | Volver se percibe brusco frente al avance, que se lee correcto; la doble translucidez simultánea se nota como un parpadeo de la ventana. |

Conclusión de la auditoría: no hacen falta componentes ni dependencias nuevas — la base
(tema, componentes comunes, iconografía y animación ya disponibles) basta. Hace falta
cerrar el sistema visual (tipografía completa, espaciado, superficies, placeholders,
estados, movimiento) y aplicarlo a **todas** las pantallas, con prioridad en las de uso
diario y en la primera impresión.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Un sistema visual único en toda la app (Priority: P1)

La persona abre cualquier sección —radio o podcast— y reconoce la misma casa: mismos
tamaños de título, subtítulo y texto secundario, mismo ritmo de márgenes entre secciones
y filas, misma separación entre tarjetas, listas, cabecera, barra inferior y panel de
reproducción, en oscuro, en claro y siguiendo el sistema. Cambiar entre secciones se
siente continuo y con respuesta inmediata al pulsar.

**Why this priority**: Es la causa raíz de la sensación de "inacabado": hoy el pulido de
`0061` cubre tarjetas y panel, pero cabeceras, cuerpos, espaciados y estados quedan fuera
del sistema (hallazgos A1–A3, A7, A9, A10). Sin este suelo común, cualquier retoque
pantalla a pantalla diverge de nuevo.

**Independent Test**: Recorrer las secciones principales de radio y podcast en oscuro y en
claro y comprobar con una lista de verificación visual que título, subtítulo, metadatos,
márgenes, superficies y estados comparten escala; repetir con fuente al 200 % en pantalla
estrecha.

**Acceptance Scenarios**:

1. **Given** la persona entra en Explorar, Favoritas, Historial, Mis emisoras e Inicio de
   podcast, **When** compara sus cabeceras, **Then** todas usan la misma jerarquía de
   título y subtítulo descriptivo, con las acciones de la sección alineadas igual.
2. **Given** una pantalla con una lista de elementos (emisoras, episodios, programas,
   servidores, descargas), **When** la persona la recorre, **Then** el espaciado entre
   filas, los márgenes laterales y el relleno interno son los mismos en todas las listas.
3. **Given** los temas oscuro, claro y sistema, y un cambio de tema con la app abierta,
   **When** la persona vuelve a cada pantalla, **Then** no quedan superficies ni textos con
   el aspecto del tema anterior y la jerarquía es equivalente en ambos temas.
4. **Given** una carga, un estado vacío o un error en cualquier pantalla de contenido,
   **When** aparece, **Then** se presenta con la misma estructura (indicador o emblema,
   título breve, descripción si aplica y acción cuando existe) y el contenido no salta
   bruscamente al resolverse.
5. **Given** la reducción de animaciones activada en el sistema, **When** la persona cambia
   de sección o abre una hoja, **Then** el cambio es inmediato o muy breve, sin perder la
   orientación.
6. **Given** cualquier tarjeta, fila o botón principal, **When** la persona lo pulsa,
   **Then** responde al instante con una reducción visual breve del control (sin que cambie
   el tamaño del layout ni se desplace el contenido vecino) y recupera su tamaño al soltar.
7. **Given** la persona está en una pantalla abierta desde otra (ficha, ajustes, servidor
   en edición, lista) y **When** vuelve atrás (botón atrás, gesto desde el borde o botón
   «Volver» de la pantalla), **Then** el regreso se percibe como un fundido breve y suave,
   sin desplazamiento de la ventana: la pantalla saliente se desvanece un poco antes que la
   entrante se haga opaca y el destino queda nítido al terminar, sin parpadeo.

---

### User Story 2 - Primera impresión: bienvenida y servidor (Priority: P1)

Una persona instala la app y todavía no ha configurado ningún servidor. En lugar de un
formulario desnudo, ve una bienvenida breve con la identidad de la app que explica en una
frase qué es TolochaRadio, qué necesita para empezar (su propio servidor) y cuál es el
siguiente paso. Completa el alta con ayuda junto a cada campo y errores claros junto al
campo que falla, sin recorrer la app.

**Why this priority**: Es la primera pantalla que ve toda persona nueva y hoy es la más
pobre visualmente (A6): no transmite la identidad ya creada ni guía el único paso
obligatorio. Además, el formulario de servidor es también la vía de credenciales de toda
la app: su claridad afecta a errores de sesión posteriores.

**Independent Test**: Borrar la configuración (o usar una instalación limpia), abrir la app
y completar el alta de un servidor válido y de uno inválido, comprobando bienvenida,
ayudas, errores por campo y que al guardar se entra igual que hoy.

**Acceptance Scenarios**:

1. **Given** no hay ningún servidor configurado, **When** la persona abre la app, **Then**
   ve el emblema de sierra y una frase de propuesta de valor seguida del formulario de
   servidor, o el acceso directo a él en un solo paso.
2. **Given** el formulario de servidor, **When** la persona lo recorre, **Then** cada campo
   muestra su etiqueta y una ayuda breve de qué se espera (por ejemplo, formato de la URL),
   y el error de validación aparece junto al campo afectado.
3. **Given** un servidor ya guardado, **When** la persona lo edita desde Servidores,
   **Then** la pantalla conserva el mismo aspecto y orden de campos, con el título que
   distingue edición de alta.
4. **Given** credenciales o URL incorrectos, **When** intenta guardar, **Then** el mensaje
   accionable explica qué corregir y qué hacer si persiste (editar el servidor), sin
   pantallas de login nuevas.

---

### User Story 3 - El reproductor completo como pieza protagonista (Priority: P1)

La persona está escuchando una emisora o un episodio, abre el reproductor completo y ve
de inmediato qué suena, si está en directo o en pausa, y dónde está el control principal.
La carátula manda, el play/pausa es grande y está centrado en su jerarquía, y las acciones
secundarias (detener, silenciar, compartir, información, Cast) se subordinan sin estorbar.

**Why this priority**: El reproductor es la pantalla en la que más tiempo pasa quien
escucha; hoy es el elemento menos tratado pese a ser el destino natural del mini-player
ya pulido (A5). Cierra el recorrido diario: descubrir → reproducir.

**Independent Test**: Reproducir una emisora y un episodio, abrir el reproductor completo
en ambos casos y comprobar jerarquía visual, controles por estado (cargando, sonando,
pausa, error, reconexión, Cast) y que ninguna acción existente desaparece.

**Acceptance Scenarios**:

1. **Given** una emisora en reproducción normal, **When** se abre el reproductor completo,
   **Then** se ve su carátula en grande, el nombre, el estado "En directo"/"Pausado", el
   control principal de play/pausa visualmente dominante y las acciones secundarias
   subordinadas (detener, silenciar y abrir la ficha); no hay línea técnica de
   país/idioma/códec.
2. **Given** un episodio en reproducción, **When** se abre el reproductor completo,
   **Then** se ve portada, episodio y podcast, play/pausa dominante, avance ±30 s, barra
   de progreso con tiempos y velocidad si existe hoy; el título largo no desplaza los
   controles.
3. **Given** carga, reconexión o error, en radio o podcast, **When** se muestra el estado,
   **Then** el mensaje y su acción (reintentar, cancelar o editar servidor) siguen visibles
   y el resto de la jerarquía se mantiene.
4. **Given** reproducción por Cast, **When** se abre el reproductor, **Then** se sigue
   viendo el dispositivo destino y el estado efectivo, como hoy.
5. **Given** emisora o episodio sin imagen disponible, **When** se abre el reproductor,
   **Then** se muestra el emblema de reserva con el mismo criterio que en tarjetas y
   listas, nunca un hueco vacío.
6. **Given** el panel compacto sonando, **When** la persona abre el reproductor completo,
   **Then** la carátula y el título mantienen continuidad visual con el panel (la imagen
   crece desde su posición o entra con un fundido+escala breve equivalente) y los controles
   aparecen, como mucho, con un escalonamiento mínimo y sin parpadeos.
7. **Given** la persona pulsa play/pausa, saltar ±15/30 s, silenciar o favorito en el
   reproductor, **When** el estado cambia, **Then** el icono se transforma con fundido,
   hay una vibración háptica breve de confirmación solo en play/pausa y en los saltos
   (en silenciar o favorito, solo visual) y, en los saltos, aparece un instante
   "−30 s"/"+30 s" (según el salto configurado) que desaparece solo sin bloquear las siguientes
   pulsaciones.
8. **Given** la misma pulsación repetida muy rápido (por ejemplo, dos saltos seguidos),
   **When** se procesan, **Then** ambos saltos se aplican y ninguno se pierde por la
   animación de confirmación.

---

### User Story 4 - Catálogos de radio y podcast con el mismo acabado (Priority: P2)

La persona explora emisoras y podcasts, busca y filtra, y alterna entre vista de tarjetas
y de lista. Todo se ve de la misma familia: la fila de lista tiene la misma separación y
superficie que la tarjeta, la imagen reservada es una sola, los filtros se leen claros con
y sin selección, y reconocer qué está sonando no depende del color.

**Why this priority**: Es el uso principal diario y donde conviven los dos mundos
(radio/podcast) con acabados distintos hoy (A3, A4, A8). Mejora la escaneabilidad y la
confianza profesional sin tocar el catálogo ni las consultas.

**Independent Test**: Explorar con varias emisoras en lista y en cuadrícula, buscar y
filtrar, y repetir en Descubrir/Suscripciones/Listas/Cola de podcast; comprobar
consistencia de filas, placeholders, chips de filtro y estado de reproducción.

**Acceptance Scenarios**:

1. **Given** la vista de lista de emisoras, **When** la persona mira dos filas contiguas,
   **Then** cada una se separa visualmente igual que una tarjeta (superficie y borde
   perceptibles en oscuro y en claro), y la fila activa destaca igual que la tarjeta activa.
2. **Given** una emisora sin favicon o con favicon roto, en tarjeta, fila, reproductor o
   ficha, **When** se muestra, **Then** aparece siempre el mismo placeholder de emblema en
   la misma forma, y el favicon válido no se deforma.
3. **Given** búsqueda con filtros en Explorar y en Descubrir, **When** hay filtros
   aplicados, **Then** la persona distingue cuáles están activos sin depender solo del
   color, puede quitarlos y el resultado vacío explica cómo limpiar la búsqueda.
4. **Given** filas de podcast (búsqueda, suscripciones, cola, listas, ficha de programa),
   **When** se comparan con filas de episodio y de emisora, **Then** comparten estructura:
   imagen a la izquierda con el mismo radio, título, metadatos secundarios en una o dos
   líneas legibles y la acción principal a la derecha.
5. **Given** una emisora o episodio en reproducción, en cualquier superficie del catálogo
   (incluidas Mis emisoras y Cola), **When** la persona lo busca, **Then** lo reconoce sin
   abrir el reproductor, con un indicador que no depende solo del color.
6. **Given** la persona reordena la cola, las suscripciones o las listas arrastrando,
   **When** un elemento cambia de posición, **Then** los demás se recolocan con la misma
   animación breve que hoy tienen las favoritas, sin saltos.
7. **Given** una fila de directorio o de ranking de podcast con la actividad ya cargada,
   **When** la persona la mira, **Then** a la derecha solo aparece el icono circular de la
   suscripción (~24 dp, centrado en vertical, sin pastilla ni texto visible ocupando la
   fila) y el título y los metadatos disponen de casi todo el ancho entre la portada y ese
   icono; el círculo con «＋» se lee como pendiente de suscribir y el círculo relleno con
   «✓» en tono de marca, como ya suscrito, sin depender solo del color. Pulsar el icono sigue
   alternando la suscripción como hoy, y su nombre accesible dice la acción completa con el
   programa («Suscribirse a …» / «Cancelar suscripción a …»).

---

### User Story 5 - Ajustes, servidores, estadísticas y descargas al mismo nivel (Priority: P3)

La persona entra en las pantallas de gestión —Configuración, Servidores, Estadísticas y
Descargas— y encuentra el mismo orden visual: secciones agrupadas con título y breve
descripción, cada opción con su etiqueta y, si aplica, su valor actual; los gráficos se
leen en ambos temas con leyenda y sin depender solo del color.

**Why this priority**: Son pantallas de consulta ocasional, pero hoy son las más alejadas
del sistema (A3, A7, A8): ajustes sin estructura común y gráficos con colores propios
fuera del tema transmiten descuido justo donde se controla la app.

**Independent Test**: Recorrer Configuración, Servidores, Estadísticas (radio y podcast) y
Descargas en oscuro y en claro, cambiando cada ajuste disponible y comprobando que el
valor queda claro y que nada ha cambiado de comportamiento.

**Acceptance Scenarios**:

1. **Given** Configuración, **When** la persona la recorre, **Then** las opciones se
   agrupan en secciones con título y descripción breve, y cada control (tema, pantalla de
   arranque, descargas, reproducción, auriculares) muestra etiqueta y estado/valor actual
   con la misma estructura.
2. **Given** la lista de servidores, **When** hay dos o más, **Then** el activo se distingue
   sin depender solo del color y las acciones de editar/activar/eliminar se reconocen por
   su etiqueta accesible.
3. **Given** Estadísticas en oscuro y en claro, **When** se muestran los gráficos,
   **Then** usan los colores del tema (no tonos fijos de un solo tema), incluyen leyenda o
   etiquetas legibles y los datos no dependen solo del color para entenderse.
4. **Given** Descargas con elementos en curso, **When** la persona observa la lista,
   **Then** el progreso de cada elemento se lee con el mismo patrón visual que en el resto
   de la app y los estados vacío/error comparten la estructura común.
5. **Given** Configuración, **When** la persona la recorre hasta el final, **Then** no
   aparece ninguna fila o acción de gráficas/estadísticas, y «Acerca de» conserva su sitio
   y comportamiento.
6. **Given** el menú lateral desplegable, **When** la persona lo abre, **Then** la entrada
   «Gráficas» aparece inmediatamente antes de «Configuración» (después de «Servidores») y,
   al pulsarla, abre las mismas pantallas de estadísticas de radio o podcast según el modo
   activo con la misma información, filtros, estados y acciones que había en Configuración;
   el resto de entradas del menú conserva su orden y funcionamiento.

---

### Edge Cases

- **Fuente grande (200 %) y pantalla estrecha (320 dp)**: cabecera, barra inferior, panel
  compacto, cabeceras de sección y el reproductor completo no solapan textos ni controles;
  los nombres accesibles conservan el texto completo aunque el visible se elida.
- **Títulos largos** de emisora, episodio o programa: se eliden en una línea donde aplique
  y no desplazan controles, tiempos ni acciones; en el reproductor completo el título puede
  ocupar dos líneas sin empujar el control principal fuera de pantalla.
- **Sin imagen o imagen rota** en emisora, podcast o episodio: placeholder único de
  emblema, sin huecos ni bloques de color ajenos al tema, también en el hueco que deja la
  imagen mientras carga.
- **Cambio de tema con la app abierta** (sistema cambia a oscuro/claro): ninguna superficie
  queda mezclada ni con contraste insuficiente.
- **Reducción de animaciones del sistema**: transiciones acortadas o suprimidas sin romper
  navegación ni reproducción.
- **Sin conexión con caché**: tarjetas, filas, estados y reproductor siguen siendo
  legibles y con la misma jerarquía.
- **Error, carga o reconexión de reproducción**: el panel compacto y el completo conservan
  mensaje y acción; el indicador de tarjeta/fila no promete "sonando" mientras carga.
- **Cast activo**: paneles, reproductor completo e indicadores reflejan el estado remoto,
  sin que el rediseño altere la ruta de reproducción.
- **Arranque en frío**: la mejora visual no debe ralentizar el arranque perceptible ni el
  desplazamiento de listas largas (cuadrículas y colas completas).
- **Servidor de arranque sin credenciales**: la bienvenida y el formulario siguen siendo
  bloqueantes como hoy; el rediseño no añade vías de escape ni pantallas nuevas.
- **Pulsaciones rápidas de reproducción/salto**: las animaciones y el indicador "±30 s"
  no bloquean ni pierden pulsaciones; con reducción de animaciones, el indicador puede
  limitarse al háptico y al cambio de icono.
- **Pantallas bajas o en horizontal**: en el reproductor completo la carátula se adapta
  (puede reducirse) para que el control principal siga visible sin scroll en radio; en
  episodio se mantiene el scroll actual.
- **Acción de suscripción en filas a fuente grande (200 %) y 320 dp**: el icono circular
  conserva su zona táctil de 48 dp a la derecha sin crecer con la fuente ni solapar la
  portada ni los metadatos, y sigue visible aunque no haya datos de actividad; el nombre
  accesible completo no depende del tamaño de letra.
- **Entrada «Gráficas» en el menú lateral con fuente grande (200 %) y pantalla estrecha
  (320 dp)**: la etiqueta se muestra en una sola línea, con elipsis si no cabe, sin
  solapar las entradas contiguas, y conserva la zona táctil mínima de 48 dp y su nombre
  accesible completo; en modo podcast abre las estadísticas de podcast y en modo radio
  las de radio, sin importar desde qué sección se abrió el menú.

## Requirements *(mandatory)*

### Functional Requirements

**Sistema visual común**

- **FR-001**: El tema de la app MUST definir una escala tipográfica completa y única (todos
  los estilos que las pantallas usan hoy: titulares de sección y de pantalla, títulos de
  tarjeta/fila, cuerpo, texto secundario y etiquetas) y ninguna pantalla alcanzada por
  esta mejora MUST mostrar texto con estilos fuera de esa escala. La escala mantiene la
  identidad actual (semibold en títulos, meta pequeña, etiquetas en mayúsculas) y solo
  añade los estilos que faltan.
- **FR-002**: La app MUST tener una única escala de espaciado aplicada a márgenes de
  pantalla, cabeceras de sección, relleno de tarjetas/filas/hojas y separación entre
  elementos; las pantallas alcanzadas MUST NOT introducir valores fuera de la escala
  salvo excepciones documentadas en el plan (por ejemplo, tamaños de control ya fijados
  por la spec `0061`).
- **FR-003**: Toda superficie de contenido —tarjeta, fila de lista, hoja, diálogo, sección
  de ajustes y bloque de estadísticas— MUST seguir la misma separación respecto al fondo
  y entre sí en oscuro y en claro, extendiendo a filas y bloques el criterio ya aplicado a
  tarjetas en la spec `0061`; el color de marca (verde/ocre y emblema) MUST conservarse y
  MUST NOT introducirse color dinámico del sistema.
- **FR-004**: Todos los pares texto/fondo y los controles o estados esenciales MUST cumplir
  el contraste ya exigido por `0061` (WCAG AA) en ambos temas, y los estados
  (seleccionado, en reproducción, activo, favorito) MUST distinguirse sin depender solo
  del color. El área táctil mínima de cada control MUST ser de 48 dp.
- **FR-005**: El movimiento MUST seguir un criterio único y breve (transiciones de hasta
  ~250 ms, salvo la expansión propia de las hojas) para: cambios de sección (fundido con
  micro-desplazamiento, dentro de la envolvente de `0061`); respuesta al pulsar tarjetas,
  filas y botones principales (reducción visual breve del control sin cambiar el tamaño
  del layout); recolocación animada de elementos tras arrastrar en todas las listas que
  permiten reordenar (cola, suscripciones, listas y favoritas); y fundido de entrada de
  imágenes al cargar, sin aparición de golpe. MUST respetar la preferencia del sistema de
  reducir animaciones (sustituirlas por cortes o fundidos mínimos) y MUST NOT bloquear la
  interacción ni la reproducción. El nivel aprobado es sutil y profesional (clarificación
  2026-12-12): sin rebotes marcados ni entradas escalonadas visibles, solo el escalonamiento
  mínimo necesario para percibir continuidad.
- **FR-029** (revisión 2027-01-02; precisa FR-005 para la vuelta atrás): Al volver atrás
  entre pantallas, la transición MUST ser un fundido breve sin desplazamiento: la pantalla
  saliente MUST desvanecerse antes y más rápido que la entrante se haga opaca (objetivo:
  salida ~150 ms, entrada ~190 ms; siempre dentro de la envolvente de ~250 ms de FR-005),
  sin micro-desplazamiento vertical y sin escala de ventana, tanto con botón atrás del
  sistema como con gesto predictivo desde el borde y con el botón «Volver» de la pantalla;
  el gesto predictivo MUST usar este mismo fundido breve y MUST NOT mostrar el
  fundido/escala de ventana por defecto. Iteración registrada: retirar solo el
  desplazamiento (fundido 220/140 ms) no eliminaba la percepción de desvanecimiento brusco,
  y el corte sin animación resultó demasiado brusco al probarlo; el equilibrio aprobado es
  este fundido corto sin deriva. Al avanzar entre pantallas se conserva el fundido con
  micro-desplazamiento actual de FR-005. Con reducción de animaciones del sistema el avance
  sigue como hasta ahora y la vuelta se acorta a un cambio directo o fundido mínimo.

**Cabeceras, estados y textos**

- **FR-006**: Toda pantalla de sección de contenido (radio y podcast) MUST presentar
  título, subtítulo descriptivo breve y acciones de sección con la misma estructura y
  jerarquía; las pantallas sin cabecera común hoy (ficha de programa, inicio pública y
  formulario de servidor) MUST adaptar esa estructura a su contexto.
- **FR-007**: Carga, vacío, error y aviso MUST compartir una única estructura visible en
  todas las pantallas de contenido y gestión: indicador o emblema, título breve,
  descripción de una o dos frases cuando aplique y acción principal cuando exista. Los
  estados de carga de listas MUST reservar el espacio del contenido para evitar saltos
  bruscos al poblarse.
- **FR-008**: Los textos visibles de las pantallas alcanzadas MUST seguir un tono único en
  español (claro, breve y orientado a la acción); donde una pantalla no explique qué
  contiene, la cabecera MUST añadir el subtítulo descriptivo equivalente al resto de
  secciones. En concreto: el subtítulo descriptivo ocupa una línea, los mensajes con
  acción nombran la acción (verbo) y se evita la jerga técnica. No se modifican los mensajes
  de estado de reproducción ya fijados por specs anteriores ("En directo", "Pausado", etc.).

**Primera impresión y servidor**

- **FR-009**: Sin servidores configurados, la bienvenida MUST mostrar el emblema de la app,
  una frase breve de qué es la app y de qué se necesita para empezar, y el acceso al
  formulario de servidor en un solo paso, con la acción principal destacada sobre las
  secundarias.
- **FR-010**: El formulario de servidor (alta y edición) MUST mostrar ayudas breves junto a
  los campos que las necesitan (en especial URL y credenciales) y MUST situar el error de
  validación junto al campo afectado; MUST conservar su comportamiento actual (campos, qué
  se guarda, validaciones y destino al guardar/cancelar) sin añadir pantallas de login.

**Reproductor**

- **FR-011**: El reproductor completo de radio MUST seguir presentándose como hoja inferior
  casi a altura completa, abierta sin estado parcialmente expandido (sin pantalla ni ruta
  nueva, clarificación 2026-12-12) y MUST mostrar carátula grande y centrada
  (con elevación/sombra suave —del orden de 8 dp— y sobre un fondo con degradado del tema y
  la silueta de sierra sutil de la casa —opacidad baja, ≤0.20—, sin imágenes externas),
  nombre con la jerarquía de la escala común,
  insignia de estado legible ("En directo" con punto pulsante animado solo en reproducción;
  "Pausado" estática en pausa), control principal play/pausa relleno y dominante (mínimo
  64 dp, mayor que cualquier otro control) y acciones secundarias subordinadas con icono y
  etiqueta visible breve (detener, silenciar, información); MUST NOT mostrar la línea
  técnica de país/idioma/códec/bitrate. En error, carga y reconexión MUST conservar mensaje
  y acción correspondiente.
- **FR-012**: El reproductor completo de episodio MUST seguir presentándose como hoja
  inferior casi a altura completa (sin pantalla ni ruta nueva, clarificación 2026-12-12) y
  MUST mostrar portada grande con
  elevación/sombra suave, título del episodio y podcast con la jerarquía común, metadatos
  de origen/duración legibles (descargado u online), barra de progreso con tiempos,
  control principal play/pausa relleno y dominante (mínimo 64 dp; hoy comparte tamaño con
  los saltos y debe corregirse), saltos configurados mostrando los segundos en el propio
  botón (no solo en el nombre accesible), velocidad como pastilla con el valor actual, y
  el resto de acciones actuales (potenciador de voz, favorito, añadir a lista, detener,
  abrir programa, descargar) subordinadas al control principal, con área táctil mínima de
  48 dp en todas (corrigiendo los 44 dp actuales de las secundarias de episodio).
- **FR-013**: El panel compacto (mini-player) MUST conservar intactos los criterios de la
  spec `0061` (alturas máximas, dos líneas, acciones por modo, área táctil) y el rediseño
  del reproductor completo MUST NOT obligar a cambiarlos.
- **FR-014**: Con Cast activo, panel y reproductor completo MUST seguir mostrando
  dispositivo y estado efectivo, y el indicador de reproducción en tarjetas/filas MUST
  reflejar el estado real (sonando, pausa, cargando, error) sin prometer reproducción
  donde no la hay.

**Catálogos y listas**

- **FR-015**: La vista de lista de emisoras MUST recibir la misma separación de superficie
  y borde que la tarjeta en ambos temas; el indicador de reproducción MUST aparecer con el
  mismo criterio en lista y en tarjeta, y el botón de reproducir de la fila MUST comportarse
  como el de la tarjeta según `0061` (reproducir/alternar sin abrir la ficha) o la fila
  conserva su apertura a ficha si no ofrece botón de reproducir.
- **FR-016**: El placeholder sin imagen MUST ser único en tarjeta, fila, reproductor y
  ficha (mismo emblema, misma forma de presentación, adaptado al tamaño de cada
  superficie); un favicon o portada válidos MUST NOT deformarse nunca y MUST mostrarse
  enteros sin recortar en fila, ficha y reproductores (clarificación 2026-12-12, opción
  C); el único recorte permitido es llenar la carátula 16:9 de la tarjeta, como hoy, sin
  deformar la imagen. Mientras carga una
  imagen, su hueco MUST reservar el espacio final.
- **FR-017**: Las filas de podcast y de episodio MUST compartir estructura con las de
  emisora (imagen con el mismo radio y tamaño por clase de fila, título, metadatos
  secundarios legibles, acción principal a la derecha) y las tarjetas de podcast/episodio
  MUST seguir la misma separación y radio que las de emisora.
- **FR-018**: Los filtros de búsqueda (Explorar y Descubrir) MUST distinguir el estado
  seleccionado sin depender solo del color, MUST mostrar qué filtros están activos y el
  estado vacío MUST ofrecer la acción de limpiar búsqueda/filtros cuando exista.
- **FR-027** (revisión 2026-12-13; precisa FR-017 para la fila de directorio/ranking de
  podcast): En las filas de directorio y de ranking de podcast, la acción de suscripción
  MUST presentarse solo con icono circular («＋»/«✓»), sin pastilla de texto visible, centrada en
  vertical a la derecha de la fila: glifo de ~24 dp y área táctil de al menos 48 dp
  (FR-004), de modo que título y metadatos dispongan de casi todo el ancho entre la portada
  y el icono y la línea de actividad no se parta en líneas extra por culpa de la acción.
  El círculo con «＋» MUST leerse como pendiente de suscribir y el círculo relleno con «✓»
  en tono de marca MUST leerse como ya suscrito, distinguiéndose por el glifo y el relleno
  además del color; en ambos casos MUST seguir alternando la suscripción al pulsarla. Sin texto
  visible en la fila, el nombre accesible MUST conservar el verbo completo con el programa
  («Suscribirse a {programa}» / «Cancelar suscripción a {programa}») y el estado MUST
  anunciarse («Suscrito» o «No suscrito»). Donde no hay línea de actividad (sin datos de
  actividad), el icono MUST seguir visible a la derecha, sin hueco vacío. En la ficha del
  programa, la acción de suscripción MUST conservar su pastilla con texto («Suscribirse»/
  «Suscrito»), compacta e intrínseca sin estirarse a su contenedor, porque allí hay espacio
  y es el momento de decidir la suscripción.

**Gestión y estadísticas**

- **FR-019**: Configuración MUST agrupar sus opciones en secciones con título y descripción
  breve, y cada opción MUST mostrar etiqueta y estado actual (valor, selección o activado)
  con la misma estructura; el comportamiento de cada ajuste MUST NOT cambiar.
- **FR-020**: La lista de servidores MUST distinguir el activo sin depender solo del color,
  y los gráficos de estadísticas (radio y podcast) MUST usar los colores del tema en claro
  y en oscuro, con leyendas o etiquetas legibles y sin codificar datos solo por color.

**Límites (lo que esta mejora no toca)**

- **FR-021**: La mejora MUST NOT cambiar la lógica de negocio, los datos mostrados, el
  contrato con el servidor, la autenticación por servidor, la reproducción local o por
  Cast, los permisos, las rutas, los destinos ni el orden de la barra inferior y del menú
  (única excepción: la incorporación de la entrada «Gráficas» al menú lateral en la
  posición fijada por FR-028, sin alterar el orden relativo del resto de entradas).
  Solo cambian presentación, jerarquía visual, textos de apoyo y respuesta visual.
- **FR-022**: La mejora MUST NOT añadir dependencias ni módulos nuevos: MUST reutilizar la
  base visual y de componentes ya presente en el proyecto (tema, componentes comunes,
  imágenes y animación disponibles). Cualquier excepción MUST justificarse en el plan con
  alternativa descartada y coste, conforme a la constitución (YAGNI).
- **FR-023**: La mejora MUST conservar los criterios ya cerrados de las specs `0061`
  (visibilidad, panel, navegación) y `0039` (subtítulos, compartir desde la ficha,
  reordenar solo por arrastre): los extiende, no los reabre. Las pruebas existentes de
  reproducción, navegación y accesibilidad MUST seguir pasando.

**Transiciones y feedback de reproducción**

- **FR-024**: Al pulsar los controles de reproducción (play/pausa, saltos, silenciar,
  favorito y velocidad) MUST haber confirmación inmediata además de la descrita en FR-005:
  transformación animada del icono al cambiar el
  estado (fundido/escala breve, extendiendo a todas las superficies el *crossfade* que hoy
  solo tiene el panel de radio) y háptica breve **solo en play/pausa y en los saltos**
  (clarificación 2026-12-12, opción A), recurriendo al mismo mecanismo ya usado al
  arrastrar en listas (sin permisos ni dependencias nuevas; si el sistema la desactiva, no
  hay vibración y el resto de la confirmación sigue). En silenciar, favorito y velocidad la
  confirmación MUST ser solo visual. Al pulsar un salto MUST aparecer
  además un indicador breve "−N s"/"+N s" con los segundos configurados que desaparece solo
  y MUST NOT interceptar ni perder pulsaciones consecutivas; al cambiar de emisora o
  episodio, carátula y título MUST fundirse, no saltar de golpe.
- **FR-025**: La apertura del reproductor completo desde el panel compacto MUST mantener
  continuidad visual percibible (la carátula/título crecen o entran con fundido+escala
  breve desde el panel) y el cierre MUST ser el recorrido inverso breve; el contenido del
  reproductor MUST aparecer, como mucho, con un escalonamiento mínimo y sin parpadeos. El elemento compartido exacto se
  definirá en el plan según lo que la base actual permita sin complejidad nueva: si no es
  viable de forma simple, basta la continuidad por fundido+escala equivalente.
- **FR-026**: El indicador de "en reproducción" MUST tener una variante animada (barras de
  ecualización) cuando la emisora/el episodio está sonando, visible al menos en el panel
  compacto y en la insignia de lista/tarjeta, que se detenga al pausar, al cargar o con la
  reducción de animaciones activa. La información de estado MUST seguir disponible en texto
  y en el nombre accesible aunque la animación esté desactivada.
- **FR-028** (revisión 2026-12-18; ajusta FR-019 y la excepción de FR-021): La entrada a
  las gráficas y estadísticas de escucha (radio y podcast según el modo activo) MUST
  retirarse de Configuración —sin dejar visible la fila «Gráficas» ni su descripción— y
  MUST incorporarse al menú lateral desplegable principal de Material como entrada
  inmediatamente anterior a «Configuración», es decir, después de «Servidores» y antes de
  «Configuración» en el orden visible. La entrada MUST seguir el mismo estilo y área táctil
  mínima de 48 dp que el resto de entradas del menú (icono, etiqueta y nombre accesible).
  Al pulsarla MUST cerrar el menú y abrir las mismas pantallas de estadísticas que abría
  antes la fila de Configuración, mostrando exactamente la misma información, datos,
  filtros, estados (carga, vacío, error y contenido) y acciones (incluida la edición de
  servidor si procede), tanto en modo radio como en modo podcast; el resto de entradas del
  menú y sus destinos MUST conservar su orden y comportamiento.

### Key Entities

No se introducen entidades ni datos nuevos. Los conceptos afectados son presentacionales:

- **Sistema visual**: escala tipográfica y de espaciado completa, superficies/bordes por
  tema, placeholder único, criterio de movimiento y patrones de estado (carga, vacío,
  error). Es la unidad que se define una vez y se aplica a todas las pantallas.
- **Pantalla/sección**: toda superficie navegable (radio, podcast, gestión, estadísticas,
  reproductor). Atributos visuales afectados: cabecera con título/subtítulo/acciones,
  márgenes, agrupación en secciones y estados.
- **Estado de interfaz**: cargando, vacío con datos en caché, vacío sin datos, error con
  acción y aviso. Determina el patrón visible único de FR-007.
- **Estado de reproducción**: el ya existente (inactivo, sonando, pausado, cargando,
  reconectando, error, Cast). Sigue gobernando panel, reproductor completo e indicadores
  sin cambiar su significado.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: El 100 % de las pantallas inventariadas (secciones de radio y podcast,
  bienvenida, servidor, ajustes, estadísticas, descargas y reproductor completo) usa la
  escala tipográfica completa y la escala de espaciado únicas, verificado con una
  comprobación visual pantalla a pantalla en oscuro y en claro.
- **SC-002**: El 100 % de los pares texto/fondo y controles esenciales cumple WCAG AA en
  ambos temas (4.5:1 texto normal, 3:1 texto grande y controles), y el 100 % de los
  controles ofrece un área táctil de al menos 48 dp; la selección y la reproducción se
  distinguen sin depender solo del color.
- **SC-003**: En una comprobación con 5 personas sin conocer la app, al menos 4 identifican
  sin ayuda el siguiente paso en la bienvenida (configurar un servidor), cumplen el alta
  comprendiendo los campos con ayuda, y localizan play/pausa y "detener" en el reproductor
  completo de radio y de episodio en menos de 3 segundos cada uno.
- **SC-004**: El 100 % de las superficies con imagen (tarjeta, fila, reproductor, ficha)
  muestra el placeholder único cuando no hay imagen válida y ninguna imagen válida aparece
  deformada, en el inventario de la comprobación visual.
- **SC-005**: Con fuente al 200 % en una pantalla de 320 dp no hay solapamientos en
  cabecera, barra inferior, cabeceras de sección, panel compacto ni reproductor completo;
  los nombres accesibles conservan el texto completo.
- **SC-006**: Terminal en gama media: el arranque en frío sigue por debajo de 2 s y, al
  desplazar la cuadrícula de emisoras y la cola mientras cargan imágenes, ningún elemento
  cambia de posición al aparecer su imagen (huecos reservados, FR-007) en la comprobación
  manual de scroll.
- **SC-007**: La suite existente (reproducción, navegación, accesibilidad y compilación
  completa con análisis estático) pasa sin regresiones, y ninguna dependencia ni módulo
  nuevo aparece en el proyecto salvo excepción justificada en el plan.
- **SC-008**: En la comprobación manual de controles (play/pausa, saltos ±, silenciar,
  favorito, velocidad, en panel y en reproductor completo de radio y de episodio), el
  100 % de las pulsaciones obtiene confirmación visual inmediata y el indicador de salto
  "±N s" es visible y desaparece sin bloquear; dos saltos rápidos consecutivos se aplican
  ambos en el 100 % de los intentos.
- **SC-009**: No hay aparición de golpe de imágenes ni cambios de golpe de emisora/episodio
  en el inventario visual (carga con fundido, cambio de pista con fundido, apertura del
  reproductor con continuidad); con la reducción de animaciones activada, todas las
  transiciones anteriores se resuelven sin movimiento apreciable y sin perder estado.
- **SC-010**: En el inventario visual de filas de directorio/ranking de podcast (360 dp,
  fuente 100 %, oscuro y claro), el 100 % muestra la acción de suscripción solo como icono
  circular (~24 dp) a la derecha, sin pastilla ni texto visible ocupando la fila, con área
  táctil ≥48 dp; título y metadatos disponen de casi todo el ancho entre la portada y el
  icono (la línea de actividad no se parte en líneas extra por la acción) y el estado
  suscrito (círculo relleno con «✓») se distingue del pendiente (círculo con «＋») sin depender
  solo del color; el nombre accesible anuncia la acción completa con el programa en el
  100 % de las filas (comprobable con TalkBack o en las pruebas de UI).
- **SC-011**: En la comprobación manual de Configuración y del menú lateral (fuente 100 % y
  200 %, oscuro y claro), el 100 % de los recorridos muestra «Gráficas» ausente de
  Configuración y presente en el menú lateral inmediatamente antes de «Configuración»
  (después de «Servidores»), con área táctil ≥48 dp; al pulsarla en modo radio y en modo
  podcast se abre la pantalla de estadísticas correspondiente con la misma información,
  filtros y estados que ofrecía la fila anterior, y el resto de entradas del menú conserva
  su orden y destino.
- **SC-012**: En la comprobación manual de vuelta atrás entre pantallas representativas
  (ficha de emisora/programa, ajustes, listas y servidor en edición; oscuro y claro; con
  botón atrás, con gesto desde el borde y con botón «Volver»), el 100 % de los regresos
  muestra un fundido breve sin desplazamiento perceptible (la saliente se desvanece
  antes que la entrante se haga opaca);
  al avanzar, la transición conserva el fundido con micro-desplazamiento actual, sin que
  el destino ni la orientación visual se pierdan en ningún caso.

## Assumptions

- **Alcance completo con prioridades**: se incluyen todas las pantallas actuales de radio,
  podcast, servidor, ajustes, estadísticas, descargas y reproductores, implantadas por
  orden de prioridad (P1 sistema + primera impresión + reproductor, P2 catálogos, P3
  gestión/estadísticas). Cada prioridad es entregable por separado; la P3 no bloquea a las
  anteriores. El alcance aprobado (clarificación 2026-12-12) es la opción B: sistema visual
  común en todas las pantallas más ajustes locales de distribución solo donde la auditoría
  lo justifica (inicio, reproductores, filas y la gestión señalada), sin reorganizar el
  resto de pantallas ni cambiar flujos, destinos ni orden de navegación.
- **Rama y base**: la spec se estimó en un worktree detached porque otro proceso ocupaba el
  checkout principal; al quedar este como único proceso, el usuario pidió volver a la base
  principal. La rama `0068-…` se creó en el checkout principal desde `main` (`fa37018`, merge
  de `0067`) y el worktree se retiró, conservando intacto su directorio de spec.
- **Identidad conservada**: se mantiene la paleta verde-bosque/ocre, el emblema de sierra
  y el oscuro como tema por defecto, sin color dinámico del sistema, tal como fijaron la
  constitución y la spec `0061`. No se crea un logotipo ni un lenguaje de iconos nuevos.
- **Sin cambios de comportamiento**: rutas, destinos y orden de navegación, permisos,
  modelo de datos, red, autenticación por servidor, reproducción y Cast quedan intactos;
  toda la mejora es de presentación y textos de apoyo (FR-021).
- **Sin dependencias nuevas**: se reutiliza la base ya presente en el proyecto; el plan
  deberá verificar qué ofrece la versión actual de esa base antes de proponer cualquier
  excepción (FR-022).
- **Continuidad con specs cerradas**: `0061` y `0039` están cerradas y sus criterios se
  conservan como suelo (FR-013, FR-015, FR-023); esta spec los extiende a las superficies
  que quedaron fuera (filas, reproductor completo, primera impresión, gestión).
- **Documentación consultada**: se han contrastado las guías vigentes del sistema de
  diseño que usa la app (Material 3: escala tipográfica completa, papeles de color,
  formas y tamaños táctiles) a través de la documentación oficial; las decisiones
  concretas de valores se tomarán en el plan y la investigación, no en esta spec.
- **Movimiento y feedback sin funciones nuevas**: las animaciones y hápticas se añaden solo
  a acciones que ya existen (reproducir, saltar, silenciar, favorito, velocidad, reordenar,
  abrir el reproductor). No se añaden gestos nuevos (como doble toque para saltar) ni se
  extraen colores dominantes de las portadas: el fondo del reproductor usa degradados del
  tema. Todo lo animado respeta la reducción de animaciones del sistema y tiene equivalente
  estático comprensible.
- **Reordenación post-release de la suscripción (revisión 2026-12-13)**: lo detectado en
  emulador (A13) no cambia el alcance ni el comportamiento (FR-021 sigue: misma alternancia
  de la suscripción al pulsarla, sin dependencias nuevas —los iconos de círculo ya están en
  la biblioteca presente—); en las filas de directorio/ranking la pastilla de texto se sustituye por el
  icono circular «＋»/«✓» (FR-027, decisión adoptada tras revisar el emulador el mismo día; la campana de una primera implementación se descartó por leerse como alarma), y la
  ficha del programa conserva la pastilla con texto porque allí hay espacio y es el momento
  de decidir. El verbo desaparece solo de la fila: el nombre accesible completo con el
  programa («Suscribirse a …» / «Cancelar suscripción a …») mantiene la acción inequívoca
  para quien no ve el icono.
- **Revisión de ubicación de gráficas (2026-12-18)**: las estadísticas de radio y podcast
  ya existían como pantallas propias alcanzables desde la fila «Gráficas» de Configuración;
  el cambio es únicamente de acceso: se retira esa fila y se añade la entrada al menú
  lateral justo antes de «Configuración» (FR-028), sin cambiar pantallas, datos, consultas
  ni comportamiento de las estadísticas (se mantiene todo lo que FR-021 fija salvo esa
  única excepción de orden del menú).
- **Suavizado de la vuelta atrás (revisión 2027-01-02)**: detectado en emulador (A14), no
  cambia destinos, pila de navegación ni comportamiento (FR-021 sigue intacto); solo cambia
  la presentación de la transición de retorno, que deja de reutilizar la de avance
  (fundido + desplazamiento vertical) para ser un fundido breve sin desplazamiento,
  también en el gesto predictivo (FR-029). El avance entre pantallas no se toca.
- **Fuera de alcance**: rediseño de la marca/logotipo, pantallas nuevas, widgets y
  notificaciones del sistema, adaptación específica a pantallas grandes/tablet, cambios
  en la app web y cualquier funcionalidad nueva (nuevos ajustes, gestos o flujos).
