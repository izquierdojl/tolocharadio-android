# Feature Specification: Compartir episodios y podcasts

**Feature Branch**: `0076-izquierdojl-20261231-compartir-episodio-podcast`

**Created**: 2026-12-31

**Status**: Done (2026-12-31; todo verificado)

**Input**: User description: "Vamos a habilitar la opción a compartir un episodio o un podcast en Android, utilizando la opción de compartir tipica de estas plataformas."

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Compartir un episodio (Priority: P1)

Una persona escucha o explora un episodio y quiere recomendárselo a alguien. Elige «Compartir», aparece el panel de compartir de Android y selecciona la aplicación de destino.

**Why this priority**: Es la recomendación más habitual y concreta.

**Independent Test**: Compartir un episodio a una app de mensajería y comprobar que el mensaje identifica el episodio y el programa.

**Acceptance Scenarios**:

1. **Given** un episodio visible en una lista, **When** la persona abre sus acciones y elige «Compartir», **Then** se abre el panel de compartir del sistema con el título del episodio y el nombre del programa.
2. **Given** un episodio en el reproductor, **When** la persona elige «Compartir», **Then** se abre el mismo panel y la reproducción continúa.
3. **Given** el panel abierto, **When** la persona lo cierra sin elegir destino, **Then** vuelve a la pantalla anterior sin cambios ni avisos.

---

### User Story 2 - Compartir un podcast (Priority: P2)

Una persona quiere recomendar un programa completo desde su ficha o desde la vista previa de Descubrir.

**Why this priority**: Complementa la anterior y se puede entregar por separado.

**Independent Test**: Compartir un programa desde su ficha y comprobar que el mensaje permite identificarlo.

**Acceptance Scenarios**:

1. **Given** la ficha de un programa, **When** la persona elige «Compartir», **Then** se abre el panel del sistema con el nombre del programa y su autor, si se conoce.
2. **Given** la vista previa de un programa al que no está suscrita, **When** elige «Compartir», **Then** puede compartirlo sin suscribirse.

### Edge Cases

- El programa no tiene web publicada o no es una dirección web válida: se comparte solo el texto, sin enlace roto ni mensaje de error.
- Faltan autor u otros datos: el texto no muestra huecos ni valores vacíos.
- Un episodio sin los datos de su programa (favoritos, listas, o cola y descargas una vez en el reproductor) se comparte igualmente, al menos con su título.
- Sin conexión: compartir sigue disponible con los datos ya visibles en pantalla.
- Títulos muy largos: se comparten completos.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: La persona MUST poder compartir un episodio desde su menú de acciones (donde la lista lo tenga), desde su ficha y desde el reproductor de episodios. La cola, las descargas y la vista previa no tienen menú ni ficha de episodio y no ganan controles nuevos.
- **FR-002**: La persona MUST poder compartir un podcast desde su ficha y desde la vista previa de Descubrir.
- **FR-003**: Compartir MUST usar el panel de compartir estándar de Android.
- **FR-004**: El contenido compartido de un episodio MUST incluir su título y, si se conoce, el nombre del programa.
- **FR-005**: El contenido compartido de un podcast MUST incluir su nombre y, si se conoce, su autor.
- **FR-006**: El contenido compartido MUST incluir la web pública del programa cuando la app la conozca y sea una dirección web válida; también al compartir un episodio. Si no, MUST compartirse solo el texto.
- **FR-007**: El contenido compartido MUST NOT incluir credenciales, identificadores de la cuenta, direcciones firmadas o temporales, la dirección del servidor propio ni la dirección del canal de suscripción, que en programas privados puede contener claves personales. La web pública del programa se rige por FR-006.
- **FR-008**: Compartir MUST NOT interrumpir la reproducción ni cambiar suscripciones, favoritos, cola o progreso.

### Key Entities

- **Episodio**: título, programa al que pertenece.
- **Podcast**: nombre, autor, web pública (opcional).

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Desde el menú o la ficha de un episodio, la ficha o vista previa de un programa y el reproductor, el panel se abre en 2 toques como máximo.
- **SC-002**: Todo mensaje compartido identifica el programa; en un episodio, además, su título. Si no se pueden obtener los datos del programa, basta con el título del episodio.
- **SC-003**: Ningún mensaje compartido contiene datos de la cuenta, credenciales, la dirección del servidor propio ni la del canal de suscripción.
- **SC-004**: La reproducción en curso no se detiene en ningún caso al compartir.

## Assumptions

- Solo se envía texto (con enlace cuando proceda); no se adjuntan audio ni imágenes.
- No entra en esta entrega recibir enlaces compartidos ni abrirlos dentro de la app.
- No se incluye el minuto de reproducción.
- No se enlaza al episodio concreto ni a la instancia TolochaRadio; no se requieren cambios en el servidor.
- Compartir emisoras de radio ya existe y no cambia.
- La web del programa se comparte tal como la publica su autor; no se detectan claves incluidas en ella.
