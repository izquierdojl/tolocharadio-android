# Tasks: Actualización desde GitHub Releases

**Input**: Design documents from `/specs/0066-izquierdojl-20261212-actualizacion-github-releases/`

**Prerequisites**: plan.md (required), spec.md (required), research.md, data-model.md, contracts/, quickstart.md

**Tests**: Incluidos por mandato de la constitución (Principio III: tests
obligatorios en domain/data/ViewModel, regla Red-Green) y del plan/quickstart.
Cada historia lleva primero sus tests (deben fallar) y después la
implementación que los hace pasar.

**Organization**: tareas agrupadas por user story de la spec, en orden de
prioridad. Fase 1 (setup Android) y Fase 2 (fundamentos) bloquean a todas las
historias. El MVP es la User Story 1 completa.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: ejecutable en paralelo (ficheros distintos, sin dependencias pendientes)
- **[USn]**: historia a la que pertenece (solo en fases de historia)

**Path conventions**: módulo único `app` (ver plan.md → Project Structure).

---

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: superficie Android necesaria para la instalación con el instalador del sistema (research D4)

- [X] T001 [P] Crear `app/src/main/res/xml/file_paths.xml` con `<cache-path name="actualizacion" path="actualizacion/"/>` para el futuro `FileProvider`
- [X] T002 Añadir a `app/src/main/AndroidManifest.xml` el permiso `REQUEST_INSTALL_PACKAGES` y el `provider` `FileProvider` con autoridad `${applicationId}.fileprovider` referenciando `file_paths.xml` (tras T001)

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: modelo puro, persistencia, DTO tolerante y fuente GitHub sin autenticar; sin esto ninguna historia puede construirse

**⚠️ CRITICAL**: No user story work can begin until this phase is complete

- [X] T003 [P] Crear test Red-Green del comparador en `app/src/test/java/com/izquierdojl/tolocharadio/domain/updates/VersionComparisonTest.kt` (casos de data-model.md `VersionRelease.version`: `v1.31.0`, `"1.0"`→`1.0.0`, sufijos `-`/`+`, inválido→`null`, mayor/igual/menor) y debe fallar al no existir la implementación
- [X] T004 Crear `app/src/main/java/com/izquierdojl/tolocharadio/domain/updates/VersionRelease.kt`, `VersionComparison.kt` y `UpdateCheckDecider.kt` implementando: el campo data-model.md `VersionRelease.tag`, el campo data-model.md `VersionRelease.version` (normalización D3), el campo data-model.md `VersionRelease.apkUrl`, el campo data-model.md `VersionRelease.sizeBytes` y el campo data-model.md `VersionRelease.digestSha256` (construcción tolerante: campo mal formado → `null`), más el throttle puro (1/día, sellado solo con respuesta)
- [X] T005 [P] Añadir a `app/src/main/java/com/izquierdojl/tolocharadio/data/local/InstancePrefs.kt` la clave del campo data-model.md `UpdatePreferences.autoCheck` (defecto `true`), la clave del campo data-model.md `UpdatePreferences.lastCheckMs` (defecto `0`, inválido→`0`) y la clave del campo data-model.md `UpdatePreferences.dismissedTag` (defecto `null`), con flows y setters tolerantes como el resto de la clase
- [X] T006 [P] Añadir `isDebug: Boolean` a `app/src/main/java/com/izquierdojl/tolocharadio/core/util/AppBuildInfo.kt` y poblarlo en `app/src/main/java/com/izquierdojl/tolocharadio/di/AppInfoModule.kt` desde `BuildConfig.DEBUG`, actualizando los tests existentes que construyan `AppBuildInfo` en `app/src/test/`
- [X] T007 Crear en `app/src/test/java/com/izquierdojl/tolocharadio/data/updates/` el test de parseo del DTO con fixture de respuesta real de la API: asset estable encontrado; sin `tolocharadio.apk`, sin `browser_download_url`, tag inválido o HTTP 403/429 → `null` sin lanzar; y debe fallar antes de la implementación
- [X] T008 Crear `app/src/main/java/com/izquierdojl/tolocharadio/data/remote/dto/GithubReleaseDto.kt` y `app/src/main/java/com/izquierdojl/tolocharadio/data/updates/GithubReleasesSource.kt` con Retrofit contra `https://api.github.com/` usando un `OkHttpClient` nuevo **sin** `AuthInterceptor`, `TokenAuthenticator` ni logging de cabeceras, `User-Agent: TolochaRadio` y `TolochaJson`, mapeando la respuesta al `VersionRelease` de data-model.md (asset `tolocharadio.apk` exacto)
- [X] T009 Añadir al test de T007 la aserción de que la petición construida por el cliente de `GithubReleasesSource` no contiene cabecera `Authorization` (guardia de la constitución v3.2.0 / hallazgo D2 del análisis)

