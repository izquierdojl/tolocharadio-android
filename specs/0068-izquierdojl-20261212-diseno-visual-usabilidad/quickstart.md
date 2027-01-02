# Quickstart de validación: Diseño visual y usabilidad (0068)

Guía para comprobar la feature de principio a fin. No contiene código de implementación:
los detalles están en [plan.md](plan.md), [research.md](research.md),
[data-model.md](data-model.md) y [contracts/ui-visual-contract.md](contracts/ui-visual-contract.md).

## Prerrequisitos

- Linux + bash, JDK 17 (CI Temurin 17), Android SDK (`compileSdk` 37, `minSdk` 26).
- Emulador o dispositivo Android para las comprobaciones visuales y de háptica.
- Una instancia TolochaRadio alcanzable con una cuenta, para el flujo de servidor.

## Gates automáticos (obligatorios, como en CI)

```bash
./gradlew assembleDebug
./gradlew testDebugUnitTest
./gradlew detekt ktlintCheck lintDebug
./gradlew connectedDebugAndroidTest   # flujos críticos: mini/full player (radio y episodio), navegación
```

Esperado: compilación y análisis sin errores; tests unitarios y de UI críticos en verde,
incluidas las aserciones existentes de iconos de salto («Retroceder/Avanzar N segundos»)
y del panel compacto de `0061`.

## Validación manual por historia

### US1 — Sistema visual único

1. Recorre Explorar, Favoritas, Historial, Mis emisoras, Inicio/Descubrir/Suscripciones/
   Cola/Listas de podcast en oscuro y en claro (y con tema «sistema» forzando el modo del
   dispositivo): cabeceras, márgenes, superficies y estados comparten escala (SC-001).
2. Contraste: texto secundario, chips e insignias legibles en ambos temas (SC-002).
3. Fuente al 200 % en pantalla de 320 dp: sin solapes en cabecera, barra, panel y
   reproductor; nombres accesibles completos con TalkBack (SC-005).
4. Activa «Reducir animaciones» en el sistema y repite un cambio de sección y la apertura
   del reproductor: cambios directos, sin bucles de ecualizador ni punto pulsante (SC-009).
5. Vuelve atrás entre pantallas representativas (ficha de emisora/programa, ajustes,
   listas y servidor en edición) en oscuro y en claro, con botón atrás, con gesto desde
   el borde y con el botón «Volver» de la pantalla: el regreso es un fundido breve y suave,
   sin desplazamiento de la ventana (la saliente se desvanece antes que la entrante se haga
   opaca); al avanzar, el fundido con micro-desplazamiento se
   conserva (SC-012).

### US2 — Primera impresión y servidor

1. Sin servidores (instalación limpia o borrando datos): la bienvenida muestra emblema,
   propuesta de valor y el alta en un paso; las ayudas explican URL y credenciales.
2. Guarda un servidor con error de validación: el mensaje queda junto al campo afectado.
3. Guarda uno válido y entra: sesión automática como hasta ahora; edítalo desde
   Servidores y comprueba mismo aspecto y orden de campos.

### US3+US4 — Reproductores, catálogos y feedback

1. Reproduce una emisora: el panel compacto desliza/funde como en `0061`; al abrir el
   reproductor completo (hoja casi a altura completa) la carátula entra con continuidad,
   «En directo» con punto pulsante, play/pausa grande relleno y secundarias con etiqueta.
   Pulsa play/pausa, silenciar y favorito: fundido de icono, escala al pulsar y vibración
   breve solo en play/pausa (sin ella en silenciar/favorito).
2. Reproduce un episodio: en el panel y en el completo pulsa saltos ∓ rápidos dos veces
   seguidas: el indicador «−N s/+N s» aparece/desaparece sin perder el segundo salto y
   hay vibración breve; los botones muestran los segundos configurados (15/30) y la
   velocidad es una pastilla con el valor. Comprueba favorito/lista/detener a 48 dp.
3. Cambia de emisora y de episodio reproducido: carátula y título funden sin saltos ni
   aparición de golpe de imágenes (SC-009). Sin imagen: emblema único en tarjeta, fila,
   ficha y reproductor; en tarjeta el recorte 16:9 se mantiene, en fila/ficha/player la
   imagen va entera sin recortar.
