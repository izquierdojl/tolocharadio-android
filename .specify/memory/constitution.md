# TolochaRadio Constitution

## Core Principles

### I. Arquitectura MVVM + Clean por Capas

Toda funcionalidad MUST seguir MVVM con separación en 3 capas
dentro del módulo (UI → domain → data).

- `UI`: Composables sin lógica de negocio, estado expuesto vía
  `StateFlow`/`UiState` desde `ViewModel`. ViewModel MUST NOT
  referenciar vistas ni `Context` de Activity.
- `domain`: casos de uso (`UseCase`) puros en Kotlin, sin
  dependencias Android. Reglas de negocio (p. ej. favoritos,
  reintentos, selección de emisora, orden personalizado de
  favoritos, gestión de servidores y credenciales) MUST vivir aquí.
- `data`: repositorios + fuentes (`RemoteDataSource` con Retrofit
  contra `/api/v1`, `LocalDataSource` con Room/DataStore).
  Repositorios MUST exponer `Flow` y ocultar detalles de red/BD
  al dominio.
- Inyección de dependencias con Hilt MUST usarse para ViewModels,
  repositorios y clientes de red/player.
- Modularización pragmática: se empieza con un solo módulo `app`
  organizado por feature espejo de la web (`home/`, `explore/`,
  `favorites/`, `history/`, `customStations/`, `servers/`,
  `settings/`, `player/`); se extrae un módulo Gradle nuevo solo
  cuando un feature tiene API estable, tests propios y ciclo de
  cambio independiente.

Rationale: un streaming necesita testabilidad del player y evolución
sin acoplar UI a red/BD. Clean-lite evita la sobreingeniería de
multi-módulo prematuro y mantiene el principio modular del proyecto.

### II. Stack Kotlin-First, Compose M3 y Media3

Kotlin es el único lenguaje de producción. Java solo se admite en
interoperabilidad de librerías.

- UI MUST construirse con Jetpack Compose + Material Design 3
  (tema, color dinámico, tipografía, dark mode). Queda prohibido
  añadir pantallas nuevas con XML/Views salvo interoperabilidad
  justificada en la PR.
- Reproducción MUST implementarse con `androidx.media3` (ExoPlayer
  + `MediaSessionService`) para background playback, notificación
  multimedia y gestión de foco de audio. Está prohibido usar
  `MediaPlayer` crudo o `VideoView` para el stream principal.
- Red: Retrofit + OkHttp + `kotlinx.serialization` contra el
  backend propio `GET/POST /api/v1/**` (spec OpenAPI 3.1 en
  `GET /api/v1/openapi.json`, Swagger en `GET /api/v1/docs`).
  Autenticación **por servidor**: cada servidor guarda email y
  contraseña (esta cifrada); la app hace login automático
  (`POST /auth/login`) y renueva con refresh rotatorio
  (`POST /auth/refresh`), enviando `Authorization: Bearer` en
  todas las peticiones que lo requieran, incluida la reproducción
  local (proxy y subrecursos HLS). El receptor Chromecast no puede
  enviar cabeceras: para emisoras MUST recibir su URL pública, sin
  `Authorization`. PROHIBIDO poner la credencial en la URL. NO
  existen pantallas de login/registro.
- Actualizaciones desde GitHub Releases (única excepción al
  destino anterior): la app MAY consultar la API pública de
  GitHub (`GET /repos/izquierdojl/tolocharadio-android/releases/latest`)
  y descargar el APK firmado de la release estable para
  auto-actualizarse, por estar distribuida fuera de Play Store.
  Esta consulta MUST hacerse con un cliente de red separado del
  autenticado por servidor y MUST NOT enviar nunca
  `Authorization`, credenciales del servidor ni identificadores
  del usuario o del dispositivo a GitHub ni a ningún otro host
  externo; MUST NOT reutilizar el `OkHttpClient`/interceptor que
  adjunta el `Bearer`. El detalle (frecuencia, integridad e
  instalación) vive en Technology Stack → Seguridad.
- Persistencia local: Room para la lista de servidores
  (`saved_servers`) y snapshot de favoritas/historial/
  custom-stations y de las listas de episodios de podcast (caché
  offline de lectura, vaciada al cambiar de servidor), DataStore para
  ajustes, tema, pantalla de arranque y `baseUrl`; las credenciales
  (email, contraseña, refresh) en `EncryptedSharedPreferences`.
  PROHIBIDO persistir credenciales en claro o registrarlas en logs.
  Imágenes: Coil para `favicon`.
