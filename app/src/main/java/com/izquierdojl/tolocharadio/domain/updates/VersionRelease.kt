package com.izquierdojl.tolocharadio.domain.updates

/**
 * Release estable candidata a actualización (spec 0066, FR-003).
 *
 * Inmutable y construida por la capa `data` solo cuando la respuesta de
 * GitHub contiene todos los campos obligatorios; cualquier campo mal
 * formado produce ausencia de release (`null`), nunca una instancia parcial.
 *
 * @property tag Etiqueta publicada (`tag_name`), p. ej. `"v1.31.0"`.
 * @property version Tripleta normalizada `X.Y.Z` derivada de [tag].
 * @property apkUrl URL de descarga del asset estable `tolocharadio.apk`.
 * @property sizeBytes Tamaño anunciado del APK (0 si la API no lo declara).
 * @property digestSha256 Huella SHA-256 hex del APK según el `digest`
 * publicado, sin el prefijo `sha256:`; `null` si la API no la declara, en
 * cuyo caso la descarga se considera no verificable y no se instala (FR-006).
 */
data class VersionRelease(
    val tag: String,
    val version: String,
    val apkUrl: String,
    val sizeBytes: Long,
    val digestSha256: String?,
)
