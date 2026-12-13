# Implementation Plan: Actualización desde GitHub Releases

**Branch**: `0066-izquierdojl-20261212-actualizacion-github-releases` | **Date**: 2026-12-12 | **Spec**: [spec.md](./spec.md)

**Input**: Feature specification from `/specs/0066-izquierdojl-20261212-actualizacion-github-releases/spec.md`

## Summary

Añadir a TolochaRadio Android la auto-actualización desde GitHub Releases
(mismo procedimiento ya verificado en tolochatracks): comprobación de la
última release estable al arrancar o volver a primer plano (máx. 1 cada 6 h,
desactivable; revisado por el bug 0069) y manual desde «Acerca de», aviso no
bloqueante con diferido durante full-player/Cast,
descarga del APK dentro de la app con progreso/cancelación y verificación
SHA-256 contra el `digest` publicado, e instalación con el instalador del
sistema Android. Sin token y sin enviar nunca el `Bearer` del servidor a
GitHub (cliente de red separado). Decisiones completas en
[research.md](./research.md); contratos en [contracts/](./contracts/).

## Technical Context

**Language/Version**: Kotlin (JVM 17), como el resto del módulo `app`

**Primary Dependencies**: las ya presentes, sin ninguna nueva (Principio V):
Retrofit + OkHttp + kotlinx.serialization (cliente GitHub separado),
DataStore (preferencias), Compose Material 3 (banner/diálogos), Hilt
(controlador singleton). SHA-256 con `java.security.MessageDigest`.

**Storage**: DataStore `tolocha_prefs` (3 claves nuevas en `InstancePrefs`) y
fichero temporal `cacheDir/actualizacion/update.apk`. Sin Room ni migración.

**Testing**: JUnit + Turbine + MockK (obligatorios por Principio III):
comparador/parseo puros, controlador con fakes, preferencias e instalador tras
interfaces; gates `assembleDebug`, `testDebugUnitTest`, `detekt ktlintCheck
lintDebug` en CI como el resto del repo.

**Target Platform**: Android, `minSdk 26`, `targetSdk`/`compileSdk 37`
(verificado en `app/build.gradle.kts`).

**Project Type**: App Android de un solo módulo (`app`), MVVM + Clean por capas.

**Performance Goals**: la comprobación al abrir no bloquea el arranque (se
lanza sin esperar); arranque en frío < 2 s (objetivo de la constitución) sin
cambios; descarga solo bajo demanda (~24 MB por release publicada).

**Constraints**: HTTPS-only (`usesCleartextTraffic=false` ya declarado); sin
credenciales fuera de la instancia del usuario; permiso
`REQUEST_INSTALL_PACKAGES` solo para esta feature; confirmación de instalación
siempre del sistema (sin instalación desatendida).

**Scale/Scope**: ~1 petición/día/dispositivo en automático; asset publicado
estable `tolocharadio.apk` además del versionado `tolocharadio-vX.Y.Z.apk`.

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

Evaluada contra `.specify/memory/constitution.md` **v3.2.0** (enmendada en
esta misma rama para declarar este destino externo):

| Principio / gate | Estado | Nota |
|------------------|--------|------|
| I. MVVM + Clean (`ui → domain → data`), Hilt, VM sin `Context` de Activity | ✅ Pasa | Comparador y decisión de throttle puros en `domain/updates`; fuentes e instalador en `data`; controlador singleton en `feature/updates` expuesto como `StateFlow` (patrón `PlaybackProfileController`); el `Context` de aplicación queda confinado en `data` |
| II. Kotlin + Compose M3 + Media3; red Retrofit/OkHttp/serialization; HTTPS-only; sin credenciales en claro/logs/URLs | ✅ Pasa | UI en Compose; cliente GitHub separado **sin** `AuthInterceptor`/`TokenAuthenticator` ni logging de cabeceras (la constitución v3.2.0 lo exige expresamente); `Authorization` nunca sale hacia GitHub |
| II (excepción v3.2.0). Destinos externos: solo la instancia del usuario + GitHub Releases (consulta ≤1 cada 6 h al abrir o volver a primer plano si la preferencia está activa + manual; sin segundo plano) | ✅ Pasa | Es exactamente el comportamiento especificado (FR-001/002/008/009, revisado por el bug 0069); límite sin token 60 req/h/IP verificado |
| III. Tests obligatorios domain/data/ViewModel (Red-Green), gates CI | ✅ Pasa | Plan de tests en quickstart: comparador, parseo con fixture, controlador con Turbine/fakes, ausencia de `Authorization` en el cliente nuevo; gates del repo sin cambios |
| IV. Errores tipados en español, logs sin PII, degradación elegante | ✅ Pasa | Automático silencioso ante fallo/límite; manual y descarga con mensaje accionable en español; logs solo con `code`/`status` |
| V. Simplicidad (YAGNI): sin multi-módulo, sin dependencias nuevas injustificadas | ✅ Pasa | **Cero dependencias nuevas**: OkHttp/Retrofit/serialization/DataStore ya están; SHA-256 de la JDK |
| Seguridad: `REQUEST_INSTALL_PACKAGES` único permiso adicional, solo para instalar actualizaciones firmadas; verificación SHA-256 previa (falla seguro sin digest) | ✅ Pasa | Declarado en v3.2.0; el flujo no reanuda solo tras conceder el permiso (clarify 2026-12-12) |
| Versionado SemVer / `versionCode` incremental | ✅ Pasa | Se compara por `versionName` normalizado (los tags de CI son `X.Y.Z` limpios); no se toca el workflow de versionado, solo se añade el asset estable |