4. Explora en lista y cuadrícula con una emisora sonando: se reconoce en ambas y en todas
   las superficies (incl. Mis emisoras y Cola), sin depender solo del color.
5. Reordena cola y suscripciones arrastrando: los elementos se recolocan con animación
   (`animateItem`), igual que favoritas. Filtra en Explorar/Descubrir y deja el resultado
   vacío: el estado vacío ofrece limpiar búsqueda/filtros.
6. Fuerza carga, error y reconexión (modo avión con caché, emisora caída): panel y
   reproductor completo conservan mensaje y acción (reintentar/editar servidor/cancelar).
7. Revisa las filas de directorio y de ranking de podcast (Descubrir y «Populares»):
   a la derecha solo aparece el icono circular de suscripción (~24 dp, sin pastilla ni texto
   ocupando la fila); el título y los metadatos disponen de casi todo el ancho entre la
   portada y el icono, y la línea de actividad no se parte en líneas extra por la acción a
   360 dp y con fuente al 100 %. Comprueba los dos estados: círculo con «＋» (pendiente)
   y círculo relleno con «✓» (suscrito), distinguibles sin solo color, y que pulsar alterna como
   antes. Con TalkBack (o en las pruebas de UI) el nombre anuncia la acción completa con el
   programa («Suscribirse a …» / «Cancelar suscripción a …»). Repite con fuente al 200 % en
   320 dp y con un resultado sin datos de actividad: el icono conserva su zona táctil de
   48 dp, sin solapes ni hueco vacío (SC-010).

### US5 — Gestión y estadísticas

1. Configuración: secciones con título y descripción, cada opción con etiqueta y valor;
   al final no aparece la fila «Gráficas» y «Acerca de» sigue accesible al desplazarse.
2. Servidores con dos entradas: el activo se distingue sin solo color.
3. Estadísticas en oscuro y en claro: colores del tema, leyendas legibles; descargas con
   progreso y estados vacío/error con la estructura común.
4. Menú lateral (FR-028/SC-011): abre el menú y comprueba que sus entradas son
   Temporizador, Servidores, Gráficas y Configuración, en ese orden, con «Gráficas»
   inmediatamente antes de «Configuración»; pulsa «Gráficas» en modo radio y en modo
   podcast y verifica que se abre la pantalla de estadísticas correspondiente con la misma
   información, filtros y estados que mostraba antes la fila de Configuración, y que el
   menú se cierra. Repite en claro/oscuro y con fuente al 200 % en 320 dp: la etiqueta
   se muestra en una sola línea con elipsis si no cabe, sin solapes, con zona táctil
   ≥48 dp y nombre accesible completo. Comprueba que el resto de entradas conserva orden
   y destino.

## Comprobación con personas (SC-003, tarea T046)

Con 5 personas que no conozcan la app, sin explicarles nada antes:

1. Ábrela sin servidor configurado y pídeles que completen el alta de un servidor de
   prueba. Anota si identifican el siguiente paso sin ayuda y si entienden cada campo
   con su ayuda (sin corregir errores por ellos; si fallan, déjalo registrado).
2. Con una emisora y un episodio sonando, cronometra cuánto tardan en localizar
   play/pausa y «Detener» en el reproductor completo (objetivo: < 3 s por control).

Criterio: al menos 4 de 5 completan el alta sin ayuda y localizan ambos controles en el
tiempo indicado. Registra el resultado por persona (sin datos personales).

## Rendimiento

- Arranque en frío < 2 s en gama media (medir con `adb shell am start -W` y comparar con
  la línea base previa) y, al desplazar la cuadrícula de emisoras y la cola mientras
  cargan imágenes, ningún elemento cambia de posición al aparecer su imagen (huecos
  reservados, SC-006).

## Criterios de aceptación ligados

Comprueba el inventario completo de SC-001…SC-011 contra el contrato visual enlazado
antes de dar la pantalla por buena; cualquier desviación de tokens, alturas del panel de
`0061` o copys de estado fijados es regresión, no criterio.
