# Research: compartir episodios y podcasts

## Origen del enlace
- **Decisión**: `PodcastSummary.link`, filtrado.
- **Motivo**: decisión de producto (opción A). El servidor lo devuelve en sus resúmenes de programa (`toSummary`) y puede ser nulo.
- **Descartado**: ficha en la instancia propia (revela el servidor y exige cuenta); página pública nueva (cambia el backend); `feedUrl` (puede llevar claves).

## Programa desconocido o incompleto
- En favoritos, cola o listas el programa puede ser `null`; desde descargas el reproductor recibe un resumen mínimo (`feedUrl` vacío, sin `link`).
- **Decisión**: en ese caso usar la suscripción en memoria y, si no está, `EpisodesRepo.detail(podcastId)` con límite de 2 s. Si falla, compartir con lo que haya.
- **Descartado**: compartir solo el título (no identifica el programa); consultar siempre (espera innecesaria).

## Filtro del enlace
- **Decisión**: aceptar solo http/https con host, sin usuario en la URL, distinto de `feedUrl` y con host distinto del servidor activo.
- **Límite conocido**: no se detecta una clave incluida en la ruta o consulta de la web que publique el propio programa.

## Mecanismo de interfaz
- **Decisión**: `LocalShare` + `ShareViewModel`, igual que `LocalAddToList`.
- **Descartado**: pasar callbacks por todas las pantallas; ampliar `EpisodeActionsViewModel`, que ya acumula responsabilidades.

## Ubicación en la ficha de episodio
- **Decisión**: icono junto al título.
- **Motivo**: la fila de acciones tiene hasta 9 botones de 38 dp; otro no cabría en 360 dp de ancho.

## Lugares sin botón
Cola, descargas y filas de la vista previa no tienen menú ni ficha. Un episodio de cola o descargas se puede compartir desde el reproductor al reproducirlo.

---

# Entrega 2: enlaces compartidos

## Disponibilidad
- **Decisión**: añadir `podcastSharing` a `features` y a `PodcastCapabilities`; usar la caché de sesión de `SystemRepo`, con límite de 2 s si no hay dato. Error o ausencia = modo solo texto.
- **Motivo**: el cambio de servidor reinicia el proceso, así que la caché no sobrevive a otro servidor.
- **Límite**: si el servidor se actualiza con la app abierta, se ve al reiniciarla o al refrescar capacidades.

## Base de la URL
- **Decisión**: la base con la que se construyó Retrofit, sin `api/v1/`.
- **Motivo**: es la URL configurada y garantiza que el enlace apunta al servidor que creó la clave.
- **Descartado**: leer `InstancePrefs.baseUrl` al crear; el formulario de alta la cambia sin reiniciar la red.

## Errores
- **Decisión**: variante de `safeCall` que, ante 403, 404 y 409 con cuerpo de error, devuelve `DomainError.Rejected(code, message)`. El 401 sigue el flujo habitual y, si no se recupera, ofrece revisar el servidor. El 422 muestra el texto genérico, porque su mensaje puede ser técnico (constitución IV). El trato del 403 se apoya en la enmienda 3.3.1.
- **Motivo**: `mapHttpError` descarta hoy `message` en 403 y 404, y presenta el 403 como fallo de credenciales (`SHARING_DISABLED` se confundiría).
- **Descartado**: cambiar el mapeo global, que afecta a toda la app.

## Posición inicial
- **Decisión**: si el episodio es el cargado en `EpisodeSessionCoordinator`, tomar su posición al abrir el diálogo, en segundos enteros. Con 0 no se ofrece.

## Estado del diálogo y doble toque
- **Decisión**: estado en `ShareViewModel` (ámbito de actividad); solo se admite confirmar desde «eligiendo», y mientras crea no se puede cerrar.
- **Motivo**: sobrevive al giro sin guardar la clave en disco. Si muere el proceso, el enlace queda en la lista.

## Red privada
- **Decisión**: comprobación sobre el texto del host, sin resolver DNS: `localhost`, `.local`, nombres sin punto, 127/8, 10/8, 172.16/12, 192.168/16, 169.254/16, `::1`, `fc00::/7`, `fe80::/10`.
- **Límite**: un dominio que resuelva a una IP privada no se detecta.

## Copiar
- **Decisión**: portapapeles de Compose, como en el resto de la app; aviso propio solo por debajo de Android 13.

## Enmienda de la constitución (3.3.1, aplicada el 2027-01-02)
- **Dónde**: principio IV, tras el mapeo de errores del backend. Versión 3.3.0 → 3.3.1 (PATCH, aclaración).
- **Texto**: «Excepción: un 403 cuyo cuerpo trae un `code` de negocio que indica una función desactivada o no permitida (p. ej. `SHARING_DISABLED`, `PODCASTS_DISABLED`) no es un fallo de credenciales. MUST mapearse a un error de dominio tipado que conserve `code`, mostrar su mensaje si no es técnico y MUST NOT renovar la sesión ni pedir revisar las credenciales.»
- **Impacto**: sin migración; el 403 sin código de ese tipo se comporta como hasta ahora.