---

## Phase 3: User Story 1 - Actualizar la app sin salir de ella (Priority: P1)

**Goal**: comprobación automática en arranque en frío → banner no bloqueante → descarga con progreso/cancelación y verificación SHA-256 → instalador del sistema.

**Independent Test**: con una release estable más nueva que la instalada, la app muestra el banner al abrir en frío; «Actualizar» descarga dentro de la app (progreso + cancelar), verifica la huella y abre el instalador del sistema; tras confirmar, la app queda en la versión nueva con los datos intactos. Sin red: sin avisos ni errores al abrir. (quickstart.md, pasos 1-5 y 8)

- [X] T010 [P] [US1] Crear el test Red-Green del descargador en `app/src/test/java/com/izquierdojl/tolocharadio/data/updates/UpdateDownloaderTest.kt` (progreso del campo data-model.md `UpdateDownload.bytesDownloaded`, progreso del campo data-model.md `UpdateDownload.totalBytes`, cancelación borrando el parcial del campo data-model.md `UpdateDownload.file`, huella del campo data-model.md `UpdateDownload.sha256Hex` coincidente y no coincidente) y debe fallar antes de la implementación
- [X] T011 [US1] Crear `app/src/main/java/com/izquierdojl/tolocharadio/data/updates/UpdateDownloader.kt` con streaming OkHttp sin autenticar hacia el destino del campo data-model.md `UpdateDownload.file` (`cacheDir/actualizacion/update.apk`), progreso del campo data-model.md `UpdateDownload.bytesDownloaded`, progreso del campo data-model.md `UpdateDownload.totalBytes`, huella del campo data-model.md `UpdateDownload.sha256Hex` calculada con `MessageDigest("SHA-256")` alimentado en el mismo stream que escribe el fichero, y `Flow` de progreso cancelable que borra el parcial al cancelar o fallar (research D1)
- [X] T012 [P] [US1] Crear `app/src/main/java/com/izquierdojl/tolocharadio/data/updates/UpdateInstaller.kt` con `@ApplicationContext`: `puedeInstalar()` vía `canRequestPackageInstalls()`, `pedirPermiso()` vía `ACTION_MANAGE_UNKNOWN_APP_SOURCES` con `package:<applicationId>`, y `abrirInstalador()` vía `FileProvider` + `ACTION_VIEW` (`application/vnd.android.package-archive`, `FLAG_GRANT_READ_URI_PERMISSION`, `FLAG_ACTIVITY_NEW_TASK`)
- [X] T013 [P] [US1] Crear el test Red-Green del controlador en `app/src/test/java/com/izquierdojl/tolocharadio/feature/updates/AppUpdateControllerTest.kt` con fakes de fuente/descargador/instalador y Turbine: arranque en frío sin red = `Idle` silencioso y sin sellar fecha; con respuesta = sella fecha y pasa a `Available`; descarga cancelada/fallida borra parcial y no abre instalador; digest distinto o ausente no abre instalador; sin permiso deriva a ajustes y no descarga; build debug = no-op; y debe fallar antes de implementar T014
- [X] T014 [US1] Crear `app/src/main/java/com/izquierdojl/tolocharadio/feature/updates/AppUpdateController.kt` como `@Singleton` con `StateFlow<UpdateUiState>` (patrón `PlaybackProfileController`), dispatcher inyectable para tests, `checkOnColdStart()` (respeta `UpdateCheckDecider` y la preferencia, silencioso ante fallos) y flujo `actualizar()`/`cancelarDescarga()` con guarda de reentrada: permiso → descarga → verificación → `UpdateInstaller`; y crear `app/src/main/java/com/izquierdojl/tolocharadio/di/UpdatesModule.kt` con los `@Binds` de las interfaces `GithubReleasesSource`, `UpdateDownloader` y `UpdateInstaller` a sus implementaciones (módulo abstracto, patrón de `di/ShortcutsModule.kt`)
- [X] T015 [US1] Crear `app/src/main/java/com/izquierdojl/tolocharadio/feature/updates/UpdateBanner.kt` con el banner no modal (versión + tamaño + «Actualizar») y el diálogo de descarga (progreso + «Cancelar»), consumiendo `AppUpdateController.state`
- [X] T016 [US1] Modificar `app/src/main/java/com/izquierdojl/tolocharadio/core/ui/navigation/TolochaNavGraph.kt` para alojar el banner sobre `TolochaMiniPlayer` en la `Column` del `bottomBar`, visible solo si la versión no está descartada y no aplica el diferido de FR-004 (full-player de radio vía `PlayerViewModel.fullPlayerVisible`, full-player de episodio abierto, ni Cast conectado vía `castState`)
- [X] T017 [US1] Modificar `app/src/main/java/com/izquierdojl/tolocharadio/MainActivity.kt` para inyectar `AppUpdateController` y lanzar `checkOnColdStart()` en `lifecycleScope` durante `onCreate` sin await ni bloqueo del arranque

