# Contract: interfaces internas de la feature

Contratos entre capas (MVVM + Clean, Principio I). Firmas orientativas en
Kotlin: fijan responsabilidades y testabilidad, no los cuerpos. Los nombres
de fichero/paquete se ajustan a la estructura existente (`feature/updates`,
`domain/updates`, `data/...`).

## domain/updates

```kotlin
/** Release estable candidata (ver data-model.md). */
data class VersionRelease(
    val tag: String,
    val version: String,
    val apkUrl: String,
    val sizeBytes: Long,
    val digestSha256: String?,
)

/** Normalización y comparación puras X.Y.Z (D3). */
object VersionComparison {
    fun normalizar(etiqueta: String): String?        // "v1.31.0" -> "1.31.0"; "1.0" -> "1.0.0"
    fun esMayor(candidata: String, instalada: String): Boolean
}

/** Decisión pura del throttle automático. */
object UpdateCheckDecider {
    fun debeComprobar(ahoraMs: Long, ultimoMs: Long, automatico: Boolean): Boolean
}
```

## data — repositorio y servicios (interfaces; implementaciones tras ellas)

```kotlin
/** Consulta de la última release. Devuelve null ante cualquier fallo (D9). */
interface GithubReleasesSource {
    suspend fun ultimaReleaseEstable(): VersionRelease?
}

/** Descarga del APK a caché con progreso; calcula el SHA-256 en el stream. */
interface UpdateDownloader {
    fun descargar(url: String, destino: File): Flow<ProgresoDescarga>
    // ProgresoDescarga: Bytes(bytes, total) | Terminado(file, sha256Hex) | Fallo(causa)
}

/** Instalación vía sistema (D4). Sin Context de Activity fuera de data. */
interface UpdateInstaller {
    fun puedeInstalar(): Boolean
    fun pedirPermiso()
    fun abrirInstalador(apk: File)
}
```

## feature/updates — controlador singleton

```kotlin
@Singleton
class AppUpdateController /* deps: source, downloader, installer, prefs,
                             buildInfo, dispatcher (tests) */ {
    val state: StateFlow<UpdateUiState>
    val manualError: StateFlow<String?>  // error de la manual, solo «Acerca de»

    suspend fun checkAutomatic()        // arranque/primer plano; silencioso (FR-001, bug 0069)
    fun lanzarComprobacionAutomatica()  // dispara checkAutomatic en el scope de app
    suspend fun checkManual()           // desde «Acerca de»; no sella el plazo (FR-002)
    fun descartarAhora()                // oculta el banner en la sesión
    suspend fun descartarVersion()      // persiste dismissedTag
    fun actualizar()                    // permiso -> descarga -> verify -> install
    fun cancelarDescarga()
    suspend fun setAutoCheck(activado: Boolean)
}
```

- `actualizar()` es no-op si ya hay operación en curso (reentrada).
- Si falta el permiso, `actualizar()` llama a `pedirPermiso()` y no descarga;
  al volver el usuario pulsa de nuevo (sin reanudar, clarification 2026-12-12).
- En builds de depuración (`buildInfo.isDebug`) todas las operaciones de
  comprobación son no-op silencioso (FR-011).

## Persistencia (InstancePrefs, DataStore)

```kotlin
val autoCheckUpdates: Flow<Boolean>        // defecto true
val lastUpdateCheckMs: Flow<Long>          // defecto 0
val dismissedUpdateVersion: Flow<String?>  // defecto null
suspend fun setAutoCheckUpdates(Boolean)
suspend fun setLastUpdateCheckMs(Long)
suspend fun setDismissedUpdateVersion(String?)
```

## Superficies Android

- `AndroidManifest.xml`: `<uses-permission android:name="android.permission.REQUEST_INSTALL_PACKAGES"/>`
  y `provider` de `FileProvider` con autoridad `${applicationId}.fileprovider`.
- `res/xml/file_paths.xml`: `<cache-path name="actualizacion" path="actualizacion/"/>`.
- `.github/workflows/release.yml`: publicar además el asset `tolocharadio.apk`.
