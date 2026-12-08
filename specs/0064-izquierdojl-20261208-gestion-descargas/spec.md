# Feature Specification: Apartado de gestión de descargas

**Feature Branch**: `0064-izquierdojl-20261208-gestion-descargas`

**Created**: 2026-12-08

**Status**: Done (2026-12-08; todo verificado)

**Input**: User description: "Crear un apartado de archivos descargados para poder eliminarlos o gestionarlos directamente."

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Ver lo descargado y cuánto ocupa (Priority: P1)

La persona usuaria abre «Descargas» desde el menú de hamburguesa y ve en un solo sitio los episodios descargados, en curso y fallidos, con su título, programa, tamaño y estado, además del espacio total que ocupan.

**Why this priority**: Hoy no hay forma de saber qué hay descargado sin recorrer los programas uno a uno. Es la base del resto de acciones.

**Independent Test**: Descargar dos episodios de programas distintos, abrir «Descargas» y comprobar que aparecen ambos con sus datos y que el total coincide con la suma.

**Acceptance Scenarios**:

1. **Given** episodios descargados de varios programas, **When** abre «Descargas», **Then** ve cada uno con título, programa, tamaño y estado, del más reciente al más antiguo, y el espacio total ocupado.
2. **Given** ninguna descarga, **When** abre «Descargas», **Then** ve un estado vacío que explica cómo descargar un episodio.
3. **Given** una descarga en curso, **When** observa la lista, **Then** ve su progreso actualizarse y pasar a descargada al terminar, sin salir de la pantalla.
4. **Given** el dispositivo sin conexión, **When** abre «Descargas», **Then** la lista, los datos de cada episodio y el total se muestran igualmente.

---

### User Story 2 - Eliminar descargas (Priority: P1)

La persona usuaria libera espacio eliminando una descarga, varias seleccionadas o todas.

**Why this priority**: Es la necesidad principal de la petición.

**Independent Test**: Con tres descargas, eliminar una, después seleccionar y eliminar las otras dos, y comprobar que desaparecen los archivos y baja el total.

**Acceptance Scenarios**:

1. **Given** una descarga completada, **When** la elimina y confirma, **Then** desaparece de la lista, se borra su archivo, se actualiza el total y el episodio figura como no descargado en el resto de la app.
2. **Given** varias descargas, **When** selecciona algunas y las elimina, **Then** una única confirmación indica cuántas son y cuánto espacio liberan, y solo se borran las seleccionadas.
3. **Given** varias descargas, **When** elige «Eliminar todas» y confirma, **Then** la lista queda vacía.
4. **Given** una confirmación abierta, **When** la cancela, **Then** no se borra nada.
5. **Given** una descarga en curso, **When** la elimina, **Then** se cancela la transferencia y no queda ningún archivo parcial.

---

### User Story 3 - Reproducir y reintentar (Priority: P2)

La persona usuaria reproduce un episodio descargado desde la lista y reintenta las descargas que han fallado.

**Why this priority**: Completa la gestión, pero ambas acciones ya se pueden hacer desde la ficha del programa.

**Independent Test**: Sin conexión, reproducir un episodio desde «Descargas». Con conexión, reintentar una descarga fallida y comprobar que se completa.

**Acceptance Scenarios**:

1. **Given** un episodio descargado y sin conexión, **When** pulsa reproducir, **Then** suena el archivo local y aparece el mini-reproductor.
2. **Given** una descarga fallida y con conexión, **When** pulsa reintentar, **Then** vuelve a descargarse y muestra el progreso.
3. **Given** una descarga cuyo archivo se borró fuera de la app, **When** abre «Descargas», **Then** aparece como fallida, no suma espacio y permite reintentar o eliminar.

---

### Edge Cases