---

## Phase 4: User Story 2 - Comprobar manualmente si hay versión nueva (Priority: P2)

**Goal**: «Comprobar ahora» desde «Acerca de», independiente de preferencia y throttle, con los tres resultados visibles.

**Independent Test**: pulsar «Comprobar ahora» muestra versión disponible con tamaño, «Ya estás en la última versión» o aviso de falta de conexión en español, con estado de carga mientras consulta. (quickstart.md, pasos 5 y 7)

- [X] T018 [US2] Ampliar `app/src/test/java/com/izquierdojl/tolocharadio/feature/updates/AppUpdateControllerTest.kt` con casos de comprobación manual (Turbine): disponible aun con throttle vigente o preferencia desactivada; al día → `UpToDate`; sin red → `Error` visible en español; manual durante reproducción solo afecta a «Acerca de»; deben fallar antes de implementar T019
- [X] T019 [US2] Añadir `checkManual()` a `app/src/main/java/com/izquierdojl/tolocharadio/feature/updates/AppUpdateController.kt` (mismo sellado de fecha solo con respuesta que el automático; en build debug permanece sin oferta según FR-011)
- [X] T020 [US2] Modificar `app/src/main/java/com/izquierdojl/tolocharadio/feature/settings/SettingsViewModel.kt` para exponer el `state` del controlador y delegar `checkManual()`/`actualizar()` sin referencias a `Context` de Activity
- [X] T021 [US2] Modificar `app/src/main/java/com/izquierdojl/tolocharadio/feature/settings/SettingsScreen.kt` y el diálogo «Acerca de» (`AppInfoDialog` en `core/ui/components/`) para añadir el botón «Comprobar ahora» con estados de carga/al-día/sin-conexión/disponible (versión + tamaño) y actualizar el texto de privacidad mencionando la consulta a GitHub, conforme a la constitución

---

## Phase 5: User Story 3 - Controlar los avisos de actualización (Priority: P3)

**Goal**: interruptor de comprobación automática en Ajustes y acciones «Ahora no» / «No avisar de esta versión».

**Independent Test**: preferencia desactivada ⇒ cero consultas automáticas en arranques en frío; «Ahora no» oculta el aviso solo en la sesión; «No avisar…» persiste la etiqueta y suprime el banner solo para esa versión. (quickstart.md, pasos 2, 6 y 7)

- [X] T022 [US3] Ampliar `app/src/test/java/com/izquierdojl/tolocharadio/feature/updates/AppUpdateControllerTest.kt` con casos de descarte y preferencia: preferencia desactivada = cero consultas automáticas; «Ahora no» vuelve a `Idle` sin persistir; «No avisar de esta versión» persiste `dismissedTag` y no reanuncia esa versión pero sí una posterior; cambiar el interruptor persiste `autoCheck`; deben fallar antes de implementar T023
- [X] T023 [US3] Añadir a `app/src/main/java/com/izquierdojl/tolocharadio/feature/updates/AppUpdateController.kt` los métodos `descartarAhora()`, `descartarVersion()` y `setAutoCheck(Boolean)` escribiendo en `InstancePrefs` (el campo data-model.md `UpdatePreferences.autoCheck` y el campo data-model.md `UpdatePreferences.dismissedTag`), manteniendo la guarda de que una versión descartada sigue visible vía comprobación manual/`Available` en «Acerca de» pero no como banner
- [X] T024 [US3] Modificar el banner en `app/src/main/java/com/izquierdojl/tolocharadio/feature/updates/UpdateBanner.kt` para incluir las acciones «Ahora no» y «No avisar de esta versión» junto a «Actualizar», respetando el diferido de FR-004
- [X] T025 [US3] Añadir en `app/src/main/java/com/izquierdojl/tolocharadio/feature/settings/SettingsScreen.kt` la sección «Actualizaciones» con el interruptor «Comprobar actualizaciones al abrir la app» (defecto activado, texto explicativo de la consulta a GitHub y su límite diario), conectado al `SettingsViewModel` de T020/T023