- Concurrencia MUST usar corrutinas + `Flow`; `LiveData`, callbacks
  anidados y `GlobalScope` están prohibidos en código nuevo.
- `minSdk = 26`, `targetSdk` = última estable. Todo código nuevo
  MUST ser null-safe y respetar `compileSdk` declarado en Gradle.

Rationale: Compose M3 acelera UI consistente; Media3 es el estándar
soportado para radio en segundo plano; el servidor autohospedado
exige sesión y el cliente la obtiene con credenciales por servidor
cifradas, sin exponerlas ni pedirlas en cada uso.

### III. Calidad Test-First (NON-NEGOTIABLE)

Tests unitarios son obligatorios. Ninguna PR que añada o cambie
lógica de `domain`, `data` o `ViewModel` puede mergearse sin tests.

- Cobertura mínima exigible: ViewModels, UseCases y Repositorios
  MUST tener tests JUnit + corrutinas (`kotlinx-coroutines-test` +
  Turbine). Se recomienda MockK o Mockito-Kotlin. Los contratos
  DTO del backend (Station, Favorite, HistoryEntry, paginación)
  MUST tener tests de serialización contra ejemplos del OpenAPI.
- Regla Red-Green: el test que reproduce el bug o la regla nueva
  MUST existir y fallar antes del fix/implementación.
- Tests de UI Compose (`composeTestRule`) REQUIRED solo para
  flujos críticos: pantalla unificada de servidor (alta/edición con
  credenciales), explorar con filtros, play/stop, favoritas,
  historial, custom-station, cambio de servidor, estado de error
  con reintento y mini-player persistente.
- Calidad estática REQUIRED en CI: Android Lint + ktlint + Detekt
  sin errores. Warnings nuevos MUST justificarse en la PR.
- Flaky tests MUST ponerse en cuarentena con issue enlazado y
  fix en ≤ 2 sprints; no se permite `@Ignore` sin issue.

Rationale: el streaming falla en red intermitente y ciclos de vida;
sin tests del estado del player y repositorios, cada fix rompe
regresiones silenciosas.

### IV. Streaming Robusto y Manejo de Errores

La app MUST degradarse con elegancia ante fallos de red, stream
caído o interrupciones del sistema. Nunca pantalla negra ni crash
silencioso.

- Todo estado del player MUST modelarse como `UiState` sellado
  (p. ej. `Idle/Buffering/Playing/Paused/Error`) con mensaje
  accionable y botón de reintento.
- Formato de error del backend `{error:{code,message,status,
  details?[{field,message}]}}` MUST mapearse a errores de dominio
  tipados (401/403 → credenciales inválidas o sesión caducada:
  renovar el token y, si falla, re-login con las credenciales
  guardadas sin pedir nada; 404 emisora no encontrada, 409
  conflicto, 422 validación con `details` por campo, 503
  RadioBrowser caído con caché si hay). Mensajes al usuario en
  español, sin filtrar PII ni volcar `message` crudo del servidor
  si es técnico.
  Excepción: un 403 cuyo cuerpo trae un `code` de negocio que
  indica una función desactivada o no permitida (p. ej.
  `SHARING_DISABLED`, `PODCASTS_DISABLED`) no es un fallo de
  credenciales. MUST mapearse a un error de dominio tipado que
  conserve `code`, mostrar su mensaje si no es técnico y MUST NOT
  renovar la sesión ni pedir revisar las credenciales.
- Ante un error de credenciales, la acción de reintento MUST abrir
  la edición del servidor activo; ante un error de red, MUST
  reintentar la carga. Sin pantallas de login.
- Antes de reproducir una emisora dudosa SHOULD consultarse
  `GET /playback/{stationId}/status` (`{id,playable,reason}`) para
  mostrar "no disponible" sin arrancar el player en vano.
  Escuchar vía proxy MUST registrar historial en servidor; el
  historial local es solo caché de lectura. Las escuchas por Cast
  no pasan por el proxy y no se registran en el historial.
- Reintentos MUST usar backoff exponencial con límite y respetar
  `ConnectivityManager`; la app MUST reanudar o pausar según
  preferencia del usuario al recuperar red.
