---
name: monthly-update
description: Revisión mensual de mantenimiento de Tolocha Radio Android. Comprueba la última versión estable del SDK de Android, Gradle, AGP, Kotlin y dependencias; aplica las actualizaciones seguras por niveles, verifica con los gates del proyecto y deja un informe. Usar cuando el usuario pida la revisión mensual, actualizar dependencias/Gradle/SDK o preparar la release de mantenimiento.
---

# Revisión mensual de dependencias, Gradle y SDK

Proceso en español. **No commitear, pushear ni abrir PR sin petición explícita** (AGENTS.md).

## 1. Informe (solo lectura)

```bash
python3 -I .agents/skills/monthly-update/check_versions.py
```

Muestra Gradle, plataforma/build-tools SDK, AGP, Kotlin y cada entrada de `gradle/libs.versions.toml` (solo versiones estables). Marca `[MAJOR]` los saltos de versión mayor.

Complementar con: https://developer.android.com/google/play/requirements/target-sdk (targetSdk exigido por Play) y las notas de versión de AGP.

## 2. Aplicar por niveles (un nivel a la vez)

1. **Nivel 1 — minor/patch + Gradle**: editar `libs.versions.toml` y `gradle-wrapper.properties`.
   - Edita con cuidado: un `sed` por nombre de alias también pisa las líneas de `[libraries]`/`[plugins]`. Comprueba con `git diff`.
   - Dependencias de Compose/AndroidX nuevas pueden exigir un `compileSdk` mayor (p. ej. 37.1+): se declara en `app/build.gradle.kts` con `release(37) { minorApiLevel = N }`. Separado de `targetSdk`.
2. **Nivel 2 — Kotlin/KSP/Hilt/AGP**: cambiar juntos y probar aparte. Comprobar compatibilidad Hilt↔Kotlin antes.
3. **Nivel 3 — MAJOR** (Retrofit, OkHttp, ktlint-gradle, Cast, process-phoenix…): una por una, en rama/spec propia (`/speckit.specify`), no en la revisión rutinaria.

## 3. Verificar tras cada nivel

```bash
./gradlew assembleDebug testDebugUnitTest detekt ktlintCheck lintDebug --console=plain -q
```

Si falla: bisecar revirtiendo dependencia a dependencia; no mezclar niveles. Reglas de lint nuevas se corrigen en el código (no se silencian). Ejecutar `./gradlew ktlintFormat` si es solo estilo.

## 4. Cierre

- Informe: versiones antes→después, lo pospuesto y por qué, deuda técnica.
- Si hay cambio de stack/gates, enmendar la constitución con `/speckit.constitution`.
- Release: seguir `docs/RELEASE.md`. Commit sugerido: `chore: actualizar dependencias YYYY-MM`.

## Pendientes conocidos (revisar cada mes)

- **MockK 1.14.x** rompe `EpisodePlaybackControllerTest › una parada externa del player...` (determinista; 1.13.12 pasa). Fijado en 1.13.12 hasta investigar.
- **Kotlin 2.5.0** falla en el procesador de Hilt 2.61 (`[Hilt] Processing did not complete`). Mantener 2.3.x hasta que Hilt/KSP lo soporten.
- **Saltos MAJOR** sin hacer: Retrofit 3, OkHttp 5, ktlint-gradle 15, play-services-cast 23, process-phoenix 3.