---

## Phase 6: Polish & Cross-Cutting Concerns

**Purpose**: publicación del asset estable, documentación y verificación completa con los gates del repo

- [X] T026 [P] Modificar `.github/workflows/release.yml` para copiar también `tolocharadio.apk` junto a `tolocharadio-vX.Y.Z.apk` y publicar ambos assets (`make_latest: true` ya está; el controller localiza el APK por el nombre estable exacto)
- [X] T027 [P] Actualizar `docs/RELEASE.md`, `README.md` y `docs/instalacion.md` describiendo el doble asset, la comprobación de actualizaciones desde GitHub (máx. 1/día, desactivable, sin datos personales) y que las versiones anteriores a 0066 deben instalar manualmente la primera versión con actualizador
- [X] T028 Ejecutar `./gradlew testDebugUnitTest detekt ktlintCheck lintDebug assembleDebug` y corregir todo lo que reporten (gates obligatorios de CI) sin deshabilitar reglas
- [X] T029 Ejecutar la validación manual completa de `quickstart.md` en emulador o dispositivo con build firmada con el keystore de release (incluido conceder el permiso de instalación, cancelar una descarga y comprobar que los datos persisten tras actualizar) y anotar el resultado en la descripción de la PR/commit cuando se pida — **verificación manual en dispositivo PENDIENTE de ejecutar por el usuario tras la publicación de la release (2026-12-12); gates automáticos en verde, código implementado**

---

## Dependencies & Execution Order

- **Phase 1 (Setup)** → habilita T012 (instalador) y la publicación de `file_paths.xml`; sin dependencias.
- **Phase 2 (Foundational)** bloquea todo: T004 (dominio) tras T003; T008/T009 tras T007; T005 y T006 son paralelas a T004.
- **Phase 3 (US1)** depende de Phase 2 completa: T011 tras T010; T014 tras T013 + T011/T012; T015–T017 sobre T014.
- **Phase 4 (US2)** depende de T014 (controlador) y reutiliza sus fakes/tests; puede ir tras US1.
- **Phase 5 (US3)** depende de T014/T016 (banner) y de T020/T021 (Ajustes/Acerca de); tras US2.
- **Phase 6 (Polish)** al final; T026/T027 son paralelas entre sí y no bloquean el código, pero T026 debe estar mergeada antes de publicar la primera release con actualizador.

```text
Phase1 ─┐
        ├─► Phase2 ─► US1 (MVP) ─► US2 ─► US3 ─► Polish
T005/T006 paralelas dentro de Phase 2 · T010/T012 paralelas en US1 · T026/T027 paralelas en Polish
```

### Parallel Execution Examples

- **US1**: T010 (tests descargador) y T012 (instalador) en paralelo tras Phase 2.
- **Phase 2**: T005 (`InstancePrefs`) y T006 (`AppBuildInfo.isDebug`) en paralelo con T004.
- **Polish**: T026 (workflow) y T027 (docs) en paralelo.

## Implementation Strategy

- **MVP**: Phase 1 + Phase 2 + User Story 1 (US1) entregan el flujo completo
  de actualización automática; validable con quickstart pasos 1-5.
- **Incremental**: US2 añade la comprobación manual en «Acerca de»; US3 añade
  control de avisos (interruptor y descartes); Polish publica el asset estable
  y cierra con gates y verificación en dispositivo.
- **Independencia**: cada fase de historia compila y testea por sí sola sobre
  el controlador de la fase anterior, sin reescribirla (solo se le añaden
  métodos).

## Validation

- Total de tareas: 29 (Setup 2 · Foundational 7 · US1 8 · US2 4 · US3 4 · Polish 4)
- Cobertura FR: FR-001→T014/T017, FR-002→T019/T021, FR-003→T004/T008/T026,
  FR-004→T015/T016/T024, FR-005→T011/T015, FR-006→T011/T014, FR-007→T012/T014,
  FR-008→T008/T009/T021/T027, FR-009→T005/T023/T025, FR-010→T013 (fallos
  silenciosos), FR-011→T006/T014.
- Campos constreñidos de data-model.md citados explícitamente: `VersionRelease.*`
  en T004, `UpdatePreferences.*` en T005/T023, `UpdateDownload.*` en T010/T011.