- Foco de audio, llamadas entrantes y Bluetooth MUST pausar/bajar
  volumen según política de Media3; la sesión multimedia MUST
  sobrevivir a rotación y background vía servicio.
- Errores MUST loguearse de forma estructurada (tag + causa +
  `code`/`status` + stationId anonimizado) sin filtrar PII ni
  credenciales. `try/catch` genéricos que tragan excepciones están
  prohibidos.
- APIs públicas de `domain`/`data` MUST documentarse con KDoc
  (contrato, errores posibles, hilos/dispatcher).

Rationale: la propuesta de valor de una radio es continuidad y
feedback claro. Respetar el contrato de errores y el precheck de
playability evita reproductores colgados y sesiones rotas.

### V. Simplicidad Modular (YAGNI)

Se elige la solución más simple que cumpla el caso de uso actual.
Ninguna abstracción sin dos consumidores reales.

- Prohibido introducir multi-módulo Gradle, BaaS, caché offline
  de audio o DRM hasta que una spec aprobada lo exija. El
  servidor ya resuelve catálogo (RadioBrowser + caché), cuentas y
  proxy; el cliente no duplica esa lógica.
- Cada clase/función pública MUST tener un propósito claro y
  KDoc si forma parte de `domain`/`data`. Código muerto MUST
  eliminarse, no comentarse.
- Dependencias nuevas MUST justificarse en la PR (tamaño,
  mantenimiento, alternativa con librerías ya aprobadas).

Rationale: el equipo es pequeño y el backend ya existe y es
self-hosted; el cliente Android debe ser una capa fina de
presentación + player, no un segundo backend.

## Technology Stack, Constraints & Security

Stack canónico (verificado contra `izquierdojl/tolocharadio`):

- Arquitectura: **MVVM + Clean por capas** (descartado MVP legacy
  y MVI puro para v1 por boilerplate innecesario).
- Lenguaje/UI: **Kotlin + Compose + Material3**, dark mode por
  defecto con paleta Tema Tolocha (verde-bosque/ocre-montaña,
  silueta de sierra como emblema). AppCompat/XML solo como legado
  a migrar.
- Player: **Media3 ExoPlayer + MediaSessionService** con
  `DataSource.Factory` autenticada (`Authorization: Bearer` en
  proxy y subrecursos HLS), precheck de `playback/:id/status`.
- Red/BD: **Retrofit + OkHttp + kotlinx.serialization, Coil,
  Room + DataStore, Hilt, Coroutines + Flow**.
- Contrato backend (`/api/v1`, fuente de verdad: `openapi.json`):
  - Sistema: `GET /health`, `GET /config` (`{appName}`) para
    validar una instancia antes de guardarla como servidor.
  - Auth por servidor: `POST /auth/login` (`{email,password}` →
    `{user,accessToken,refreshToken}`) y `POST /auth/refresh`
    (`{refreshToken?}` → tokens). La app NO usa registro,
    recuperación de contraseña, logout ni `/users/me`. Las
    credenciales se guardan por servidor (email y contraseña
    cifrada) y el acceso es automático.
  - Catálogo público: `GET /stations?name&country&language&tag&
    limit&offset&unique` (limit 1–100, default 24, `hasMore`),
    `GET /stations/:id`, `GET /stations/countries|languages|
    tags` para filtros.
  - Modelo `Station`: `{id,name,url,homepage,favicon,country,
    countryCode,language,tags[],codec,bitrate,isSsl,lastCheckOk,
    votes,clickCount,isCustom}`.
    En local, `url` solo se usa vía proxy; Cast la recibe directamente.
  - Favoritos (usuario autenticado): `GET/POST /favorites`, `DELETE
    /favorites/:stationId`, `PUT /favorites/order` (permutación
    exacta de ids para orden personalizado).
  - Historial (usuario autenticado): `GET /history`, `DELETE
    /history`, `DELETE /history/:stationId`.
  - Emisoras personalizadas (usuario autenticado): `GET/POST
    /custom-stations` (`{name(1–256),url HTTP(S)}`), `DELETE
    /custom-stations/:id`.
  - Sugerencias de género (usuario autenticado): `GET/POST
    /suggestions` (`{genre}`), `DELETE /suggestions/:id`.
  - Listas de episodios de podcast (usuario autenticado):
    `GET/POST /podcasts/lists` (`{name(1–100),description?(≤500)}`),
    `GET/PATCH/DELETE /podcasts/lists/:listId`, `POST
    /podcasts/lists/:listId/items`, `DELETE
    /podcasts/lists/:listId/items/:episodeId`, `PUT
    /podcasts/lists/:listId/order` (`{baseRevision,episodeIds}`) y
    `POST /podcasts/lists/:listId/play`. `GET /podcasts/search` y
    `GET /podcasts/top` incluyen `latestEpisodeAt`, `episodeCount` y
    `estimatedFrequency`, que pueden ser nulos.
  - Reproducción (usuario autenticado): `GET /playback/:stationId`
    (stream), `GET /playback/:stationId/status`
    (`{id,playable,reason}`).
  - Errores siempre `{error:{code,message,status,details?}}`.
