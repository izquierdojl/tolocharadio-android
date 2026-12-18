# Quickstart: validación de insignia de reproducidos y filtro por defecto

**Feature**: `0071-izquierdojl-20261218-played-badge-default-filter`

Esta guía valida el comportamiento end-to-end de la feature sin requerir
cambios en el backend. Referencias: [spec.md](spec.md),
[plan.md](plan.md), [data-model.md](data-model.md) y
[contracts/ui-contracts.md](contracts/ui-contracts.md).

## Prerrequisitos

- JDK 17 y Android SDK configurados (`./gradlew` funciona).
- Un servidor TolochaRadio con podcasts y una cuenta con al menos un podcast
  suscrito y episodios en estados sin empezar, en progreso y completados.
- Para las pruebas instrumentadas: emulador o dispositivo con
  `connectedDebugAndroidTest` disponible.

## Comandos de validación

Desde la raíz del repositorio:

```bash
./gradlew assembleDebug
./gradlew testDebugUnitTest
./gradlew detekt ktlintCheck lintDebug
./gradlew connectedDebugAndroidTest   # requiere dispositivo/emulador
```

Resultado esperado: todos los comandos terminan en verde. `testDebugUnitTest`
debe incluir los tests de `EpisodeFilterTest`, `InstancePrefsTest`,
`PodcastHomeViewModelTest`, `HomeShowViewModelTest`,
`SubscriptionsViewModelTest` y `SettingsViewModelTest`.

## Escenarios manuales

### 1. Insignia en todos los episodios reproducidos

1. Prepara episodios en: sin empezar, en progreso y completado.
2. Abre **Inicio** en vista de lista y después en vista de cuadrícula.
   - Los completados muestran una insignia de check visible junto al título o
     en la tarjeta; los demás no la muestran.
   - Con TalkBack, el badge se anuncia como «Reproducido».
3. Entra en **Suscripciones**, abre un podcast suscrito y revisa su lista de
   episodios; repite en la búsqueda con ámbito «Episodios».
4. Revisa **Listas** (manual e inteligente), **Favoritos**, **Cola** y la
   **Previsualización** de un podcast desde Descubrir.
   - El badge aparece en todas las superficies con el mismo significado y no
     tapa los controles de reproducción/favorito/descarga.
5. Mantén pulsado un episodio, elige «Marcar como reproducido» y luego
   «Marcar como pendiente»:
   - El badge aparece y desaparece sin salir ni recargar manualmente.
6. Deja que un episodio en reproducción termine de forma natural y vuelve a la
   lista sin recargar: el badge aparece al completarse el episodio.
7. Reduce el ancho/usa tamaño de letra grande: los metadatos pueden truncarse,
   pero el badge sigue visible.

### 2. Filtro de estado en Inicio y Suscripciones

1. En **Inicio**, con episodios variados, comprueba las opciones `Todos`,
   `Sin empezar`, `En progreso` y `Completados`.
2. Selecciona `Completados`: `Continuar escuchando` desaparece y `Novedades`
   muestra solo completados; `Tus podcasts` y la cola siguen visibles.
3. Selecciona `Sin empezar`: `Continuar escuchando` desaparece y `Novedades`
   muestra solo sin empezar.
4. Selecciona `En progreso` y `Todos`: `Continuar escuchando` vuelve a
   mostrarse y `Novedades` se filtra según corresponda.
5. Elige un filtro distinto de Todos sin coincidencias: aparece «No hay
   episodios para este filtro» y la acción «Ver todos» restablece la vista sin
   cambiar la preferencia. Con Todos y sin episodios se conserva el estado
   vacío existente sin «Ver todos».
6. En **Suscripciones**, abre la ficha de un podcast suscrito y comprueba que
   el filtro se inicia con la preferencia guardada y que los chips filtran la
   lista. Repite en la búsqueda de episodios.
7. Cambia el filtro mientras un episodio suena: la reproducción no se corta y
   la cola/suscripciones no cambian.

### 3. Preferencia de filtro por defecto

1. Abre **Configuración** y localiza «Filtro de episodios por defecto».
   - En una instalación nueva/actualizada, `Todos` está seleccionado.
2. Cambia a `Sin empezar`; cierra y reabre la app.
   - Configuración conserva `Sin empezar`.
   - Al entrar en **Inicio** y en las listas de episodios de
     **Suscripciones**, el filtro arranca en `Sin empezar`.
3. Cambia manualmente el filtro a `Todos` durante esa visita.
   - La vista cambia, pero Configuración sigue mostrando `Sin empezar`; al
     volver a acceder más tarde se aplica otra vez `Sin empezar`.
4. Cambia la preferencia a `Completados` y verifica que el cambio se aplica
   en el siguiente acceso.

### 4. Regresiones y accesibilidad

1. Con TalkBack, recorre las opciones del filtro y el selector de
   Configuración: cada opción anuncia su nombre y si está seleccionada.
2. En el buscador de Suscripciones en ámbito Episodios, confirma que la
   paginación «Cargar más» sigue funcionando y que cambiar el filtro no
   duplica ni pierde resultados.
3. Comprueba que las listas inteligentes conservan su regla de estado y que
   la lista de podcasts de Suscripciones no se filtra.
4. Comprueba que los flujos existentes de reproducción, cola, descargas,
   favoritos y suscripciones no cambian.
