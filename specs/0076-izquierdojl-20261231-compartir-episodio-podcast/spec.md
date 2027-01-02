# Feature Specification: Compartir episodios y podcasts

**Feature Branch**: `0076-izquierdojl-20261231-compartir-episodio-podcast`

**Created**: 2026-12-31

**Status**: Ampliada el 2027-01-02. Entrega 1 (compartir texto) terminada y verificada el 2026-12-31; entrega 2 (enlaces compartidos) implementada el 2027-01-02, pendiente de la prueba en móvil (T046).

**Input**: User description: "Vamos a habilitar la opción a compartir un episodio o un podcast en Android, utilizando la opción de compartir tipica de estas plataformas."

**Ampliación (2027-01-02)**: compartir un episodio o un podcast mediante un enlace compartido creado por el servidor TolochaRadio, que quien lo recibe abre en el navegador sin cuenta. El contrato del servidor está en [contracts/share-links-api.md](contracts/share-links-api.md).

## Modos de compartir

- **Con enlaces compartidos**: el servidor activo declara que admite compartir. «Compartir» crea un enlace (historias 3 a 5).
- **Solo texto**: el servidor no lo declara, incluidos los antiguos. «Compartir» funciona como en la entrega 1 (historias 1 y 2).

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

### User Story 3 - Compartir un enlace compartido (Priority: P1)

Una persona quiere que alguien sin cuenta escuche un episodio o un podcast. Elige «Compartir», escoge cuánto dura el enlace, lo crea y lo envía.

**Why this priority**: Es el objetivo de la ampliación: la persona destinataria puede escuchar, no solo saber qué le recomiendan.

**Independent Test**: Con el servidor por HTTPS y un móvil real, crear un enlace, enviarlo por una app de mensajería, comprobar la vista previa y abrirlo sin sesión.

**Acceptance Scenarios**:

1. **Given** un servidor que admite compartir, **When** la persona elige «Compartir» en un episodio o un podcast, **Then** ve las caducidades 1, 7, 30 y 90 días, con 30 seleccionada, y el aviso «Cualquiera con el enlace podrá escuchar este contenido sin cuenta, hasta que caduque o lo retires».
2. **Given** ese diálogo, **When** confirma, **Then** se abre el panel de compartir de Android con el título y el enlace, y la app ofrece además «Copiar enlace».
3. **Given** ese diálogo, **When** lo cancela, **Then** no se crea ningún enlace.
4. **Given** una creación en curso, **When** vuelve a pulsar, **Then** no se crea un segundo enlace.
5. **Given** que el servidor rechaza la creación, **When** llega la respuesta, **Then** la persona ve el mensaje del servidor y no se abre el panel.

---

### User Story 4 - Gestionar y retirar enlaces (Priority: P2)

Una persona quiere ver qué ha compartido y cortar el acceso a un enlace.

**Why this priority**: Sin ella solo se puede cortar el acceso esperando a que caduque.

**Independent Test**: Retirar un enlace desde la app y comprobar en un navegador sin sesión que deja de funcionar.

**Acceptance Scenarios**:

1. **Given** enlaces activos, **When** la persona abre «Enlaces compartidos» desde Configuración, **Then** ve cada uno con título y caducidad, del más reciente al más antiguo.
2. **Given** un enlace de la lista, **When** elige «Retirar» y confirma, **Then** desaparece de la lista y deja de funcionar.
3. **Given** la confirmación, **When** cancela, **Then** el enlace sigue activo.
4. **Given** que no hay enlaces activos, **When** abre la pantalla, **Then** ve un estado vacío.

---

### User Story 5 - Empezar en un momento concreto (Priority: P3)

Una persona quiere que la otra escuche desde el punto que le interesa.

**Why this priority**: Mejora la recomendación, pero el enlace es útil sin ella.

**Independent Test**: Con el episodio en el reproductor, compartir con «Empezar en mm:ss» y comprobar que el enlace abre en ese momento.

**Acceptance Scenarios**:

1. **Given** el episodio cargado en el reproductor, **When** la persona abre el diálogo, **Then** puede marcar «Empezar en mm:ss» con la posición de ese instante.
2. **Given** un episodio que no está en el reproductor, o un podcast, **When** abre el diálogo, **Then** la opción no aparece.

### Edge Cases