- Self-hosted: lista de **servidores** (URL, alias, email y
  contraseña cifrada) como unidad de configuración; `baseUrl`
  configurable (BuildConfig por defecto). La app MUST funcionar
  contra cualquier instancia compatible con el OpenAPI 3.1 que
  exija login con email/contraseña.
- Seguridad: HTTPS-only (`cleartextTrafficPermitted=false`);
  credenciales (email, contraseña y refresh token) en
  `EncryptedSharedPreferences`, el token de acceso solo en
  memoria; PROHIBIDO credenciales en logs, URLs o almacenamiento no
  cifrado; `tolocha_tokens` excluido de backup; validación de URL
  de servidor y de custom-station (solo http/https). Sin DRM.
- Destinos externos y actualizaciones: hay exactamente dos
  destinos de red autorizados: (1) la instancia TolochaRadio
  configurada por el usuario (con su autenticación por servidor)
  y (2), solo para comprobar/descargar actualizaciones, la API
  pública de GitHub Releases del repositorio oficial y el enlace
  de descarga de su asset APK, sin token, sin `Authorization` y
  sin datos personales. Ningún otro destino externo está
  autorizado sin enmendar esta constitución. La comprobación de
  actualizaciones MUST limitarse al arranque en frío (como mucho
  una vez al día, y solo si la preferencia en Ajustes está
  activada) y a la acción manual del usuario desde «Acerca de»;
  MUST NOT hacerse en segundo plano con la app cerrada. Ante
  fallo de red, respuesta mal formada o límite de la API, la
  comprobación automática MUST ser silenciosa y la manual MUST
  mostrar un error accionable en español. La descarga del APK
  MUST arrancar solo tras una acción explícita del usuario (que
  MUST ver antes el tamaño), con progreso y cancelación;
  MUST NOT precargarse ni instalarse nunca de forma silenciosa:
  la confirmación final es siempre la del instalador del sistema
  Android. Antes de abrir el instalador la app MUST verificar el
  SHA-256 del APK descargado contra el `digest` publicado por
  GitHub para ese asset; si el digest falta o no coincide, MUST
  NOT instalar (borrar la descarga y avisar). El único permiso
  adicional autorizado es `REQUEST_INSTALL_PACKAGES`, con el
  único propósito de instalar esas actualizaciones firmadas;
  si falta, la app MUST guiar al usuario a concederlo en los
  ajustes de Android una sola vez. Los textos de privacidad de
  Ajustes y «Acerca de» MUST describir esta consulta a GitHub.
  Solo cuentan las releases estables (no pre-releases ni
  borradores) y solo se ofrece una versión estrictamente mayor
  que la instalada.
- Rendimiento: arranque en frío < 2s en gama media, paginación
  con `hasMore` (no cargar 100 de golpe salvo caso justificado),
  StrictMode en debug, liberar player al detener la reproducción.
- Calidad: **JUnit + Turbine + MockK, Compose Test, Detekt +
  ktlint + Android Lint, GitHub Actions CI** (obligatorio).

## Development Workflow & Quality Gates

- Flujo: ramas `feature/*` desde `main`, PR pequeña y revisable.
  Cada PR MUST enlazar spec/issue y verificar esta constitución.
- Gates de merge (todos REQUIRED): compilación Gradle OK, tests
  unitarios OK, Detekt/ktlint/Android Lint sin errores, y al menos
  1 aprobación. CI (GitHub Actions) MUST ejecutar estos 4 gates.
