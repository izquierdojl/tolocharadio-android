# Feature Specification: Sincronizar el episodio en reproducción entre dispositivos

**Feature Branch**: `0063-izquierdojl-20261201-sync-episodio-reproduccion`

**Created**: 2026-12-01

**Status**: Draft

**Input**: User description: "Sincronizar entre dispositivos el episodio de podcast «en reproducción» y su posición (paridad con TolochaRadio web v0.45.0). Restaurar en pausa el episodio en reproducción al abrir la app, mantener al día un reproductor parado, publicar lo que se escucha, enviar progreso solo cuando cambia, separar cerrar de parar, avanzar al terminar con la cola del servidor, mostrar «En reproducción» y «A continuación» en la cola y avisar al encolar el episodio que ya está en reproducción."

## Clarifications

### Session 2026-12-01

- Q: Tras el temporizador de sueño o una parada externa, ¿qué muestra el panel inferior? → A: El episodio queda cargado en pausa en su posición, sin sonido ni notificación.
- Q: ¿El botón «Stop» de la notificación multimedia es cierre explícito o parada externa? → A: Parada externa: guarda la posición y no libera; solo el cierre dentro de la app libera.
- Q: Sin botón de «cerrar sesión», ¿qué cuenta como cerrar sesión o cambiar de servidor? → A: El cambio de cuenta: activar otro servidor, eliminar el activo o cambiar el email de su cuenta; un rechazo de credenciales o un login fallido no vacían nada.
- Q: Contra un servidor anterior a 0.45.0, ¿qué muestra la cola con un episodio sonando? → A: Solo la lista, sin cabecera «En reproducción»; el episodio activo aparece como cualquier otro, tal como lo devuelve el servidor.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Continuar en el móvil lo que dejé en otro dispositivo (Priority: P1)

Quien deja un episodio a medias en el navegador o en otro móvil abre la aplicación y lo encuentra en el panel inferior, en pausa y en el punto exacto. Basta pulsar reproducir para seguir.

**Why this priority**: Es el motivo de la funcionalidad: saltar entre dispositivos sin buscar el episodio.

**Independent Test**: Dejar un episodio en el minuto 12:00 en la web, abrir la aplicación con el reproductor vacío y comprobar que el panel lo muestra en pausa en 12:00, sin sonar ni mostrar notificación, y que al pulsar reproducir continúa desde ahí.

**Acceptance Scenarios**:

1. **Given** un episodio en reproducción en el servidor en el segundo 720 y el reproductor vacío, **When** la persona abre la aplicación o vuelve a ella, **Then** el panel inferior muestra ese episodio en pausa en 12:00.
2. **Given** un episodio recién restaurado, **When** nadie interactúa, **Then** no suena nada, no aparece notificación multimedia, no se prepara el audio en el servidor y no se envía ningún progreso.
3. **Given** un episodio restaurado, **When** la persona pulsa reproducir, **Then** suena el archivo descargado si existe o el audio del servidor, desde la posición restaurada.
4. **Given** una posición guardada en los primeros 5 s o en los últimos 30 s, **When** se restaura, **Then** se conserva tal cual.
5. **Given** una posición guardada igual o superior a la duración, **When** se restaura, **Then** el episodio aparece en 0:00.
6. **Given** un episodio restaurado sin reproducir, **When** la persona avanza o retrocede, **Then** la nueva posición se guarda y la reproducción comienza en ella.
7. **Given** que no hay episodio en reproducción en el servidor, **When** se abre la aplicación, **Then** el panel queda como hasta ahora.

---

### User Story 2 - Lo que escucho aquí se refleja en mis otros dispositivos sin pisar lo escuchado en ellos (Priority: P1)

Al reproducir un episodio desde cualquier sitio, pasa a ser el episodio en reproducción en todos los dispositivos. Un móvil parado nunca sobrescribe con su posición antigua lo avanzado en otro.

**Why this priority**: Sin publicación no hay nada que restaurar, y hoy un dispositivo en pausa pisa el avance ajeno al pasar a segundo plano.

**Independent Test**: Pausar en la aplicación en 10:00, avanzar en la web hasta 30:00, mandar la aplicación a segundo plano y comprobar que el progreso guardado sigue en 30:00.

**Acceptance Scenarios**:

1. **Given** la aplicación en uso, **When** la persona inicia un episodio desde una tarjeta, una lista, una ficha, favoritos o la cola, **Then** ese episodio pasa a ser el episodio en reproducción.
2. **Given** un episodio en pausa, **When** se reanuda desde el panel, la notificación o los auriculares, aunque la aplicación no esté a la vista, **Then** vuelve a registrarse como episodio en reproducción.
3. **Given** que se cambia varias veces de episodio seguidas, **When** los registros se envían, **Then** el servidor los recibe en el orden en que se pidieron.
4. **Given** un registro que falla, **When** el episodio sigue sonando, **Then** se reintenta; **When** ya está en pausa, **Then** no se reintenta.
5. **Given** un episodio sonando que se sustituye por otro, **When** cambia, **Then** primero se guarda la posición del anterior y el anterior sin terminar queda al principio de «A continuación».
6. **Given** un episodio pausado cuya posición ya está confirmada, **When** la aplicación pasa a segundo plano o se cierra, **Then** no se envía ningún progreso.
7. **Given** un episodio restaurado sin tocar, **When** la aplicación pasa a segundo plano o se cierra, **Then** no se envía ningún progreso.
8. **Given** un envío de progreso que falla, **When** llega la siguiente ocasión de envío, **Then** se reintenta hasta confirmarse.

---

### User Story 3 - Un reproductor parado se pone al día solo (Priority: P2)

Con el episodio en pausa en el móvil, lo escuchado en otro dispositivo aparece al volver a la aplicación, sin tocar nunca lo que está sonando.

**Why this priority**: Cubre el cambio de dispositivo con la aplicación ya abierta, que es habitual.

**Independent Test**: Con la aplicación en primer plano y un episodio en pausa, avanzarlo en la web y comprobar que en 30 s como máximo el panel muestra la nueva posición.

**Acceptance Scenarios**:

1. **Given** un episodio en pausa en 10:00 y otro dispositivo que lo lleva a 30:00, **When** la aplicación vuelve a primer plano o pasan 30 s a la vista, **Then** el panel muestra 30:00 sin iniciar el audio.
2. **Given** que otro dispositivo elige otro episodio, **When** se consulta, **Then** el panel muestra el nuevo en pausa en su posición, sin enviar progreso del anterior.
3. **Given** que el episodio se terminó o quitó en otro dispositivo, **When** se consulta, **Then** el panel queda vacío sin enviar progreso.
4. **Given** audio activo, local o enviado a Cast, o una emisora cargada, **When** llega el momento de consultar, **Then** el reproductor no cambia.
5. **Given** que la persona actúa sobre el reproductor mientras la consulta está en curso, o quedan envíos propios pendientes, **When** llega la respuesta, **Then** se descarta.
6. **Given** que el último envío propio falló y nadie más ha escrito, **When** se consulta, **Then** la posición local no retrocede.
7. **Given** una consulta que falla, **When** ocurre, **Then** el reproductor conserva su estado sin mostrar error.
8. **Given** la aplicación en segundo plano, **When** pasa el tiempo, **Then** no se hacen consultas periódicas.

---

### User Story 4 - Cerrar el episodio no es lo mismo que pararlo (Priority: P2)

Cerrar el reproductor significa «ya no lo estoy escuchando»: el episodio vuelve a la cola. Pasar a la radio, dormirse con el temporizador o perder la sesión no cambia qué episodio se estaba escuchando.

**Why this priority**: Hoy una sola acción de parada sirve para todo y puede quitar episodios de la cola sin que nadie lo pida.

**Independent Test**: Reproducir un episodio, pasar a una emisora, cerrar y reabrir la aplicación y ver el episodio de vuelta; después cerrarlo con el botón del panel y comprobar que queda primero en «A continuación».

**Acceptance Scenarios**:

1. **Given** un episodio cargado, **When** la persona pulsa cerrar en el panel, **Then** se guarda la posición, el panel queda vacío, deja de haber episodio en reproducción y el episodio queda primero en «A continuación».
2. **Given** un dispositivo atrasado que cierra un episodio que ya no es el que está en reproducción, **When** lo cierra, **Then** el episodio en reproducción vigente no cambia.
3. **Given** un episodio cargado, **When** se pasa a una emisora, salta el temporizador de sueño o se produce una parada externa, **Then** se guarda la posición y el episodio sigue siendo el episodio en reproducción; tras el temporizador o la parada externa queda además en pausa en el panel.
4. **Given** un episodio cargado, **When** se cambia de servidor o se cierra la sesión, **Then** se guarda la posición si es posible, el reproductor se vacía y el episodio no se libera.
5. **Given** un episodio que el servidor dio por completado al acercarse al final, **When** la persona lo para o lo cierra, **Then** la aplicación no lo quita de la cola por su cuenta.

---

### User Story 5 - Al terminar un episodio sigue el que toca (Priority: P2)

Cuando un episodio llega al final, se marca como completado y empieza el primero de «A continuación», según la cola que tiene el servidor en ese momento.

**Why this priority**: Evita reproducir una cola desfasada tras cambios hechos en otro dispositivo.

**Independent Test**: Reordenar la cola en la web mientras suena un episodio en la aplicación y comprobar que al terminar suena el nuevo primero, en su posición guardada.

**Acceptance Scenarios**:

1. **Given** un episodio que termina con episodios a continuación, **When** llega el final, **Then** se registra como completado, se quita de la cola y empieza el primero que devuelve el servidor, que pasa a ser el episodio en reproducción.
2. **Given** que el siguiente tiene posición guardada, **When** empieza, **Then** continúa desde ella según las reglas de reanudación vigentes en listas.
3. **Given** que no queda nada a continuación, **When** termina, **Then** el reproductor queda vacío.
4. **Given** que no se puede obtener la cola al terminar, **When** termina, **Then** el reproductor queda vacío sin avanzar con datos antiguos.

---

### User Story 6 - La cola muestra qué suena y qué viene después (Priority: P3)

La vista de cola encabeza con «En reproducción», suene o esté en pausa, y debajo lista «A continuación» numerada.

**Why this priority**: Hace visible el estado sincronizado; la sincronización ya aporta valor sin ella.

**Independent Test**: Con un episodio en reproducción y dos encolados, abrir la cola y ver la cabecera y los puestos 1 y 2; pausar y comprobar que nada se mueve.

**Acceptance Scenarios**:

1. **Given** un episodio en reproducción y dos a continuación, **When** se abre la cola, **Then** aparece el primero bajo «En reproducción» y los otros bajo «A continuación» numerados 1 y 2.
2. **Given** el episodio en reproducción sonando o en pausa, **When** se mira la cola, **Then** sigue en la cabecera, sin asa de arrastre y con reproducir/pausar y quitar.
3. **Given** el episodio en reproducción sin estar cargado en este reproductor (p. ej. suena la radio), **When** se pulsa reproducir en la cabecera, **Then** se reproduce desde su posición guardada.
4. **Given** la cabecera, **When** se pulsa quitar, **Then** el episodio sale de la cola sin volver a «A continuación» y, si estaba cargado, se guarda su posición y se descarga del reproductor.
5. **Given** que solo hay episodio en reproducción, **When** se abre la cola, **Then** se muestra «No hay más episodios en cola».
6. **Given** episodios a continuación, **When** se pulsa «Vaciar cola», **Then** se vacía «A continuación» y el episodio en reproducción se conserva.
7. **Given** la insignia de la cola, **When** se muestra, **Then** cuenta solo los episodios a continuación.
8. **Given** el episodio en reproducción, **When** la persona intenta encolarlo, **Then** ve «Ya está en reproducción» en lugar de la confirmación de encolado.
9. **Given** un cambio de la cola hecho en otro dispositivo, **When** la aplicación lo detecta al consultar, **Then** la vista y la insignia se actualizan.

### Edge Cases

