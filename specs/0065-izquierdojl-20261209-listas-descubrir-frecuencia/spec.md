# Feature Specification: Listas de episodios y actividad de programas en Descubrir

**Feature Branch**: `0065-izquierdojl-20261209-listas-descubrir-frecuencia`

**Created**: 2026-12-09

**Status**: Done (2026-12-09)

**Input**: User description: "Incorporar a la aplicación Android las opciones de lista que tiene el servicio web. En la barra inferior, sustituir la sección «Favoritos» por «Listas», con dos listas fijas («Descargas» y «Favoritos») y las listas personalizadas creadas por el usuario. Además, ver en la pantalla de Descubrir la fecha del último episodio y la frecuencia de publicación, como en la interfaz web, que el servicio ya ofrece."

## Clarifications

### Session 2026-12-09

- Q: ¿Dónde debe aparecer «Listas»: solo en la barra inferior de podcast, o también sustituir a «Favoritos» (emisoras) en la barra de radio? → A: Solo la barra de podcast; la barra de radio conserva «Favoritos» (emisoras).
- Q: ¿Dónde debe estar el acceso a «Descargas» una vez exista «Listas»: solo dentro de «Listas», o también en el menú de hamburguesa? → A: Solo dentro de «Listas»; se quita del menú de hamburguesa.
- Q: ¿Qué debe mostrar «Listas» sin conexión? → A: Las listas y su contenido guardados de la última carga, en solo lectura; crear, editar y reordenar requieren conexión.
- Q: ¿Qué hace «Reproducir lista» con la cola actual? → A: Inserta los episodios al principio de la cola, en el orden de la lista, y conserva lo que había después (como la web).
- Q: ¿El ranking de populares de Descubrir muestra también fecha y frecuencia? → A: Búsqueda y ranking, siempre que el servicio envíe el dato; sin pedidos adicionales (el servicio ya los incluye en ambos).

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Sección «Listas» con listas fijas y personalizadas (Priority: P1)

En el modo podcast, la persona usuaria ve en la barra inferior la sección «Listas» (en el lugar de «Favoritos»). Al abrirla encuentra primero las dos listas fijas, «Favoritos» (sus episodios favoritos) y «Descargas» (sus episodios descargados), y debajo sus listas personalizadas, cada una con su nombre y número de episodios.

**Why this priority**: Es la reorganización pedida y la puerta de entrada al resto de acciones. Sin ella no hay dónde mostrar las listas.

**Independent Test**: Con favoritos, descargas y dos listas creadas en la web, abrir «Listas» y comprobar que aparecen las dos fijas y las dos personalizadas con su número de episodios, y que «Favoritos» y «Descargas» abren su contenido (el detalle de las personalizadas llega con la historia 2).

**Acceptance Scenarios**:

1. **Given** el modo podcast, **When** mira la barra inferior, **Then** ve «Listas» donde antes estaba «Favoritos», y ya no ve una sección «Favoritos» independiente.
2. **Given** la sección «Listas», **When** la abre, **Then** ve «Favoritos» y «Descargas» siempre en primer lugar y, debajo, sus listas personalizadas con el número de episodios de cada una.
3. **Given** la lista fija «Favoritos», **When** la abre, **Then** ve los mismos episodios y las mismas acciones que ofrecía la antigua sección de favoritos.
4. **Given** la lista fija «Descargas», **When** la abre, **Then** accede a la gestión de descargas ya existente (ver, reproducir, reintentar y eliminar).
5. **Given** que no tiene ninguna lista personalizada, **When** abre «Listas», **Then** ve las dos fijas y un aviso que invita a crear la primera lista.
6. **Given** las listas fijas, **When** intenta renombrarlas o eliminarlas, **Then** no se ofrece ninguna de las dos acciones.

---

### User Story 2 - Crear y gestionar listas personalizadas (Priority: P1)

La persona usuaria crea una lista con nombre y descripción opcional, la renombra o edita su descripción, la elimina y reordena sus episodios, con las mismas opciones que tiene en la web.

**Why this priority**: «Incorporar las opciones de lista del servicio web» es el núcleo de la petición; sin gestión las listas serían solo de lectura.

**Independent Test**: Crear una lista, editar su nombre, reordenar dos episodios, eliminar un episodio y por último eliminar la lista; comprobar en la web que cada cambio se refleja.

**Acceptance Scenarios**:

1. **Given** la sección «Listas», **When** pulsa «Nueva lista», escribe un nombre y confirma, **Then** la lista aparece vacía en «Listas» y también en la web.
2. **Given** un nombre vacío o ya rechazado por el servicio, **When** intenta crear la lista, **Then** ve un mensaje claro junto al campo y no se crea.
3. **Given** una lista personalizada, **When** edita su nombre o descripción, **Then** el cambio se guarda y se ve en todas las pantallas.
4. **Given** una lista personalizada, **When** la elimina y confirma, **Then** desaparece de «Listas»; los episodios siguen existiendo en el resto de la app.
5. **Given** una lista con varios episodios, **When** cambia el orden y suelta, **Then** el nuevo orden se conserva al volver a abrirla y se ve igual en la web.
6. **Given** una lista con un episodio, **When** lo quita de la lista, **Then** deja de aparecer en ella pero no se borra ni se desmarca como favorito o descargado.
7. **Given** una lista con episodios, **When** pulsa «Reproducir lista», **Then** los episodios pasan al principio de la cola, en el orden de la lista, y empieza a sonar el primero.
8. **Given** una lista vacía, **When** pulsa «Reproducir lista», **Then** ve un aviso de que la lista no tiene episodios y no cambia la cola.

---

### User Story 3 - Añadir un episodio a una lista desde cualquier sitio (Priority: P1)

Desde la ficha, la fila o el reproductor de un episodio, la persona usuaria elige «Añadir a lista», ve sus listas con una marca en las que ya contienen ese episodio y lo añade o quita de una o varias, o crea una lista nueva en ese momento.

**Why this priority**: Las listas solo tienen valor si es fácil llenarlas; es el equivalente del menú «Añadir a lista» de la web.

**Independent Test**: Abrir un episodio, añadirlo a dos listas y comprobar que aparece en ambas; volver a abrir el menú y comprobar que ambas aparecen marcadas.

**Acceptance Scenarios**:

1. **Given** las acciones de un episodio, **When** elige «Añadir a lista», **Then** ve todas sus listas personalizadas, marcadas las que ya lo contienen.
2. **Given** una lista sin ese episodio, **When** la selecciona, **Then** el episodio se añade al final y la marca se actualiza sin cerrar el menú.
3. **Given** una lista marcada, **When** la selecciona, **Then** el episodio se quita de ella.
4. **Given** el menú abierto, **When** elige «Nueva lista», **Then** puede crearla y el episodio queda añadido a ella.
5. **Given** un episodio ya presente en una lista, **When** intenta añadirlo de nuevo, **Then** no se duplica.

---

### User Story 4 - Última publicación y frecuencia en Descubrir (Priority: P2)

En Descubrir, cada resultado de búsqueda muestra la fecha de su último episodio (con su antigüedad relativa), el número de episodios y la frecuencia estimada de publicación, igual que en la web, para decidir si merece la pena suscribirse.

**Why this priority**: Mejora la decisión de suscripción y la paridad con la web, pero es independiente de las listas y no bloquea nada.

**Independent Test**: Buscar un programa activo y uno abandonado; comprobar que el primero muestra fecha reciente y frecuencia, y el segundo lo avisa como sin actividad reciente.

**Acceptance Scenarios**:

1. **Given** un resultado con fecha de último episodio, **When** se muestra, **Then** aparece «Últ. episodio» con la fecha y su antigüedad relativa (p. ej. «hace 3 días»).
2. **Given** un resultado con frecuencia estimada, **When** se muestra, **Then** aparece una etiqueta con la misma redacción que la web (p. ej. «~semanal»).
3. **Given** un resultado con número de episodios, **When** se muestra, **Then** aparece «N episodios» (singular si hay uno).
4. **Given** un resultado cuyo último episodio tiene más de un año, **When** se muestra, **Then** se destaca visualmente y se añade «Sin actividad reciente».
5. **Given** un resultado sin alguno de estos datos, **When** se muestra, **Then** se omite solo el dato ausente, sin huecos ni textos como «null» o «desconocido».
6. **Given** un servidor que aún no ofrece estos datos, **When** busca, **Then** la pantalla funciona con normalidad sin esa información.
7. **Given** el ranking de populares en Descubrir, **When** se muestra, **Then** cada elemento muestra fecha del último episodio, número de episodios y frecuencia con las mismas reglas que en la búsqueda, siempre que el servicio envíe el dato y sin pedidos adicionales.

---

### Edge Cases