- Paridad de secciones con la app web (fuente: `apps/web/src/
  App.tsx` + `pages/`): la navegación Android MUST ofrecer las
  mismas secciones de contenido. En radio: `Explorar`, `Favoritos`,
  `Historial` y `Mis emisoras`. En podcast: `Inicio`, `Descubrir`,
  `Suscripciones`, `Cola` y `Listas` (que agrupa las listas fijas
  `Favoritos` y `Descargas` y las listas personalizadas de la
  cuenta). `Configuración` y
  `Servidores` MUST seguir accesibles, pero desde el menú de
  hamburguesa de la cabecera, no desde la barra inferior. NO
  existen `Login`/`Registro`/`Perfil`: las credenciales se
  configuran en el formulario de servidor y la sesión es
  automática. El acceso al contenido requiere al menos un servidor
  con credenciales; sin servidores se muestra la
  bienvenida/formulario. Nombres de ruta y orden del menú SHOULD
  espejar la web en las secciones de contenido (`/explorar,
  /favoritos, /historial, /mis-emisoras`).
- Dirección UX estilo Pocket Casts con M3: `NavigationBar`
  inferior reservada a destinos de contenido (radio: Explorar,
  Favoritos, Historial, Mis emisoras; podcast: Inicio, Descubrir,
  Suscripciones, Cola, Listas), `StationCard`/`StationListItem`
  con favicon (Coil) + país/idioma/tags, toggle vista lista/grid,
  `EmptyState` dedicados, `FavoriteButton` omnipresente, y
  reproductor flotante persistente (mini-player sobre la bottom bar
  + full-player en bottom sheet) que no se interrumpe al navegar —
  equivalente al `PlayerBar`+Zustand de la web llevado a
  `MediaSessionService`.
- Cabecera superior: MUST mostrar como acciones directas solo el
  selector `Radio | Podcasts` (si el servidor ofrece podcasts) y
  `Cast`, además del logotipo y el acceso al menú de hamburguesa.
  El temporizador de apagado, `Servidores` y `Configuración` MUST
  agruparse en ese menú; `Descargas` MUST NOT figurar en él ni en
  Configuración, porque se accede solo desde la lista fija de
  `Listas`. La cabecera MUST adaptarse a anchos
  estrechos y tamaños de letra grandes sin solapar ni recortar
  elementos; si el logotipo completo no cabe, MUST reducirse al
  emblema sin perder el acceso a las acciones.
- El menú de hamburguesa MUST estar disponible en las pantallas con
  cabecera compartida, cerrarse al elegir una opción y no
  interrumpir la reproducción. `Configuración` y `Servidores` MUST
  NOT ocupar un destino de la barra inferior.
- Versionado: SemVer para releases (`versionName`), `versionCode`
  incremental. Migraciones Room probadas. Versionado del
  contrato: si el OpenAPI sube minor breaking, la app MUST
  declararlo en release notes.
- Observabilidad mínima: crash reporting y eventos de player
  (play/error/buffer) REQUIRED antes de release pública; sin
  telemetría invasiva (principio web: sin seguimiento).
- Documentación: README con cómo compilar/probar y cómo apuntar
  a una instancia (servidores), KDoc en APIs públicas de
  `domain`/`data`, y ADRs breves (player, auth por servidor, BD).

## Governance

La constitución es vinculante y prevalece sobre prácticas
informales. Toda PR y revisión MUST verificar el cumplimiento de
los 5 principios y de los Quality Gates.

- Enmiendas: cualquier cambio requiere PR con justificación,
  impacto de migración y actualización de versión según SemVer
  de gobernanza (MAJOR = eliminación/redefinición incompatible,
  MINOR = principio/sección nueva o guía ampliada,
  PATCH = aclaraciones o redacción).
- Cumplimiento: el revisor puede bloquear el merge por violación
  constitucional; las excepciones MUST registrarse como deuda
  con issue y fecha de revisión (máx. 2 sprints).
- Guía runtime: esta constitución es la fuente de verdad; las
  plantillas `spec/plan/tasks` la leen en cada comando. El
  contrato OpenAPI del backend (`/api/v1/openapi.json`) es la
  fuente de verdad para DTOs y códigos de error.

**Version**: 3.3.1 | **Ratified**: 2026-09-04 | **Last Amended**: 2027-01-02
