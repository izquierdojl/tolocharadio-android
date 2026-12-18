# Feature Specification: Insignia de episodios reproducidos y filtro por defecto en Inicio y Suscripciones

**Feature Branch**: `0071-izquierdojl-20261218-played-badge-default-filter`

**Created**: 2026-12-18

**Status**: Done (2026-12-18; todo verificado visualmente en emulador por el usuario; connectedDebugAndroidTest pendiente)

**Input**: User description: "Tengo un problema con algunos episodios cuando se ven en la lista de suscripciones, o en los episodios en inicio, o en las listas, etc... que no veo muy claro cuando se han reproducido o cuando no. Es posible que se esconda en la descripción, no estoy seguro. POr tanto revisa que los episodios reproducidos se vean con una insignis de check para que se vean mejor, y crear en preferencias una opción por defecto al acceder a suscripciones o a home, que sea el filtro por defecto para que cada uno decida como quiere hacerlo."

## Clarifications

### Session 2026-12-18

- Q: ¿Dónde debe aplicarse el filtro de estado de escucha al acceder desde Suscripciones? → A: En la ficha del programa y en los resultados del ámbito «Episodios» del buscador de Suscripciones; la lista de programas de la pestaña Suscripciones no se filtra.
- Q: ¿Configuración debe tener una única preferencia de filtro por defecto o preferencias separadas para Inicio y Suscripciones? → A: Una única preferencia compartida para Inicio y las listas de episodios de Suscripciones.
- Q: ¿Qué opciones debe ofrecer el filtro de episodios por defecto? → A: Las cuatro opciones existentes: Todos, Sin empezar, En progreso y Completados.
- Q: ¿El filtro de Inicio debe aplicarse también a la sección «Continuar escuchando» o solo a «Novedades»? → A: A ambas secciones: Continuar escuchando y Novedades.
- Q: ¿Qué debe pasar con el filtro elegido manualmente en una pantalla en la siguiente visita? → A: Es temporal: al volver a acceder a Inicio o Suscripciones se aplica de nuevo la preferencia de Configuración, que no cambia al filtrar manualmente.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Ver de un vistazo qué episodios están reproducidos (Priority: P1)

La persona usuaria revisa episodios en Inicio, en sus suscripciones, en sus listas, en favoritos, en la cola o en la previsualización de un podcast y necesita distinguir de inmediato cuáles ya ha reproducido (completado) y cuáles no, sin abrir la ficha ni leer una línea de metadatos que puede quedar oculta o truncada.

**Why this priority**: Es la causa directa del problema comunicado: el estado de reproducido se pierde entre la descripción y los metadatos de la fila o tarjeta. Sin una señal visual clara y coherente en todas las vistas, la persona no puede saber a simple vista qué episodios le quedan pendientes.

**Independent Test**: Abrir una pantalla con episodios en estados distintos (sin empezar, en progreso y completado) en vista de lista y de cuadrícula; comprobar que solo los completados muestran una insignia de check visible y que un lector de pantalla anuncia el estado; marcar y desmarcar un episodio como reproducido y comprobar que la insignia aparece y desaparece sin recargar ni salir de la pantalla.

**Acceptance Scenarios**:

