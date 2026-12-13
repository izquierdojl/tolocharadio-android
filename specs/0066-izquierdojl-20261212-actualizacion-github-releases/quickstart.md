# Quickstart: Actualización desde GitHub Releases (0066)

Guía de validación de la feature. No es el código: los pasos ejecutables son
tests y comprobaciones manuales con una build firmada como las releases.

## Prerrequisitos

- Rama `0066-izquierdojl-20261212-actualizacion-github-releases`.
- Para la prueba manual de instalación: una build **release firmada con el
  mismo keystore que publica** (`docs/RELEASE.md` §3-5) y un dispositivo o
  emulador. Una build debug no puede instalar la APK publicada (FR-011: la
  propia feature ni siquiera lo ofrece en debug).
- Para que exista algo que ofrecer: una release estable en GitHub con el
  asset estable. Comprobar con:

```bash
gh release view --json tagName,assets --jq '.assets[].name'
# debe listar tolocharadio-vX.Y.Z.apk y tolocharadio.apk
```

## Tests automáticos (regla Red-Green, gates CI)

```bash
./gradlew testDebugUnitTest
./gradlew detekt ktlintCheck lintDebug assembleDebug
```

Casos mínimos que deben existir y pasar (ver `contracts/internal-interfaces.md`):

1. `VersionComparison`: `"v1.31.0"`, `"1.0"` → `1.0.0`, sufijos `-rc1`/`+build`
   ignorados, no numérico → `null`; mayor/igual/menor contra la instalada.
2. Parseo tolerante del JSON de la release: fixture con respuesta real;
   sin asset `tolocharadio.apk`, sin `browser_download_url` o tag inválido
   → `null` sin lanzar.
3. `AppUpdateController` (Turbine + fakes): throttle dentro/fuera de plazo;
   automático sin red = silencio y **no** sella fecha; manual sin red = error
   visible (o aviso conservado + error) y **no** sella fecha; manual correcta
   no consume el plazo automático; una cancelación tras publicar el aviso no
   deja la fecha sellada sin banner; «No avisar de esta versión» solo suprime
   esa etiqueta; cancelar borra el parcial y no abre el instalador; digest
   distinto o ausente no abre el instalador; sin permiso deriva a ajustes y
   **no** reanuda solo; build debug = no-op.
4. Ningún cliente de GitHub lleva cabecera `Authorization` (test del
   interceptor/cliente: la petición construida no contiene esa cabecera).

## Validación manual en dispositivo/emulador

Sustituye `X` por una versión instalada anterior a la última release:

1. Instala una build firmada de versión anterior (p. ej. la build con la que
   pruebas es `0.0.1` firmada con el keystore de release) y abre la app:
   con la preferencia activada por defecto, aparece el banner con la versión
   nueva y el tamaño (sin bloquear el arranque). Repite saliendo a Home y
   volviendo a la app: la comprobación también se dispara al volver a primer
   plano (bug 0069), con un máximo de una consulta cada 6 h.
2. «Ahora no»: el banner desaparece en la sesión y reaparece al volver a abrir
   la app cuando vence el plazo de 6 h o tras una comprobación manual (que ya
   no consume ese plazo).
3. «Actualizar» sin permiso concedido: Android abre sus ajustes de
   «Permitir instalar»; concede y vuelve: **nada se descarga solo**; pulsa
   «Actualizar» de nuevo y la descarga muestra progreso; cancela a mitad y
   comprueba que no queda parcial en `cache/actualizacion/`.
4. Repite «Actualizar» hasta el final: se abre el instalador del sistema,
   confirma, la app se actualiza y conserva servidores, credenciales,
   favoritos, historial y descargas (primera vez puede aparecer el análisis
   de Play Protect: comportamiento del sistema, no un fallo).
5. Con la app ya en la última versión: «Acerca de → Comprobar ahora» muestra
   «Ya estás en la última versión». Sin red (modo avión): la comprobación
   automática no muestra nada al abrir y la manual avisa en español; si ya
   había un aviso conocido, el banner se conserva.
6. En Ajustes, desactiva «Comprobar actualizaciones al abrir»: cierra y vuelve
   a abrir la app y confirma que no hay banner ni consulta (red del
   dispositivo). Vuelve a activarla.
7. «No avisar de esta versión»: el banner no reaparece para esa versión en
   arranques posteriores, pero «Comprobar ahora» sigue mostrándola en
   «Acerca de».
8. Durante la reproducción: con el mini-player sonando el banner puede verse
   sin interrumpir; con el full-player abierto o Cast activo no aparece
   hasta cerrarlos.
9. Build debug: ni banner ni botón de comprobación ofrecen actualización.

## Fuera de esta guía

El cambio del workflow de release (asset estable) se valida con
`gh release view` (arriba) tras publicar la primera release con la rama
mergeada; hasta entonces, el paso 1 manual puede ejercitarse apuntando la
app a una release existente que aún no tenga el asset estable solo para
comprobar el camino de «respuesta sin asset = silencioso», nunca para
instalar.