- Eliminar el episodio que se está reproduciendo desde su archivo local: la confirmación lo advierte; al confirmar, la reproducción se detiene sin error ni cierre inesperado y la posición de escucha se conserva.
- Reproducir un archivo descargado sin poder consultar la posición guardada: empieza por el principio y esa sesión no modifica la posición del servidor.
- Reintentar sin conexión, sin espacio o con el episodio retirado del origen: se muestra un mensaje claro en español y la entrada permanece.
- Tamaño total desconocido durante una descarga: se muestra progreso indeterminado.
- La retención automática elimina una descarga con la pantalla abierta: la lista y el total se actualizan.
- Descargas de un servidor distinto del activo: se listan indicando su servidor y se pueden eliminar, pero no reproducir ni reintentar hasta activarlo.
- Dos servidores con episodios que comparten identificador: cada descarga pertenece solo a su servidor y nunca se confunden.
- Descargas hechas antes de esta función, sin datos guardados y sin conexión: se listan con un nombre genérico, fecha y tamaño, y se pueden eliminar.
- Servidor eliminado de la app: sus descargas siguen listadas y se pueden eliminar.
- Muchas descargas o letra grande: la lista se desplaza y las acciones siguen accesibles.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: La app MUST ofrecer un apartado «Descargas» accesible desde el menú de hamburguesa y desde la sección Descargas de Configuración, sin añadir destinos a la barra inferior.
- **FR-002**: El acceso del menú MUST estar disponible cuando el servidor activo ofrece podcasts o cuando hay descargas en el dispositivo, también sin conexión.
- **FR-003**: El apartado MUST listar las descargas completadas, en curso y fallidas con título, programa, tamaño y estado, ordenadas de la más reciente a la más antigua.
- **FR-004**: El apartado MUST mostrar el espacio total ocupado por las descargas.
- **FR-005**: Los datos necesarios para identificar cada descarga MUST estar disponibles sin conexión.
- **FR-006**: La lista MUST reflejar los cambios de progreso y estado sin que la persona recargue la pantalla.
- **FR-007**: La persona MUST poder eliminar una descarga, una selección o todas, siempre tras una confirmación que indique cuántas son y el espacio que liberan.
- **FR-008**: Eliminar MUST borrar el archivo o cancelar la transferencia, y actualizar el estado del episodio en toda la app.
- **FR-009**: La persona MUST poder reproducir un episodio descargado del servidor activo desde la lista, usando el archivo local.
- **FR-010**: La persona MUST poder reintentar una descarga fallida del servidor activo.
- **FR-011**: La app MUST detectar los archivos que ya no existen y mostrar esas descargas como fallidas.
- **FR-012**: Cada descarga MUST quedar asociada al servidor del que procede.
- **FR-013**: Las descargas existentes antes de esta función MUST conservarse y poder gestionarse.
- **FR-014**: Los fallos MUST comunicarse en español con una acción posible, sin exponer credenciales ni direcciones de descarga.
- **FR-015**: Si al reproducir un archivo descargado no se puede conocer la posición guardada, la app MUST NOT sobrescribirla: no envía progreso mientras dure esa sesión de escucha.

### Key Entities

- **Descarga**: copia local de un episodio. Tiene servidor de origen, episodio, estado (en curso, completada, fallida), tamaño, fecha y archivo.
- **Datos del episodio descargado**: título y programa que permiten identificarlo sin conexión.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: La persona llega a la lista de descargas en 2 toques desde cualquier pantalla con cabecera.
- **SC-002**: Eliminar todas las descargas requiere como máximo 3 acciones dentro del apartado.
- **SC-003**: El total mostrado coincide con la suma de los archivos descargados en el 100 % de los casos.
- **SC-004**: Con 100 descargas, la lista se muestra en menos de 1 segundo.
- **SC-005**: Sin conexión, el 100 % de las descargas completadas del servidor activo se pueden reproducir y todas se pueden eliminar.

## Assumptions

- Solo se descargan episodios de podcast; la radio queda fuera.
- «Gestionar» comprende ver, reproducir, eliminar, reintentar y consultar el espacio. Compartir, exportar o mover archivos queda fuera.
- La retención automática sigue configurándose en Configuración y no cambia.
- No se añaden descargas automáticas ni ordenación o filtros configurables.
- Las descargas anteriores sin servidor conocido se atribuyen al servidor activo al actualizar la app.
- Las descargas anteriores pueden mostrarse sin el nombre del programa, porque no se guardó y no se puede recuperar.
- La función es propia del dispositivo y no se sincroniza con el servidor ni con la web.
- La escucha de una sesión iniciada sin conocer la posición guardada no se registra; guardar el progreso en el dispositivo queda fuera.