1. **Given** un episodio completado/reproducido en una lista de episodios, **When** se muestra la fila, **Then** se ve una insignia de check asociada al episodio, visible a simple vista y accesible para lector de pantalla como episodio reproducido, sin depender de que el texto «Completado» quepa en la línea de metadatos.
2. **Given** un episodio sin empezar o sin progreso registrado, **When** se muestra su fila o tarjeta, **Then** no muestra insignia de check.
3. **Given** un episodio en progreso (empezado pero no completado), **When** se muestra su fila o tarjeta, **Then** conserva su indicador de progreso y no muestra insignia de check.
4. **Given** un episodio completado en Inicio, en la ficha o búsqueda de episodios de Suscripciones, en Listas, en Favoritos, en Cola o en la Previsualización, **When** se muestra en vista de lista o de cuadrícula (según corresponda), **Then** la insignia de check aparece con el mismo significado y sin tapar ni sustituir los controles de reproducir, favorito, descarga o arrastre.
5. **Given** un episodio visible en una lista, **When** la persona lo marca como reproducido o pendiente desde sus acciones, o la reproducción termina y lo marca como completado, **Then** la insignia aparece o desaparece de forma inmediata en las vistas visibles sin recargar manualmente y se mantiene al volver a entrar.
6. **Given** una pantalla estrecha o un tamaño de letra ampliado, **When** los metadatos del episodio se truncan, **Then** la insignia de check sigue siendo visible y legible.

---

### User Story 2 - Filtrar episodios por estado de escucha en Inicio y Suscripciones (Priority: P1)

La persona usuaria quiere poder filtrar los episodios que ve en Inicio y en las listas de episodios de sus suscripciones por su estado de escucha (todos, sin empezar, en progreso o completados) para centrarse en lo que le interesa —por ejemplo, ocultar los ya reproducidos o ver solo los pendientes— sin que desaparezcan las suscripciones ni el resto de la pantalla.

**Why this priority**: Complementa la insignia: una vez que el estado es visible, la persona necesita decidir qué estados quiere ver al entrar en las pantallas donde consume episodios. Es independiente de la preferencia por defecto (User Story 3), que solo fija el valor inicial.

**Independent Test**: Con episodios en los tres estados en Inicio y en la ficha/búsqueda de episodios de Suscripciones, cambiar el filtro entre las cuatro opciones y comprobar que solo se muestran los episodios del estado elegido; comprobar el estado vacío cuando no hay coincidencias, que las suscripciones y la lista de programas siguen disponibles y que la reproducción en curso no se interrumpe.

**Acceptance Scenarios**:

1. **Given** la pantalla Inicio con contenido, **When** se muestra el control de filtro de episodios, **Then** ofrece las opciones Todos, Sin empezar, En progreso y Completados, y al seleccionar una se filtran los episodios de las secciones de episodios (Continuar escuchando y Novedades) sin recargar la pantalla.
2. **Given** Inicio con la sección Continuar escuchando (episodios en progreso) y Novedades con episodios variados, **When** se elige Completados o Sin empezar, **Then** Continuar escuchando deja de mostrarse y Novedades muestra solo los episodios del estado elegido; con Todos o En progreso, Continuar escuchando sigue visible y Novedades se filtra según corresponda.
3. **Given** Inicio con cualquier filtro activo, **When** la persona mira el resto de la pantalla, **Then** la sección Tus podcasts y el resumen de la cola permanecen visibles y sin filtrar.
4. **Given** una lista de episodios de una suscripción (ficha del programa) o los resultados del ámbito Episodios del buscador de Suscripciones, **When** se accede a ella, **Then** el filtro se inicia con el valor de la preferencia por defecto y permite cambiarlo entre Todos, Sin empezar, En progreso y Completados para filtrar los episodios mostrados.
5. **Given** un filtro activo que no coincide con ningún episodio, **When** la lista se queda vacía, **Then** se muestra un mensaje claro en español indicando que no hay episodios para ese filtro, el control de filtro sigue disponible y se ofrece una forma directa de volver a Todos; no se muestra un error.
6. **Given** episodios sonando o visibles, **When** se cambia el filtro, **Then** la reproducción no se interrumpe, no se modifican la cola, las suscripciones ni las listas, y la selección de filtro no cambia la preferencia por defecto.

---

### User Story 3 - Elegir el filtro por defecto en Configuración (Priority: P2)

La persona usuaria quiere decidir en Configuración qué filtro de episodios debe aplicarse al acceder a Inicio o a Suscripciones, para que la app se abra siempre con la vista que prefiere (por ejemplo, solo episodios sin empezar) sin tener que cambiarlo en cada visita.

