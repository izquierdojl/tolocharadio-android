# Contract: API pública de GitHub Releases (consumida)

Contrato externo que la app consume. Es la única interfaz de red nueva de la
feature; lo fija la constitución v3.2.0 (Technology Stack → Seguridad).

## Endpoint

```http
GET https://api.github.com/repos/izquierdojl/tolocharadio-android/releases/latest
User-Agent: TolochaRadio
Accept: application/vnd.github+json
```

- Sin token y **sin** `Authorization` (cliente separado, sin el interceptor
  que adjunta el `Bearer` del servidor del usuario).
- `/releases/latest` excluye por construcción borradores y pre-releases:
  solo releases estables, que es el canal deseado.
- Límite sin token: 60 peticiones/hora por IP; con el throttle de 6 h para
  la comprobación automática sobra (4/día como máximo). Un 403/429 se trata
  como «sin respuesta».

## Campos utilizados de la respuesta

Solo se leen estos campos (el resto se ignora vía `Json(ignoreUnknownKeys)`):

| Campo JSON | Uso |
|-----------|-----|
| `tag_name` | Etiqueta de la release (`vX.Y.Z`); se normaliza a tripleta (D3) |
| `assets[]` (filtrar `name == "tolocharadio.apk"`) | Asset estable publicado además del versionado (clarification 2026-12-12) |
| `assets[].browser_download_url` | URL de descarga del APK (redirige al almacenamiento de GitHub; HTTPS) |
| `assets[].size` | Tamaño anunciado al usuario antes de descargar |
| `assets[].digest` | Huella publicada `sha256:<hex>` para verificar la descarga |

Si falta el asset de nombre estable, o cualquier campo imprescindible es
inválido, la respuesta se descarta entera (modo automático: silencio; modo
manual: aviso de falta de conexión).

## Descarga del APK

- `GET` a `browser_download_url` con el mismo cliente sin autenticar,
  siguiendo redirecciones (las resuelve OkHttp por defecto).
- Debe hacerse solo tras la acción explícita «Actualizar» del usuario,
  mostrando progreso y permitiendo cancelar (FR-005).
- La huella se calcula durante la descarga y se compara con `digest`:
  sin digest o con digest distinto ⇒ no se abre el instalador (FR-006).

## Errores

| Situación | Automático | Manual |
|-----------|-----------|--------|
| Sin red / timeout | Silencio, no consume plazo | Aviso en español |
| HTTP 403/429 (límite) | Silencio, no consume plazo | Aviso en español |
| HTTP 5xx / JSON mal formado | Silencio, no consume plazo | Aviso en español |
| Release ≤ instalada | Nada | «Ya estás en la última versión» |

Nunca se envían credenciales, tokens, identificadores del dispositivo ni
datos personales; la petición solo identifica el repositorio buscado.
