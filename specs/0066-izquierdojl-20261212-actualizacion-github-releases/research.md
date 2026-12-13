# Research: Actualización desde GitHub Releases (0066)

Investigación previa al plan. Cada decisión cita la evidencia del repo
(fichero:línea) o de Tolochatracks; las alternativas descartadas quedan
registradas para revisión.

## D1. Motor de descarga: streaming propio con OkHttp (no DownloadManager)

- **Decisión**: descargar el APK con el `OkHttpClient` sin autenticar,
  escribiendo en `cacheDir/actualizacion/update.apk`, calculando el SHA-256
  (`MessageDigest`) sobre el mismo stream que escribe el fichero, exponiendo
  progreso como `Flow` y cancelando el `Job` (borrado del parcial al cancelar,
  fallar o no coincidir la huella).
- **Rationale**: paridad con el procedimiento ya verificado en Tolochatracks.
  El APK aquí (~24 MB en `v1.30.0`) es pequeño y la descarga solo ocurre en
  primer plano tras «Actualizar». Se testea con fakes sin sistema.
- **Alternativas consideradas**:
  - Reutilizar `DownloadManager` como en `data/repo/DownloadsRepo.kt:315-334`:
    su destino es `setDestinationInExternalFilesDir(DIRECTORY_PODCASTS)` (mal
    sitio para un APK), su `DownloadCompleteReceiver` (spec 0064) recibiría
    ids ajenos y habría que discriminarlos, el hash se calcularía después
    releyendo el fichero, y el sondeo de progreso es el patrón de episodios
    (pensado para descargas largas en segundo plano). Sobredimensionado (YAGNI).
  - Descargar vía `Retrofit` con `@Streaming`: innecesario; OkHttp directo da
    el mismo control de bytes sin tipos de respuesta grandes en memoria.

## D2. Cliente de GitHub: Retrofit + OkHttp limpio y separado, sin auth ni logging

- **Decisión**: instancia Retrofit con `baseUrl = "https://api.github.com/"`,
  un `OkHttpClient` nuevo **sin** `AuthInterceptor`, **sin**
  `TokenAuthenticator` y **sin** `HttpLoggingInterceptor`, con un único
  interceptor que fija `User-Agent: TolochaRadio`. Reutiliza `TolochaJson`
  (`core/network/RetrofitFactory.kt:14-19`, `ignoreUnknownKeys = true`).
  Constantes owner/repo junto a las de `AppInfoModule`
  (`di/AppInfoModule.kt:15-17` ya define `REPOSITORY_URL`).
- **Rationale**: `AuthInterceptor` (`core/network/AuthInterceptor.kt:12-21`)
  adjunta el `Bearer` a *toda* petición de su cliente sin mirar host/ruta;
  reutilizar `RetrofitFactory.create` filtraría el token del servidor del
  usuario a `api.github.com`, violando la constitución v3.2.0 (Principio II y
  Technology Stack → Seguridad). La API de GitHub exige `User-Agent`.
- **Alternativas consideradas**:
  - Cliente OkHttp a pelo + parseo manual: más código y peor testeo que un
    DTO de Retrofit con el `Json` tolerante ya existente.
  - Token de GitHub en la app: secreto en el APK; innecesario (60 req/h por IP
    sobran con el throttle de 6 h, verificado en el análisis).

## D3. Comparación de versiones: función pura en `domain`

- **Decisión**: en `domain/updates`, `VersionRelease` (modelo) y funciones
  puras `normalizarVersion`/`esVersionMayor`: quitar `v`/`V` inicial, cortar
  en `-`/`+`, admitir 1–3 componentes numéricos rellenando con ceros
  (`"1.0"` → `1.0.0`, porque el `versionName` local por defecto es `"1.0"`,
  ver `app/build.gradle.kts:36-49`), inválido → `null`. La versión instalada
  se inyecta desde `AppBuildInfo.versionName` (patrón ya usado por
  `SettingsViewModel`, spec 0033).