**Why this priority**: Es una preferencia de comodidad. Aporta valor cuando el filtro y la insignia ya existen, pero no bloquea su uso: con el valor Todos la experiencia actual se conserva.

**Independent Test**: Abrir Configuración, comprobar que el filtro por defecto está en Todos; cambiarlo a Sin empezar, reiniciar la app y comprobar que Inicio y las listas de episodios de Suscripciones se abren con Sin empezar; cambiar el filtro en una visita y verificar que la preferencia de Configuración no cambia.

**Acceptance Scenarios**:

1. **Given** una instalación nueva o una actualización desde una versión anterior, **When** la persona abre Configuración, **Then** existe una opción «Filtro de episodios por defecto» con las opciones Todos, Sin empezar, En progreso y Completados, con Todos seleccionado inicialmente y un texto que explica dónde se aplica.
2. **Given** la preferencia con valor Sin empezar, **When** la persona abre Inicio o accede a una lista de episodios de Suscripciones, **Then** el filtro activo empieza en Sin empezar y solo se muestran los episodios sin empezar (además del resto de secciones no filtradas).
3. **Given** la preferencia modificada a Completados, **When** la persona cierra y vuelve a abrir la app, **Then** Configuración conserva Completados seleccionado y los accesos posteriores a Inicio y Suscripciones lo aplican como filtro inicial.
4. **Given** la preferencia en Sin empezar, **When** la persona cambia manualmente el filtro a Todos durante una visita a Inicio o Suscripciones, **Then** la vista cambia en ese momento pero Configuración sigue mostrando Sin empezar, y al volver a acceder más tarde el filtro inicial vuelve a ser Sin empezar.
5. **Given** la preferencia de filtro por defecto, **When** se aplica, **Then** no altera las reglas de las listas inteligentes, los filtros de las listas manuales, las suscripciones ni la cola.
6. **Given** un lector de pantalla, **When** la persona recorre las opciones de la preferencia, **Then** cada opción se anuncia con su nombre y su estado seleccionado.

---

### Edge Cases

