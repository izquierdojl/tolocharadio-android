# Bug Fix: el ecualizador de «sonando» hace bailar la pantalla

- **Slug**: 0075-izquierdojl-20261226-ecualizador-baile-layout
- **Fixed**: 2026-12-26
- **Assessment**: ./assessment.md
- **Status**: applied

## Summary

Las barras se siguen animando, pero se dibujan en un `Canvas` de tamaño fijo. El badge ya no cambia de altura y no arrastra a la fila ni a la lista.

## Changes

| File | Change | Notes |
|------|--------|-------|
| `core/ui/components/StationPlaybackBadge.kt` | modified | `EqualizerBars` lee la animación solo al dibujar; hueco común de 14 dp para todos los estados; relleno compacto de 3 dp (antes 4). |

Ruta relativa a `app/src/main/java/com/izquierdojl/tolocharadio/`.

## Tests Added or Updated

- `StationPlaybackBadgeTest` (androidTest) — altura constante durante la animación e igual en todos los estados del badge compacto.

## Local Verification

- Emulador API 37, código original: ambos tests en rojo; el badge oscila entre 17,1 y 21,3 dp.
- Emulador API 37, código corregido: ambos tests en verde; altura constante de 20,19 dp.
- `CommonUiTest` (7 tests): en verde.
- `assembleDebug`, `testDebugUnitTest`, `detekt`, `ktlintCheck` y `lintDebug`: en verde.
- No se ha probado en un móvil real con una emisora sonando.

## Deviations from Assessment

Ninguna.

## Follow-ups

- Ninguno.