- **Rationale**: los tags de CI son `X.Y.Z` limpios
  (`.github/workflows/release.yml:51`), pero la instalada puede ser `"1.0"`;
  comparar por `versionCode` es imposible (la API no publica el de la release
  y aquí `versionCode = GITHUB_RUN_NUMBER`).
- **Alternativas consideradas**: comparar solo la etiqueta exacta (falla con
  `"1.0"`); depender de `PackageManager` en el controlador (menos testeable y
  rompe el patrón `AppBuildInfo`).

## D4. Instalación: FileProvider + intents del sistema desde el contexto de aplicación

- **Decisión**: permiso `REQUEST_INSTALL_PACKAGES` en el manifest; proveedor
  `androidx.core.content.FileProvider` con autoridad
  `${applicationId}.fileprovider` y `res/xml/file_paths.xml` con
  `<cache-path name="actualizacion" path="actualizacion/"/>` (hoy no existe
  ningún `FileProvider` en el repo). Un `UpdateInstaller` en `data` con
  `@ApplicationContext` expone: `puedeInstalar()` →
  `PackageManager.canRequestPackageInstalls()`; `pedirPermiso()` →
  `ACTION_MANAGE_UNKNOWN_APP_SOURCES` con `package:<applicationId>`;
  `abrirInstalador(file)` → `ACTION_VIEW` con
  `application/vnd.android.package-archive` +
  `FLAG_GRANT_READ_URI_PERMISSION` + `FLAG_ACTIVITY_NEW_TASK`.
- **Rationale**: el instalador del sistema es el único camino posible sin
  privilegios; la confirmación final es del sistema (FR-007). Lanzar con
  `NEW_TASK` desde la aplicación funciona cuando la app está en primer plano
  (la acción nace de un toque del usuario); se verificará en dispositivo
  (quickstart). Aísla Android tras una interfaz, como exige el Principio I
  (el ViewModel nunca recibe el `Context` de Activity).
- **Alternativas consideradas**:
  - Pasar el `Context` de Activity hasta el ViewModel: prohibido por la
    constitución I.
  - Canal/plataforma estilo Tolochatracks (`MainActivity` + intents): en
    Kotlin nativo no hace falta MethodChannel; basta el wrapper de `data`.

## D5. Estado y disparadores: controlador singleton (patrón de la casa)

- **Decisión**: `AppUpdateController` `@Singleton` en `feature/updates` con
  `StateFlow<UpdateUiState>` (mismo patrón que `PlaybackProfileController`,
  `feature/player/PlaybackProfileController.kt:17-25`, ya inyectado en
  `SettingsViewModel`). Recibe repositorio de actualizaciones, instalador,
  `InstancePrefs`, `AppBuildInfo` y un `CoroutineDispatcher` inyectable para
  tests. Disparadores:
  - **Arranque y primer plano (bug 0069)**: `MainActivity.onStart` lo inyecta
    y lanza `lanzarComprobacionAutomatica()` en el scope de aplicación sin
    esperar (fire-and-forget con captura total de errores). Así cubre tanto el
    arranque en frío como la vuelta desde Home u otra app, y una recreación de
    la Activity no cancela la comprobación a medias. No bloquea la UI.
  - **Manual**: `SettingsViewModel` delega en el controlador para
    «Comprobar ahora», el interruptor de Ajustes y el estado del diálogo.
  - **Banner**: en la `Column` del `bottomBar` de `TolochaNavGraph`
    (`core/ui/navigation/TolochaNavGraph.kt:258-282`), justo sobre
    `TolochaMiniPlayer`. Se muestra solo si hay versión disponible no
    descartada y **no** aplica el diferido: full-player de radio abierto
    (`PlayerViewModel.fullPlayerVisible`, `feature/player/PlayerViewModel.kt:113`),
    full-player de episodio abierto (estado local `episodeFullPlayer` del
    grafo, `TolochaNavGraph.kt:437`) ni Cast conectado
    (`CastPlayerManager.isCastConnected`, expuesto vía `PlayerViewModel.castState`).
    El diálogo de progreso/cancelación solo se abre al pulsar «Actualizar».
- **Rationale**: un único dueño del estado sirve al banner (shell), a Ajustes
  y a «Acerca de» sin duplicar comprobaciones; la guarda de reentrada del
  controlador cubre el doble toque banner/Acerca de (FR de edge cases).