- Episodio con el indicador de completado activo pero sin duración o con posición cero: cuenta como reproducido y muestra la insignia.
- Episodio con progreso parcial (posición mayor que cero y completado falso): se muestra como en progreso, no lleva insignia de check y el filtro Completados no lo incluye.
- Episodio sin datos de progreso (servidor antiguo o respuesta incompleta): se trata como sin empezar, sin insignia.
- Metadatos largos o pantalla estrecha: si el texto de metadatos se corta, la insignia de check sigue visible.
- Cambio de estado mientras un filtro está activo: si un episodio pasa de Sin empezar a Completados (o viceversa), deja de aparecer o aparece en el filtro correspondiente sin recargar manualmente.
- Inicio vacío, cargando o en error: no se muestra el control de filtro hasta que haya contenido con episodios; el estado vacío/error existente se mantiene.
- Suscripciones sin suscripciones: se mantiene el estado vacío con la acción de descubrir, sin control de filtro de episodios.
- Búsqueda de episodios sin resultados o en error: se conservan los estados actuales y el filtro no oculta el término ni el control para limpiar/reintentar.
- Filtro Todos sin episodios: se mantiene el estado vacío existente de la pantalla sin mostrar la acción «Ver todos», que solo aplica cuando un filtro distinto de Todos oculta episodios existentes.
- Preferencia guardada con un valor corrupto o desconocido: se interpreta como Todos sin bloquear la app.
- Cambio de filtro durante una reproducción o una descarga: la reproducción y la descarga continúan sin interrupción.
- Listas inteligentes: su regla de estado propia sigue gobernando el contenido; la preferencia global no la sobrescribe.
- Estilo de insignia en cuadrícula: debe caber sin tapar el título ni las acciones; en lista no debe desplazar ni ocultar el botón de reproducir.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: El sistema MUST mostrar una insignia de check visible y accesible en todos los episodios cuyo estado de escucha sea reproducido/completado, en todas las representaciones de episodio de la app: filas de lista y tarjetas de cuadrícula de Inicio, Suscripciones (ficha del programa y resultados de búsqueda de episodios), Listas manuales e inteligentes, Favoritos, Cola y Previsualización de podcast.
- **FR-002**: La insignia MUST representar exclusivamente el estado reproducido/completado; los episodios sin empezar no muestran insignia y los episodios en progreso conservan su indicador de progreso sin insignia de check.
- **FR-003**: La insignia de check MUST ser visible a simple vista y no puede depender únicamente de un texto en la línea de metadatos o descripción que pueda truncarse; MUST tener una descripción accesible que anuncie el estado reproducido y no debe ocultar ni solaparse con los controles de reproducir/pausar, favorito, descarga o arrastre.
- **FR-004**: La insignia MUST actualizarse de forma inmediata cuando el episodio cambia a reproducido o pendiente (por marcado manual o al completarse la reproducción) sin necesidad de recargar manualmente la pantalla, y MUST conservar el estado al navegar o reiniciar la app.
- **FR-005**: Inicio MUST ofrecer un filtro de episodios por estado de escucha con las opciones Todos, Sin empezar, En progreso y Completados, aplicar dicho filtro a sus secciones de episodios (Continuar escuchando y Novedades) y mantener sin filtrar la sección Tus podcasts y el resumen de la cola.
- **FR-006**: Las listas de episodios accesibles desde Suscripciones (ficha del programa suscrito y resultados del ámbito Episodios del buscador) MUST ofrecer el mismo filtro de estado y aplicar el valor inicial definido por la preferencia de filtro por defecto; el filtro de la ficha del programa y el de la búsqueda deben mostrar solo los episodios del estado elegido.
- **FR-007**: Configuración MUST incluir una preferencia «Filtro de episodios por defecto» con las opciones Todos, Sin empezar, En progreso y Completados, con Todos como valor inicial para instalaciones nuevas y actualizaciones, persistente entre reinicios y sin necesidad de cambios en el servidor.
- **FR-008**: La preferencia MUST aplicarse como valor inicial al acceder a Inicio y a las listas de episodios de Suscripciones; un cambio manual del filtro durante una visita MUST aplicarse solo a esa vista y MUST NOT modificar la preferencia guardada.
- **FR-009**: Cuando un filtro activo distinto de Todos no produce episodios habiendo episodios de origen, la vista MUST mostrar un mensaje claro en español sin tratarlo como error, MUST mantener el control de filtro disponible y MUST ofrecer una acción directa para volver a Todos; con el filtro Todos y sin episodios se mantiene el estado vacío existente sin ofrecer una acción redundante. En Inicio se mantendrán visibles Tus podcasts y el acceso a la cola.
- **FR-010**: El filtrado MUST ser coherente con los estados de escucha: completado manda sobre la posición guardada; posición mayor que cero sin completar es En progreso; sin progreso o posición cero sin completar es Sin empezar. Un valor de preferencia desconocido o corrupto MUST caer a Todos.
- **FR-011**: Cambiar o aplicar el filtro MUST NOT interrumpir la reproducción, descargas ni otras operaciones en curso, y MUST NOT modificar cola, suscripciones, listas ni progreso de escucha; los cambios de estado de escucha que afecten al filtro activo MUST reflejarse en la lista visible sin recarga manual.
- **FR-012**: Los controles de filtro y la insignia MUST ser accesibles: opciones y estado seleccionado anunciados por lector de pantalla, áreas táctiles utilizables y texto en español.
- **FR-013**: La funcionalidad MUST NOT requerir cambios en la API ni en el backend; los datos de estado de escucha disponibles en el contrato actual son suficientes y los episodios sin datos de progreso se tratan como sin empezar.
- **FR-014**: Las listas inteligentes MUST conservar sus propias reglas y filtros de estado; la preferencia global de filtro por defecto MUST NOT modificarlas.