**Resultado pre-diseño y post-diseño: PASS sin violaciones.** No se requiere
entrada en Complexity Tracking.

## Project Structure

### Documentation (this feature)

```text
specs/0066-izquierdojl-20261212-actualizacion-github-releases/
├── plan.md
├── research.md          # Phase 0 output (decisiones D1-D9)
├── data-model.md        # Phase 1 output
├── quickstart.md        # Phase 1 output (validación)
├── contracts/           # Phase 1 output
│   ├── github-releases-api.md
│   └── internal-interfaces.md
└── tasks.md             # Phase 2 output (/speckit-tasks)
```

### Source Code (repository root)

```text
app/src/main/
├── AndroidManifest.xml                       (modificar: permiso + FileProvider)
├── res/xml/file_paths.xml                    (nuevo: cache-path actualizacion/)
└── java/com/izquierdojl/tolocharadio/
    ├── domain/updates/
    │   ├── VersionRelease.kt                 (modelo + DTO→dominio tolerante)
    │   ├── VersionComparison.kt              (normalizar/comparar puros)
    │   └── UpdateCheckDecider.kt             (throttle puro)
    ├── data/
    │   ├── local/InstancePrefs.kt            (modificar: 3 claves + flows)
    │   ├── updates/
    │   │   ├── GithubReleasesSource.kt       (Retrofit sin auth + UA; DTO)
    │   │   ├── UpdateDownloader.kt           (OkHttp streaming + SHA-256)
    │   │   └── UpdateInstaller.kt            (intents + FileProvider)
    │   └── remote/dto/GithubReleaseDto.kt    (respuesta API, campos mínimos)
    ├── feature/updates/
    │   ├── AppUpdateController.kt            (@Singleton, StateFlow sellado)
    │   └── UpdateBanner.kt                   (banner + diálogo progreso/cancelar)
    ├── feature/settings/
    │   ├── SettingsViewModel.kt              (modificar: delegar estado/acciones)
    │   └── SettingsScreen.kt                 (modificar: interruptor + Acerca de)
    ├── core/ui/navigation/TolochaNavGraph.kt (modificar: banner sobre mini-player)
    ├── core/util/AppBuildInfo.kt             (modificar: isDebug)
    ├── di/AppInfoModule.kt                   (modificar: isDebug=+constantes repo)
    │   └── UpdatesModule.kt                  (nuevo: @Binds de las 3 interfaces de updates)
    └── MainActivity.kt                       (modificar: disparo en arranque frío)
app/src/test/… (seguido de la estructura existente)
├── domain/updates/VersionComparisonTest.kt
├── data/updates/ (parseo DTO, ausencia de Authorization, downloader)
└── feature/updates/AppUpdateControllerTest.kt (+ Settings si aplica)
.github/workflows/release.yml                 (modificar: asset estable)
docs/RELEASE.md, README.md, docs/instalacion.md (modificar: asset y auto-update)
```

**Structure Decision**: un solo módulo `app` (Principio I/V), siguiendo el
espejo por feature ya existente: el modelo y las reglas puras a
`domain/updates`, las fuentes Android/red a `data/updates` (+ DTO en
`data/remote/dto` como el resto de DTOs), el estado compartido a
`feature/updates` como controlador singleton (precedente:
`PlaybackProfileController`), y la UI en el shell/Ajustes existentes. Sin
módulos Gradle nuevos.

## Complexity Tracking

Sin violaciones de la constitución: no aplica.