- Sin conexión: se muestran las listas personalizadas y su contenido guardados de la última carga, en solo lectura y con un aviso de que pueden estar desactualizados. Crear, editar, reordenar, añadir y quitar muestran un error de red con reintento, no se guardan en el dispositivo y no dejan un estado a medias. Si nunca se cargaron, se muestra el error con reintento.
- Servidor con podcasts deshabilitados: la sección «Listas» no se ofrece, igual que el resto del modo podcast.
- Dos dispositivos editan la misma lista a la vez: al reordenar con datos desactualizados se avisa del conflicto, se recarga la lista y se conserva el orden más reciente.
- Un episodio de una lista deja de existir en el servidor: desaparece de la lista sin romper la pantalla.
- Una lista muy larga se desplaza con fluidez y se carga por páginas si el servicio lo exige.
- Nombres muy largos o con emojis se recortan sin solapar los botones; el nombre vacío o solo espacios se rechaza.
- Cambio de servidor: las listas mostradas son siempre las del servidor activo.
- Fechas futuras o inválidas del último episodio se tratan como «hoy» o se omiten.
- Tamaños de letra grandes y pantallas estrechas: las cinco secciones de la barra inferior siguen legibles y la etiqueta «Listas» no se recorta.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: En el modo podcast, la barra inferior MUST mostrar «Listas» en lugar de «Favoritos», manteniendo el resto de destinos y su orden. La barra de radio MUST conservar «Favoritos» (emisoras) sin cambios.
- **FR-002**: «Listas» MUST mostrar siempre en primer lugar las listas fijas «Favoritos» y «Descargas», seguidas de las listas personalizadas del servidor activo.
- **FR-003**: Cada lista MUST mostrar su nombre y el número de episodios que contiene; las personalizadas, además, su descripción si la tienen.
- **FR-004**: La lista fija «Favoritos» MUST conservar todas las capacidades de la antigua sección de favoritos de episodios, incluida su vista lista/tarjetas.
- **FR-005**: La lista fija «Descargas» MUST dar acceso a todas las capacidades de la gestión de descargas actual; «Descargas» MUST tener como único acceso esta lista fija: MUST eliminarse su entrada del menú de hamburguesa y la fila «Gestionar descargas» de Configuración (los ajustes de retención de descargas permanecen).
- **FR-006**: Las listas fijas MUST NOT poder renombrarse, eliminarse ni reordenarse de forma manual dentro de «Listas».
- **FR-007**: La persona usuaria MUST poder crear una lista con nombre obligatorio y descripción opcional, con las mismas reglas de validación que el servicio.
- **FR-008**: La persona usuaria MUST poder editar el nombre y la descripción de una lista personalizada y eliminarla con confirmación previa.
- **FR-009**: La persona usuaria MUST poder ver los episodios de una lista, quitar episodios y reordenarlos; el orden MUST persistirse en el servidor y ser el mismo en la web.
- **FR-010**: La persona usuaria MUST poder reproducir una lista completa, que inserta sus episodios al principio de la cola, en el orden de la lista, conservando después los episodios que ya había en la cola.
- **FR-011**: Las acciones de un episodio (ficha, fila y reproductor) MUST incluir «Añadir a lista», que muestra las listas marcando las que ya contienen el episodio y permite añadir, quitar y crear una lista nueva.
- **FR-012**: Un episodio MUST NOT poder aparecer dos veces en la misma lista.
- **FR-013**: Quitar un episodio de una lista o eliminar una lista MUST NOT afectar a su estado de favorito, descarga, cola, progreso ni suscripción.
- **FR-014**: Los cambios hechos en la app MUST verse en la web y viceversa, porque ambas comparten las mismas listas de la cuenta.
- **FR-015**: Las listas personalizadas y su contenido MUST conservarse localmente tras cada carga correcta para mostrarse sin conexión, en solo lectura, y MUST descartarse al cambiar de servidor activo.
- **FR-016**: Los errores (red, validación, conflicto de orden, sesión) MUST mostrarse en español, con mensaje accionable y reintento, sin volcar texto técnico del servidor.
- **FR-017**: Cada resultado de búsqueda y cada elemento del ranking de populares de Descubrir MUST mostrar, cuando existan, la fecha del último episodio con su antigüedad relativa, el número de episodios y la frecuencia estimada de publicación.
- **FR-018**: Las etiquetas de frecuencia y los textos de antigüedad MUST usar la misma redacción en español que la web (diario, varias veces por semana, semanal, quincenal, mensual, trimestral, esporádico; «hoy», «ayer», «hace N días/semanas/meses/años»).
- **FR-019**: Los resultados cuyo último episodio supere un año MUST marcarse como «Sin actividad reciente» y destacarse visualmente.
- **FR-020**: Cuando falte alguno de los datos de actividad, la pantalla MUST omitirlo sin mostrar valores vacíos ni romper el diseño, y MUST seguir funcionando con servidores que no los envíen.
- **FR-021**: Las pantallas nuevas MUST adaptarse a anchos estrechos y tamaños de letra grandes, sin solapar ni recortar elementos.
- **FR-022**: Los textos de interfaz MUST estar en español.