- **Servidor anterior a 0.45.0**: no hay restauración, publicación ni liberación, no se muestran errores y el resto (cola, progreso, auto-avance) funciona como con una cola sin episodio en reproducción. La cola no muestra cabecera «En reproducción» y el episodio activo aparece en la lista como cualquier otro.
- **Sin red al cerrar**: el panel se vacía igualmente; si la liberación no llegó, el episodio puede reaparecer en la siguiente consulta.
- **Registro fallido y pausa inmediata**: una vez en pausa manda el servidor; la siguiente consulta puede sustituir el episodio local.
- **Dos dispositivos sonando a la vez**: el último en iniciar queda como episodio en reproducción; ninguno interrumpe al otro.
- **Marcar como reproducido el episodio cargado en pausa**: deja de ser el episodio en reproducción y la siguiente consulta vacía el panel.
- **Reabrir la actividad con el audio sonando en segundo plano**: se considera audio activo; no se restaura ni se sustituye nada.
- **Datos del programa no disponibles al restaurar**: no se cambia el reproductor y se reintenta en la siguiente consulta.
- **Episodio inexistente al registrarlo**: se ignora sin interrumpir la reproducción ni mostrar error.
- **Eliminar el servidor activo**: la aplicación no se reinicia y sigue conectada al servidor eliminado hasta el siguiente arranque; hasta entonces no se restaura, sincroniza ni publica el episodio en reproducción.

## Requirements *(mandatory)*

### Functional Requirements

#### Restauración

- **FR-001**: Con sesión iniciada, podcasts disponibles y el reproductor vacío, la aplicación MUST mostrar al abrirse o volver a primer plano el episodio en reproducción del usuario en el panel inferior, en pausa.
- **FR-002**: La posición restaurada MUST ser exactamente la guardada, salvo que alcance o supere la duración, en cuyo caso MUST ser 0.
- **FR-003**: Restaurar MUST NOT preparar el audio en el servidor, reproducir, crear notificación multimedia ni servicio en primer plano, ni enviar progreso.
- **FR-004**: Al reproducir un episodio restaurado, la aplicación MUST obtener la fuente (descarga local o servidor) en ese momento y continuar desde la posición mostrada.
- **FR-005**: Sobre un episodio restaurado MUST poderse saltar y cambiar de posición; el cambio MUST guardarse.
- **FR-006**: Las reglas de reanudación actuales MUST seguir aplicándose al reproducir desde listas y al avanzar automáticamente.

#### Sincronización del reproductor parado

- **FR-007**: La aplicación MUST consultar el episodio en reproducción al pasar a primer plano, al reanudarse y cada 30 s mientras esté en primer plano sin audio activo.
- **FR-008**: Una consulta MUST NOT alterar el reproductor si hay audio activo (local o Cast) o una emisora cargada.
- **FR-009**: La respuesta MUST descartarse si el reproductor cambió mientras llegaba o hay envíos propios pendientes.
- **FR-010**: Para el episodio ya cargado, la posición MUST actualizarse solo si el progreso recibido es posterior al último conocido (restauración o respuesta a un envío propio) y la posición difiere.
- **FR-011**: Un episodio distinto MUST sustituir en pausa al cargado; la ausencia de episodio en reproducción MUST vaciar el reproductor. En ambos casos sin enviar progreso.
- **FR-012**: Un fallo de la consulta MUST NOT cambiar nada ni mostrar errores.
- **FR-013**: Cuando la cola haya cambiado en el servidor desde la consulta anterior, la vista de cola y la insignia MUST actualizarse.

#### Publicación y progreso

- **FR-014**: Iniciar o reanudar un episodio desde cualquier origen (tarjeta, lista, cola, auto-avance, panel, notificación, auriculares) MUST registrarlo como episodio en reproducción.
- **FR-015**: Los registros y liberaciones MUST enviarse en orden, uno tras otro; un registro fallido MUST reintentarse mientras el episodio siga sonando y MUST abandonarse al pausar.
- **FR-016**: Al sustituir un episodio, la posición del anterior MUST guardarse antes de registrar el nuevo.
- **FR-017**: El progreso MUST enviarse solo si la posición, el tiempo escuchado o la finalización cambiaron desde el último envío confirmado; un envío no confirmado MUST reintentarse en la siguiente ocasión.
- **FR-018**: Un episodio restaurado MUST considerarse confirmado en su posición inicial.
- **FR-019**: El guardado de progreso MUST NOT depender de que la interfaz esté visible.

#### Cerrar, parar y terminar