### Key Entities *(include if feature involves data)*

- **Episodio**: elemento de podcast con título, programa, duración, estado de favorito/descarga y estado de escucha derivado de su progreso (sin empezar, en progreso, reproducido/completado).
- **Estado de escucha**: clasificación de un episodio en Sin empezar, En progreso o Completado/Reproducido; gobierna la insignia y el filtrado.
- **Filtro de episodios**: selección de estado de escucha activa en una lista (Todos, Sin empezar, En progreso, Completados); puede cambiar durante la visita.
- **Preferencia de filtro por defecto**: valor persistente en el dispositivo con el filtro que se aplica al acceder a Inicio y Suscripciones; valor inicial Todos.
- **Insignia de reproducido**: indicador visual y accesible de check asociado a un episodio completado.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: El 100 % de los episodios completados mostrados en las vistas de episodios de la app (Inicio, Suscripciones, Listas, Favoritos, Cola y Previsualización) presentan una insignia de check visible, tanto en fila como en tarjeta; el 0 % de los episodios sin empezar muestra insignia.
- **SC-002**: Una persona puede identificar si un episodio está reproducido sin abrir su ficha ni leer la línea de metadatos, y un lector de pantalla anuncia el estado reproducido en el 100 % de los episodios completados.
- **SC-003**: Tras marcar o desmarcar un episodio como reproducido, la insignia y la pertenencia a un filtro activo se actualizan en menos de 1 segundo sin recargar manualmente la pantalla.
- **SC-004**: Al menos el 95 % de las personas que configuren un filtro por defecto distinto de Todos ven ese filtro aplicado al acceder a Inicio y a Suscripciones tras reiniciar la app, sin tener que cambiarlo de nuevo.
- **SC-005**: En instalaciones nuevas o actualizadas el filtro por defecto es Todos, por lo que la totalidad de los episodios visibles antes de la actualización sigue mostrándose igual.
- **SC-006**: El filtrado por cualquiera de los cuatro estados responde en menos de 1 segundo sin bloquear la reproducción en curso ni modificar la cola, las suscripciones o las listas.
- **SC-007**: La funcionalidad funciona con el servidor actual sin cambios de API y los flujos existentes de reproducción, suscripciones, cola, listas y búsqueda mantienen su comportamiento.

## Assumptions

- «Reproducido» equivale al estado de escucha completado; un episodio parcialmente escuchado es «En progreso» y no recibe insignia de check.
- Se reutilizan las cuatro opciones de filtro de estado ya presentes en la app (Todos, Sin empezar, En progreso, Completados) para mantener la coherencia con la ficha del programa y con las listas inteligentes.
- Por «Suscripciones» se entienden las listas de episodios accesibles desde esa pantalla: la ficha de cada programa suscrito y los resultados de búsqueda en el ámbito Episodios. La lista de programas de la pestaña Suscripciones no se filtra por estado de episodios porque muestra programas, no episodios.
- Una única preferencia de filtro por defecto se aplica tanto a Inicio como a Suscripciones; es local al dispositivo, no se sincroniza con el servidor ni es distinta por cada podcast.
- El filtro seleccionado manualmente en una pantalla es temporal para esa visita; la preferencia solo define el valor inicial al acceder.
- El valor inicial Todos conserva el comportamiento actual en instalaciones nuevas y actualizadas.
- Las listas manuales y las listas inteligentes conservan sus reglas actuales; esta feature solo añade la insignia en sus episodios y no añade filtros nuevos a las listas.
- No se modifica la API ni el backend; si un episodio no trae datos de progreso se comporta como sin empezar.
- La sección Tus podcasts de Inicio y el resto de elementos no-episódicos no se ven afectados por el filtro de episodios.
