# Quickstart: validar Listas y actividad en Descubrir

Spec: [spec.md](spec.md) · Contratos: [contracts/](contracts/) · Datos: [data-model.md](data-model.md)

## Prerrequisitos

- Servidor TolochaRadio con podcasts habilitados y una cuenta con sesión (login automático desde el formulario de servidor).
- Datos de prueba: 2 episodios favoritos, 2 descargados, 2–3 episodios en la cola y 2 listas creadas desde la web (una vacía).
- Dispositivo o emulador Android (minSdk 26).

## Compilar y comprobar

```bash
./gradlew assembleDebug
./gradlew testDebugUnitTest
./gradlew detekt ktlintCheck lintDebug
./gradlew connectedDebugAndroidTest   # migración 9→10, barra y «Añadir a lista»
```

## Escenarios de validación manual

1. **Barra y listas fijas (US1)** — Modo podcast: la barra muestra `Inicio · Descubrir · Suscripciones · Cola · Listas`. «Listas» muestra Favoritos y Descargas primero y las dos listas de la web debajo, con su contador. Modo radio: la barra conserva «Favoritos».
2. **Favoritos y Descargas** — Abrir «Favoritos» y «Descargas» desde «Listas»: mismas funciones que antes; «Listas» sigue seleccionada. El menú de hamburguesa ya no tiene «Descargas» y Configuración ya no tiene «Gestionar descargas» (sí sus ajustes de retención).
3. **Crear y gestionar (US2)** — «Nueva lista» con nombre repetido → error junto al campo; crear una válida y verla en la web. Editar, reordenar dos episodios (se ve igual en la web), quitar uno (sigue favorito/descargado) y eliminar la lista.
4. **Reproducir lista** — Con cola previa, «Reproducir lista»: suena el primer episodio y la cola conserva lo anterior después de la lista. En la lista vacía: aviso y cola intacta.
5. **Añadir a lista (US3)** — Desde fila, ficha y reproductor completo: marca las listas que ya lo tienen, alterna, «Nueva lista» añade. Añadir dos veces no duplica.
6. **Sin conexión (clarificación 3)** — Tras cargar, activar modo avión: «Listas» y los episodios de una lista abierta se ven; crear/editar/reordenar muestran error de red con reintento y no dejan cambios a medias.
7. **Conflicto de orden** — Reordenar en la web y luego en la app sin recargar: aviso y recarga.
8. **Descubrir (US4)** — Buscar un programa activo y uno abandonado; y mirar el ranking de populares: fecha de último episodio con antigüedad, «N episodios», etiqueta `~semanal`…; el abandonado con «Sin actividad reciente». Con un servidor antiguo (sin campos) la pantalla funciona sin esa línea.
9. **Arranque** — Con «Favoritos» guardado como pantalla de arranque del modo podcast (versión anterior), tras actualizar arranca en «Listas».
10. **Accesibilidad** — Letra grande y pantalla estrecha: la barra de 5 destinos y las filas no se solapan ni recortan.
11. **Métricas (SC-001, SC-002, SC-007)** — Cronometrar: llegar a cualquier lista desde cualquier pantalla del modo podcast en ≤ 2 toques; crear una lista y añadirle un episodio en < 20 s y ≤ 5 toques; abrir «Listas» con caché y una lista de 200 episodios sin esperas perceptibles ni saltos al desplazar.
12. **Casos límite** — Servidor sin podcasts: no hay «Listas» ni sus rutas. Borrar en la web un episodio de una lista abierta: tras recargar desaparece sin romper la pantalla. Cambiar de servidor: solo se ven las listas del activo.

## Riesgos conocidos

- Si el servidor activo no ofrece podcasts, las descargas existentes dejan de tener acceso (ya no hay menú ni fila en Configuración); se acepta porque son de episodios de podcast (research D4).
- La enmienda constitucional (T001) debe fusionarse antes que el código.

## Línea base (T002, 2026-12-09)

`./gradlew assembleDebug testDebugUnitTest detekt ktlintCheck lintDebug` en verde antes de tocar código: sin fallos previos.