- **FR-020**: El cierre explícito del usuario MUST guardar la posición, vaciar el reproductor y liberar el episodio en reproducción solo si sigue siendo ese. Es cierre explícito únicamente el control de cerrar/detener el episodio dentro de la aplicación (panel inferior o reproductor ampliado); el botón «Stop» de la notificación es una parada externa.
- **FR-021**: Pasar a radio, el temporizador de sueño y una parada externa MUST guardar la posición sin liberar el episodio. Tras el temporizador o una parada externa, el episodio MUST quedar cargado en pausa en esa posición, sin sonido, notificación ni servicio en primer plano.
- **FR-022**: Cerrar sesión o cambiar de servidor MUST guardar la posición en el servidor de origen cuando sea posible, vaciar el reproductor y no liberar el episodio. Cuentan como tales activar otro servidor, eliminar el activo o cambiar el email de su cuenta; un rechazo de credenciales o un login fallido MUST NOT vaciar el reproductor.
- **FR-023**: Parar o cerrar MUST NOT quitar episodios de la cola por el hecho de que el servidor los marque completados.
- **FR-024**: Al terminar un episodio, la aplicación MUST registrarlo como completado, quitarlo de la cola y reproducir el primero de la cola devuelta por esa operación; sin siguiente o sin respuesta, MUST dejar el reproductor vacío.
- **FR-025**: Los controles anterior/siguiente de auriculares MUST seguir siendo saltos de tiempo; no se añade «siguiente episodio».

#### Vista de cola

- **FR-026**: La cola MUST mostrar el episodio en reproducción bajo «En reproducción», suene o esté en pausa, con reproducir/pausar y quitar, sin arrastre.
- **FR-027**: Los episodios a continuación MUST mostrarse bajo «A continuación», numerados desde 1 y reordenables; si no hay ninguno pero sí episodio en reproducción, MUST mostrarse «No hay más episodios en cola».
- **FR-028**: La aplicación MUST NOT ocultar de la cola el episodio activo ni alterar su orden por estar sonando.
- **FR-029**: Quitar desde la cabecera MUST retirar el episodio sin devolverlo a la cola y, si está cargado, guardar su posición y descargarlo.
- **FR-030**: «Vaciar cola» MUST conservar el episodio en reproducción.
- **FR-031**: La insignia MUST mostrar el número de episodios a continuación.
- **FR-032**: Si al encolar un episodio resulta que ya es el episodio en reproducción, la aplicación MUST avisar «Ya está en reproducción» en lugar de confirmar el encolado.

#### Compatibilidad

- **FR-033**: Contra un servidor que no ofrece episodio en reproducción, la aplicación MUST omitir restauración, publicación y liberación sin mostrar errores, y MUST volver a usarlas cuando el servidor las ofrezca.

### Key Entities

- **Episodio en reproducción**: como máximo uno por usuario; episodio con su progreso (posición, duración, completado, momento de la última escritura). No forma parte de «A continuación».
- **Cola**: revisión, episodio en reproducción (o ninguno) y lista ordenada «A continuación».
- **Sesión de escucha**: episodio cargado en este dispositivo, tiempo escuchado, último estado confirmado y última versión conocida del progreso.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Al abrir la aplicación con conexión, el episodio dejado en otro dispositivo aparece en el panel en menos de 3 s, en la posición exacta.
- **SC-002**: Continuar en el móvil lo escuchado en otro dispositivo requiere una sola pulsación.
- **SC-003**: En el 100 % de las pruebas, un dispositivo en pausa o restaurado sin interacción no modifica el progreso guardado.
- **SC-004**: Un cambio hecho en otro dispositivo se refleja en un reproductor parado y visible en 30 s como máximo.
- **SC-005**: Ninguna sincronización interrumpe ni altera un audio activo.
- **SC-006**: Ningún episodio sin terminar desaparece de la cola sin que la persona lo pida (salvo el límite de la cola).
- **SC-007**: Contra un servidor anterior, no aparece ningún mensaje de error atribuible a esta funcionalidad.

## Assumptions

- El servidor compatible es TolochaRadio 0.45.0 o posterior; su contrato publicado es la fuente de verdad y, si discrepa de este texto, manda el servidor.
- La vaciada del reproductor al cambiar de servidor afecta a episodios; la radio se comporta como hasta ahora.
- A diferencia de la web, anterior/siguiente no cambian de episodio y las reglas de reanudación de Android no se modifican.
- Fuera de alcance: actualización instantánea por notificación del servidor, control remoto entre dispositivos, sincronización de radio o velocidad y funcionamiento sin conexión.