- El programa no tiene web publicada o no es una dirección web válida: se comparte solo el texto, sin enlace roto ni mensaje de error.
- Faltan autor u otros datos: el texto no muestra huecos ni valores vacíos.
- Un episodio sin los datos de su programa (favoritos, listas, o cola y descargas una vez en el reproductor) se comparte igualmente, al menos con su título.
- Sin conexión: en modo solo texto, compartir sigue disponible con los datos visibles; con enlaces, se informa del error y se puede reintentar.
- Títulos muy largos: se comparten completos.
- La dirección del servidor es local o una IP privada: se avisa de que el enlace no funcionará fuera de esa red, sin impedir crearlo.
- Ya hay 100 enlaces activos: se muestra el mensaje del servidor y no se crea otro.
- El servidor ha desactivado compartir o los podcasts, o el contenido ya no existe: se muestra el mensaje del servidor.
- El enlace a retirar ya no existe: se muestra el mensaje y se actualiza la lista.
- La sesión ha caducado: se renueva como en el resto de la app.
- La respuesta se pierde después de crear el enlace: aparece en la lista, desde donde se puede retirar.
- Se gira la pantalla con el enlace recién creado: sigue disponible para copiarlo.
- Cambio de servidor: la lista y la disponibilidad corresponden siempre al servidor activo.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: La persona MUST poder compartir un episodio desde su menú de acciones (donde la lista lo tenga), desde su ficha y desde el reproductor de episodios. La cola, las descargas y la vista previa no tienen menú ni ficha de episodio y no ganan controles nuevos.
- **FR-002**: La persona MUST poder compartir un podcast desde su ficha y desde la vista previa de Descubrir.
- **FR-003**: En ambos modos, compartir MUST usar el panel de compartir estándar de Android.
- **FR-004**: En modo solo texto, el contenido compartido de un episodio MUST incluir su título y, si se conoce, el nombre del programa.
- **FR-005**: En modo solo texto, el contenido compartido de un podcast MUST incluir su nombre y, si se conoce, su autor.
- **FR-006**: En modo solo texto, el contenido compartido MUST incluir la web pública del programa cuando la app la conozca y sea una dirección web válida; también al compartir un episodio. Si no, MUST compartirse solo el texto.
- **FR-007**: El contenido compartido MUST NOT incluir credenciales, identificadores de la cuenta ni la dirección del canal de suscripción, que en programas privados puede contener claves personales. La web pública del programa se rige por FR-006. En modo solo texto tampoco MUST incluir direcciones firmadas o temporales ni la del servidor propio; el enlace compartido es la única excepción.
- **FR-008**: Compartir MUST NOT interrumpir la reproducción ni cambiar suscripciones, favoritos, cola o progreso.
- **FR-009**: La app MUST ofrecer enlaces compartidos y su gestión solo si el servidor activo declara que admite compartir; si no lo declara o no se puede confirmar, MUST aplicar el modo solo texto.
- **FR-010**: Con enlaces disponibles, todos los «Compartir» de FR-001 y FR-002 MUST crear un enlace.
- **FR-011**: Antes de crear un enlace, la persona MUST poder elegir 1, 7, 30 o 90 días (30 por defecto), ver el aviso de la historia 3 y cancelar.
- **FR-012**: Para el episodio cargado en el reproductor, la persona MUST poder elegir que la escucha empiece en la posición actual (desactivado por defecto).
- **FR-013**: Cada confirmación MUST crear como máximo un enlace, aunque se pulse varias veces.
- **FR-014**: Tras crearlo, la app MUST abrir el panel de compartir con el título y el enlace, como texto, y ofrecer «Copiar enlace».
- **FR-015**: El enlace MUST formarse con la dirección del servidor configurada en la app. Solo se puede copiar al crearlo; la lista MUST NOT ofrecer copiarlo.
- **FR-016**: La app MUST avisar cuando la dirección del servidor sea local o una IP privada.
- **FR-017**: Configuración MUST ofrecer «Enlaces compartidos», con los enlaces activos (título y caducidad) y «Retirar» con confirmación.
- **FR-018**: Ante un error, la app MUST mostrar en español el mensaje que envía el servidor, o uno genérico si no lo hay, si es un error de validación o si es técnico. Ante credenciales inválidas o sesión caducada, MUST ofrecer revisar el servidor activo.
- **FR-019**: El enlace y su clave MUST NOT guardarse de forma permanente en el dispositivo ni registrarse en logs.

### Key Entities

- **Episodio**: título, programa al que pertenece.
- **Podcast**: nombre, autor, web pública (opcional).
- **Enlace compartido**: tipo (episodio o podcast), títulos, fecha de creación y caducidad.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Desde el menú o la ficha de un episodio, la ficha o vista previa de un programa y el reproductor, en modo solo texto el panel se abre en 2 toques como máximo.
- **SC-002**: En modo solo texto, todo mensaje compartido identifica el programa; en un episodio, además, su título. Si no se pueden obtener los datos del programa, basta con el título del episodio.
- **SC-003**: Ningún mensaje compartido contiene datos de la cuenta, credenciales, ni la dirección del canal de suscripción; la del servidor propio solo aparece en un enlace compartido que la persona ha confirmado crear.
- **SC-004**: La reproducción en curso no se detiene en ningún caso al compartir.
- **SC-005**: Con la caducidad por defecto, la persona llega al panel de compartir en 3 toques como máximo.
- **SC-006**: Una persona sin cuenta escucha el contenido abriendo el enlace en el navegador.
- **SC-007**: Un enlace retirado deja de funcionar en el siguiente intento de abrirlo.
- **SC-008**: Con un servidor sin la función, no aparece ningún elemento nuevo.

## Assumptions

- Solo se envía texto (con enlace cuando proceda); no se adjuntan audio ni imágenes.
- Abrir los enlaces dentro de la app queda fuera de alcance: cada servidor tiene su propio dominio.
- Compartir emisoras de radio ya existe y no cambia; compartir listas queda fuera.
- En modo solo texto no se incluye el minuto ni se enlaza a la instancia.
- La web del programa se comparte tal como la publica su autor; no se detectan claves incluidas en ella.
- El servidor genera los enlaces y la página de escucha; la app no crea claves ni páginas.
- La función requiere un servidor TolochaRadio que la incluya (versión publicada prevista: 0.56.0).
- El «perfil o ajustes» pedido es Configuración: la app no tiene pantalla de perfil.