### Key Entities

- **Lista fija**: Colección propia de la app, no editable, que agrupa los episodios favoritos o los descargados. No se crea ni se borra.
- **Lista personalizada**: Colección con nombre, descripción opcional, número de episodios y una revisión que cambia con cada modificación de su contenido u orden. Pertenece a la cuenta del servidor activo y se comparte con la web.
- **Elemento de lista**: Un episodio dentro de una lista, con su posición y la fecha en que se añadió. Un episodio aparece como máximo una vez por lista.
- **Actividad de programa**: Datos de un resultado de Descubrir: fecha del último episodio, número de episodios y frecuencia estimada (diaria, varias veces por semana, semanal, quincenal, mensual, trimestral o esporádica).

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Una persona con favoritos, descargas y listas encuentra cualquiera de ellas en 2 toques desde cualquier pantalla del modo podcast.
- **SC-002**: Crear una lista y añadirle un episodio lleva menos de 20 segundos y no más de 5 toques desde la ficha del episodio.
- **SC-003**: El 100 % de las acciones de lista disponibles en la web (crear, editar, eliminar, añadir, quitar, reordenar, reproducir) tienen equivalente en la app.
- **SC-004**: Un cambio hecho en la app aparece en la web, y al revés, en cuanto se recarga la lista, sin diferencias de contenido ni de orden.
- **SC-005**: Ninguna persona que antes accedía a sus episodios favoritos o a sus descargas pierde alguna de sus funciones; solo cambia dónde se encuentran.
- **SC-006**: En Descubrir, el 100 % de los resultados con datos de actividad muestran fecha y frecuencia con idéntico texto al de la web, y el 100 % de los que no los tienen se ven sin huecos.
- **SC-007**: La pantalla «Listas» y las listas con 200 episodios se muestran y se desplazan sin esperas perceptibles en un dispositivo de gama media.

## Assumptions

- Las «listas» del servicio web son colecciones de **episodios de podcast** de la cuenta; por eso el cambio afecta solo a la barra inferior del modo podcast. La barra de radio (con su «Favoritos» de emisoras) no cambia.
- «Favoritos» dentro de «Listas» son los episodios favoritos actuales; «Descargas» son los episodios descargados de la spec 0064.
- «Descargas» deja de estar en el menú de hamburguesa (decisión confirmada en clarificación) y también se quita la fila «Gestionar descargas» de Configuración, para que «Listas» sea el único acceso; el menú queda con temporizador, Servidores y Configuración.
- Las listas personalizadas son las mismas que en la web (misma cuenta y servidor), por lo que la app no crea listas locales ni las sincroniza por su cuenta.
- El servicio ya ofrece fecha del último episodio, número de episodios y frecuencia estimada en los resultados de búsqueda; no se exigen cambios en el servidor. Si faltan en algún servidor, se omiten.
- Tanto la búsqueda como el ranking de populares de Descubrir muestran estos datos siempre que el servicio los envíe (lo hace en ambos; la frecuencia puede faltar si hay menos de dos fechas de episodios). No se hacen pedidos adicionales por elemento.
- Las listas fijas «Favoritos» y «Descargas» van siempre por delante de las personalizadas; el orden entre listas personalizadas es el que devuelve el servicio.
- Reordenar entre listas, compartirlas o listas de emisoras de radio quedan fuera de alcance.
- La constitución define hoy la barra de podcast como «Inicio, Descubrir, Suscripciones, Cola, Favoritos»; esta spec exige enmendarla (cambio MINOR) para sustituir «Favoritos» por «Listas» antes de implementar.
- Requiere un servidor con la función de listas de podcast activa y una cuenta con sesión; sin ella la sección sigue la política de errores y de modo podcast ya existente.