- **Alternativas consideradas**:
  - Estado en cada ViewModel: el shell no tiene ViewModel propio hoy y habría
    que sincronizar dos fuentes.
  - `Application.onCreate`: solo cubre el arranque del proceso, no la vuelta a
    primer plano con el proceso vivo (el caso que fallaba en el bug 0069).

## D6. Persistencia: tres claves tolerantes en `InstancePrefs` (DataStore)

- **Decisión**: en `data/local/InstancePrefs.kt` (patrón de claves existente,
  `:232-251`): `update_auto_check` (boolean, defecto `true`),
  `update_last_check_ms` (long, defecto `0` = nunca) y
  `update_dismissed_version` (string etiqueta `vX.Y.Z`, defecto `null`).
  Solo se sella `update_last_check_ms` cuando la comprobación **automática
  recibe respuesta** (bug 0069: la manual ya no lo escribe); un fallo de red
  no lo toca.
- **Rationale**: datos no sensibles (no van a `EncryptedSharedPreferences`, que
  la constitución reserva a credenciales); lectura tolerante como el resto de
  la clase (valor ausente/inválido → defecto, sin romper el arranque).
- **Alternativas consideradas**: `SharedPreferences` aparte (duplicar store);
  guardar dentro de Room (sin tabla: es configuración, no dominio persistente).

## D7. Publicación: asset estable además del versionado en el workflow

- **Decisión**: en `.github/workflows/release.yml`, tras renombrar
  (`:111-114`), copiar también `tolocharadio.apk` y añadirlo a `files:`
  (`:116-128`), conservando `tolocharadio-vX.Y.Z.apk`. `make_latest: true` ya
  está puesto, así que `/releases/latest` es el canal estable correcto.
- **Rationale**: decisión de clarificación 2026-12-12; paridad con el asset
  estable ya probado de Tolochatracks y enlace directo
  `releases/latest/download/tolocharadio.apk` de regalo.
- **Alternativas consideradas**: solo nombre versionado deducido de la
  etiqueta (descartado en clarify); renombrar en exclusiva (rompe enlaces
  existentes).

## D8. Builds de depuración: sin oferta de actualización

- **Decisión**: añadir `isDebug: Boolean` a `AppBuildInfo`, poblado en
  `AppInfoModule` desde `BuildConfig.DEBUG` (hoy `buildType` es un texto,
  `di/AppInfoModule.kt:28`); el controlador ignora frío y manual si es debug.
- **Rationale**: FR-011 — una build firmada con la clave debug no puede
  instalar la APK publicada y el instalador la rechazaría con un error
  confuso. Reutiliza la información de build ya inyectada en vez de leer
  `BuildConfig` disperso.
- **Alternativas consideradas**: comparar el texto `buildType` (frágil);
  ofrecer igualmente y asumir el rechazo del sistema (descartado en spec).

## D9. Errores, límites y observabilidad

- **Decisión**: toda respuesta no válida (HTTP ≠ 2xx, 403/429 por límite,
  JSON sin asset estable, etiqueta no normalizable) se mapea a «sin
  resultado»: silencioso en automático, mensaje en español solo en manual.
  La `digest` del asset llega como `sha256:<hex>` (verificado en la release
  `v1.30.0`); comparación en minúsculas sobre el resumen calculado en D1.
  Logs estructurados con tag de actualización y solo `code`/`status`, sin
  URLs con token ni datos personales (Principio IV).
- **Rationale**: la API sin token admite 60 req/h por IP (verificado); con
  throttle de 6 h + manuales del usuario sobra (4 consultas/día como mucho), y
  un IP compartida (NAT) con limite agotado degrada como «sin respuesta»,
  nunca como error visible.
- **Alternativas consideradas**: publicar también `.sha256` como asset y
  descargarlo (segunda petición; el `digest` ya viene en la misma respuesta —
  queda como rescate futuro si GitHub dejara de emitirlo, igual que en
  Tolochatracks); mostrar el `Retry-After` (ruido innecesario en UI).
