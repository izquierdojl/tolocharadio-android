# Quickstart: Listas inteligentes de podcast (0067)

Guía de validación extremo a extremo. No contiene código de implementación; los
detalles viven en [data-model.md](data-model.md) y
[contracts/api-listas-inteligentes.md](contracts/api-listas-inteligentes.md).

## Prerrequisitos

- Servidor TolochaRadio **v0.49.0 o posterior** con `features.podcastSmartLists=true`
  en `GET /config`, podcasts habilitados y una cuenta con suscripciones.
- Emulador o dispositivo Android (API 26+); `local.properties` con
  `tolocha.baseUrl` apuntando a la instancia (ver `README.md`).
- Gates del repo en verde antes de validar a mano:
  `./gradlew assembleDebug testDebugUnitTest detekt ktlintCheck lintDebug`
  (en CI son obligatorios; `connectedDebugAndroidTest` requiere dispositivo).

## Escenarios de validación

1. **Crear desde plantilla con preview (US1)** — En «Listas», el «+» ofrece «Lista
   inteligente»; elige «Novedades de la semana», añade un podcast desde el buscador
   (desplegable ≤8, filtro sin acentos) y comprueba que la preview muestra
   `totalCount`, los 10 primeros episodios y «+N más» si aplica, sin guardar. Guardar
   antes de que vuelva la preview está deshabilitado. Al guardar, la lista aparece en
   el índice con distintivo «Inteligente» y resumen de reglas.
2. **Preview en error bloquea (US1)** — Fuerza unas reglas inválidas (p. ej.
   `min > max` en minutos): aparece el mensaje en español y Guardar queda
   deshabilitado.
3. **Total mayor que el límite (US1)** — Reglas que cumplen >200 episodios: totalCount
   muestra el total real y la lista guardada contiene como máximo `limit` ítems.
4. **Detalle vivo solo lectura (US2)** — Abre la smart: sin acciones de
   añadir/quitar/reordenar; el resumen de reglas es visible. Crea/edita un episodio
   que deba entrar y vuelve: el contenido se ha refrescado (sin cambio de `revision`).
   Pull-to-refresh y `onResume` también refrescan.
5. **Vacía y reproducir (US2)** — Una smart sin coincidencias muestra «Sin episodios
   ahora — ninguna regla coincide ahora mismo» con Reproducir deshabilitado. Una con
   pendientes: Reproducir (`POST play`) suena desde el primer pendiente y no modifica
   la lista.
6. **Editar solo reglas (US3)** — Edita las reglas de una smart: nombre/descripción
   aparecen en solo lectura; al guardar cambia el contenido y la `revision` solo si
   las reglas cambiaron; el id se conserva.
7. **Servidor antiguo (US3)** — Contra un servidor sin `podcastSmartLists` (o sin
   `kind`/`rules`): no se ofrece crear smart, todo se trata como manual y ningún flujo
   manual se rompe.
8. **«Añadir a lista» solo manuales (US3/FR-008)** — Desde un episodio, la hoja
   «Añadir a lista» no enumera ninguna smart.
9. **Errores en español (FR-009)** — Provoca o simula `LIST_NAME_TAKEN`,
   `LISTS_LIMIT_REACHED`, `LIST_EMPTY`, `QUEUE_LIMIT_REACHED`,
   `LIST_SMART_READONLY` y `PODCASTS_DISABLED`: siempre texto en español, nunca el
   `message` crudo del servidor.
10. **Offline (caché v11)** — Con red, abre el índice (la smart se cachea con
    kind/reglas pero **sin** episodios). En modo avión: el índice sigue mostrando la
    smart con su resumen; su detalle no sirve episodios cacheados como frescos.
11. **Regresión manual (SC-003)** — Crear manual, añadir/quitar, reordenar con
    revisión, reproducir y favoritos funcionan igual que antes de la feature.

## Resultado esperado

Los 11 escenarios pasan tal como están escritos en
[spec.md](spec.md#user-scenarios--testing-mandatory) (US1–US3 + clarificaciones
2026-12-12) y los gates de compilación/tests/lint quedan en verde.
