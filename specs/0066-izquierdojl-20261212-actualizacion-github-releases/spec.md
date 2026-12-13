# Feature Specification: Actualización desde GitHub Releases

**Feature Branch**: `0066-izquierdojl-20261212-actualizacion-github-releases`

**Created**: 2026-12-12

**Status**: Done (2026-12-12; FR-001 revisado el 2026-12-13 por el bug 0069:
comprobación también en primer plano, throttle de 6 h y manual sin sellar;
T029 verificación manual en dispositivo pendiente post-publicación, a cargo
del usuario)

**Input**: User description: "Sistema para actualizar directamente la aplicación
desde GitHub, con un procedimiento similar al de tolochatracks (Flutter), que ya
lo hace. Analizar y establecerlo en TolochaRadio Android."

## Clarifications

### Session 2026-12-12

- Q: ¿El APK de cada release debe publicarse también con nombre estable
  además del actual con versión, o se mantiene solo el nombre con versión?
  → A: Se publicará además con el nombre estable `tolocharadio.apk`
  (manteniendo el versionado `tolocharadio-vX.Y.Z.apk`); la app localizará
  el APK por ese nombre estable exacto.
- Q: Al volver de conceder el permiso de instalación en los ajustes de
  Android, ¿la descarga debe empezar automáticamente o esperar a que el
  usuario pulse «Actualizar» de nuevo? → A: Esperar un nuevo toque: nada
  se comprueba ni se descarga automáticamente al volver; el aviso
  permanece visible y es el usuario quien pulsa «Actualizar» de nuevo.
- Q: ¿La comprobación automática debe hacerse solo al arrancar en frío o
  también al volver a primer plano si ya pasó el plazo diario? → A: Solo
  en el arranque en frío; volver a primer plano con el proceso vivo no
  dispara ninguna comprobación automática.

### Session 2026-12-13 (bug 0069)

- Q: La comprobación solo en arranque en frío no avisaba al volver a la app
  con el proceso vivo, y el throttle de 24 h (sellado también por la manual)
  hacía que el aviso casi nunca apareciera. ¿Se mantiene la decisión anterior?
  → A: No. La comprobación automática se hace al arrancar **y** al volver a
  primer plano, con un máximo de una consulta cada 6 horas. La comprobación
  manual no consume ese plazo y un fallo suyo no borra un aviso ya conocido.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Actualizar la app sin salir de ella (Priority: P1)

Como usuario que instaló TolochaRadio desde GitHub Releases, quiero que la app
me avise cuando haya una versión más nueva publicada y me permita descargarla e
instalarla desde la propia app, sin abrir el navegador ni repetir la descarga
manual de cada release.

**Why this priority**: Es el núcleo de la feature y la motivación del usuario:
hoy hay que vigilar manualmente las releases y descargar el APK a mano cada vez.

**Independent Test**: Con una release más nueva publicada que la instalada, la
app muestra el aviso; al pulsar «Actualizar» descarga el APK con progreso y abre
el instalador del sistema; tras confirmar, la app queda en la versión nueva con
sus datos intactos.

**Acceptance Scenarios**:

1. **Given** la app instalada en una versión anterior a la última release
   estable publicada, **When** la app arranca en frío y toca la comprobación
   automática, **Then** el aviso de actualización queda disponible con la versión
   nueva y su tamaño de descarga.
2. **Given** el aviso visible, **When** el usuario pulsa «Actualizar»,
   **Then** la descarga empieza dentro de la app mostrando el progreso, sin
   abrir el navegador.
3. **Given** la descarga terminada y verificada, **When** el usuario acepta
   continuar, **Then** se abre el instalador del sistema Android sobre el APK
   descargado y la confirmación final es siempre del sistema.
4. **Given** una instalación completada, **When** el usuario vuelve a abrir la
   app, **Then** está en la versión nueva y sus servidores, credenciales,
   favoritos, historial y descargas anteriores siguen intactos.

---

### User Story 2 - Comprobar manualmente si hay versión nueva (Priority: P2)

Como usuario, quiero poder comprobar en cualquier momento si existe una versión
más nueva desde «Acerca de», y ver un resultado claro: versión disponible, «ya
estás en la última versión» o aviso de falta de conexión.

**Why this priority**: Es el respaldo manual de la comprobación automática y la
vía de rescate cuando la automática está desactivada o el aviso se descartó
para esa versión.

**Independent Test**: Sin esperar a ningún plazo, pulsar «Comprobar ahora» en
«Acerca de» muestra uno de los tres resultados con una sola consulta.

**Acceptance Scenarios**:

1. **Given** una release más nueva publicada, **When** el usuario pulsa
   «Comprobar ahora», **Then** se muestra la versión disponible con su tamaño.
2. **Given** la app ya en la última versión (o en una posterior), **When** el
   usuario pulsa «Comprobar ahora», **Then** se muestra «Ya estás en la última
   versión» y no se ofrece descarga alguna.
3. **Given** ausencia de red o fallo de la consulta, **When** el usuario pulsa
   «Comprobar ahora», **Then** se muestra un aviso comprensible en español, el
   botón vuelve a estar disponible y la app sigue funcionando con normalidad.

---

### User Story 3 - Controlar los avisos de actualización (Priority: P3)

Como usuario, quiero decidir si la app comprueba sola al abrir y poder apartar
el aviso sin que insista: «Ahora no» para esta sesión o «No avisar de esta
versión» para que esa versión concreta no vuelva a anunciarse.

**Why this priority**: Sin control, un aviso repetido se convierte en ruido y
puede llevar a desactivar la función por completo; con control, la
comprobación automática puede venir activada sin molestar.

**Independent Test**: Desactivar la comprobación en Ajustes impide toda
consulta automática; «Ahora no» oculta el aviso en la sesión actual;
«No avisar de esta versión» suprime solo esa versión y una posterior sí se
anuncia.

**Acceptance Scenarios**:

1. **Given** la preferencia de comprobación automática desactivada, **When**
   la app arranca en frío, **Then** no se hace ninguna petición por este motivo.
2. **Given** el aviso visible, **When** el usuario pulsa «Ahora no», **Then**
   el aviso desaparece en esa sesión y puede volver en una comprobación
   posterior.
3. **Given** el aviso para `vX.Y.Z`, **When** el usuario pulsa «No avisar de
   esta versión», **Then** esa versión no vuelve a anunciarse aunque siga
   siendo la última publicada, pero una versión posterior sí podrá anunciarse.

---

### Edge Cases

- **Sin conexión al abrir**: la app arranca con normalidad, sin avisos de error,
  y la comprobación automática se reintenta en un arranque o primer plano
  posterior (no se consume el plazo si no hubo respuesta).
- **Límite de consultas del servicio alcanzado o servicio caído**: en la
  comprobación automática se trata como «sin respuesta» silenciosa; en la
  manual se muestra el aviso de falta de conexión.
- **Respuesta mal formada** (sin etiqueta de versión válida o sin el APK
  esperado): se ignora sin banner ni error visible en modo automático, y la app
  sigue funcionando.
- **Misma versión con distinto número de compilación, o release menor que la
  instalada**: nunca se ofrece actualizar ni se sugiere instalar una versión
  anterior.
- **Descarga cancelada o interrumpida por falta de red**: el archivo parcial se
  borra, la versión instalada sigue siendo la anterior, sin error bloqueante,
  y se puede reintentar.
- **Descarga con huella no coincidente o sin huella publicada**: el archivo se
  borra, no se abre el instalador y se avisa de que la descarga no es válida.
- **Permiso de instalación aún no concedido**: se explica en español que Android
  lo exige una sola vez, se lleva al usuario a los ajustes de Android y al
  volver puede reintentar la instalación.
- **Usuario cancela en el instalador del sistema**: la app sigue en la versión
  anterior y el aviso puede volver a mostrarse en una comprobación posterior.
- **Doble pulsación o reentrada** (banner y «Acerca de» a la vez): en ningún
  momento corren dos descargas ni dos comprobaciones a la vez.
- **Descarga interrumpida porque el sistema cierra la app**: el parcial queda
  en la caché temporal, no ocupa espacio permanente y no se instala nada.
- **APK rechazado por el sistema por firma distinta** (p. ej. builds de
  depuración): no se ofrece la actualización en esas builds (ver Assumptions);
  si aun así el instalador lo rechazara, la app instalada no se ve afectada.
- **Play Protect muestra su análisis la primera vez** que se instala desde la
  propia app: es un comportamiento del sistema, no un error de la app.
- **Versión nueva detectada durante la reproducción**: con el mini-player
  sonando, el banner no modal puede mostrarse sin interrumpir la escucha; con
  el full-player abierto o Cast activo, el aviso se difiere hasta
  cerrarlos, y la comprobación manual sigue disponible en «Acerca de».

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: La app SHALL, al arrancar o volver a primer plano y solo si la
  preferencia de comprobación automática está activada, consultar como mucho
  una vez cada 6 horas cuál es la última release estable publicada. Si la
  consulta falla o no hay red, SHALL continuar en silencio y sin cambios
  visibles, y SHALL NOT consumir el plazo (la fecha solo se registra cuando
  hubo respuesta). El aviso SHALL publicarse antes de sellar el plazo, para
  que una interrupción no deje la comprobación consumida sin banner. La
  comprobación manual SHALL NOT consumir este plazo (Clarifications
  2026-12-13).
- **FR-002**: «Acerca de» SHALL ofrecer «Comprobar ahora», que consulta la
  última release independientemente de la preferencia automática y del plazo
  de 6 h, y SHALL mostrar el resultado (versión disponible con tamaño, «ya
  estás en la última versión» o aviso de falta de conexión) con estado de carga
  mientras comprueba. Un fallo no SHALL borrar un aviso ya conocido.
- **FR-003**: La app SHALL ofrecer una actualización solo cuando la última
  release estable sea estrictamente mayor que la instalada, comparando la
  tripleta mayor.menor.parche e ignorando el número de compilación local. Una
  respuesta mal formada SHALL ignorarse sin romper la app. Solo cuentan las
  releases estables publicadas (no pre-releases ni borradores). Cada release
  SHALL publicar su APK además con el nombre estable `tolocharadio.apk`
  (conservando el nombre versionado actual), y la app SHALL localizar el APK
  por ese nombre estable exacto; si ese asset falta, la respuesta se trata
  como mal formada.
- **FR-004**: Con una actualización disponible y no descartada, la app SHALL
  mostrar un aviso no bloqueante en la pantalla principal con la versión
  disponible y el tamaño de descarga, y las acciones «Actualizar», «Ahora no»
  y «No avisar de esta versión». «Ahora no» SHALL ocultar el aviso solo en la
  sesión actual; «No avisar de esta versión» SHALL suprimirlo para esa versión
  aunque siga siendo la última publicada. El aviso SHALL diferirse mientras
  el full-player esté abierto o haya una sesión Cast activa (y
  aparecerá al cerrarlos o terminar la sesión); SHALL poder mostrarse como
  banner no modal aunque exista reproducción a través del mini-player. La
  comprobación manual desde «Acerca de» SHALL seguir disponible durante la
  reproducción.
- **FR-005**: Al pulsar «Actualizar», la app SHALL descargar el APK de la
  release dentro de la propia app, sin abrir el navegador, mostrando el
  progreso y habiendo anunciado antes el tamaño total. La descarga SHALL NOT
  empezar por iniciativa propia ni precargarse: solo arranca con esa acción
  explícita. Cancelar la descarga o perder la red SHALL borrar el archivo
  parcial, sin error bloqueante, y permitir reintentarlo.
- **FR-006**: Antes de ofrecer el instalador, la app SHALL verificar que la
  huella SHA-256 del APK descargado coincide con la publicada para ese asset
  en la información de la release. Si no coincide o no hay huella publicada,
  SHALL borrar el archivo, SHALL NOT abrir el instalador y SHALL avisar del
  fallo en español.
- **FR-007**: Con el APK verificado, la app SHALL abrir el instalador del
  sistema Android. Si aún no tiene permitido instalar paquetes, SHALL explicar
  en español que Android exige ese permiso una sola vez y SHALL llevar al
  usuario a los ajustes de Android para concederlo; al volver SHALL NOT
  reanudar automáticamente ninguna descarga: el aviso permanecerá visible y
  será el usuario quien pulse «Actualizar» de nuevo (Clarifications
  2026-12-12). La confirmación final de instalar SHALL ser siempre del
  sistema, nunca de la app, y SHALL NOT instalarse nunca de forma silenciosa
  o automática.
- **FR-008**: La comprobación SHALL limitarse a pedir la información pública de
  la última release (versión y asset APK). La app SHALL NOT enviar nunca las
  credenciales del servidor configurado, su token de acceso, identificadores
  del usuario o del dispositivo, ni ningún dato personal en estas peticiones,
  ni hacerlas en segundo plano con la app cerrada. Los textos de privacidad de
  Ajustes y de «Acerca de» SHALL describir esta consulta a GitHub.
- **FR-009**: La app SHALL persistir tres decisiones del usuario: la
  preferencia de comprobación automática (conmutable en Ajustes), la fecha de
  la última comprobación con respuesta recibida y la versión descartada con
  «No avisar de esta versión». Su valor por defecto SHALL ser activada en
  instalaciones nuevas, con el interruptor visible en Ajustes para
  desactivarla.
- **FR-010**: Con independencia de esta función, la app SHALL seguir siendo
  plenamente usable sin red o si GitHub no responde: explorar, favoritos,
  historial, reproducción y descargas de episodios no deben verse afectados.
- **FR-011**: Las builds de depuración SHALL NOT recibir el aviso ni la
  comprobación manual de actualizaciones, porque su firma distinta impide
  instalar la APK publicada y solo produciría un error confuso del sistema.

### Key Entities *(include if feature involves data)*

- **Release publicada**: la última release estable del repositorio oficial,
  con su etiqueta de versión, el APK firmado publicado (con su tamaño y su
  huella SHA-256) y su condición de estable.
- **Preferencia de actualizaciones**: decisión persistida del usuario compuesta
  por si se comprueba automáticamente al abrir, cuándo fue la última
  comprobación con respuesta y qué versión concreta no debe volver a anunciarse.
- **Descarga de actualización**: el archivo APK descargado en el dispositivo
  durante el flujo iniciado por el usuario, con su progreso, su huella
  calculada y su estado (en curso, cancelada, verificada o descartada).

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Un usuario con una versión más nueva publicada puede llegar desde
  el aviso hasta el instalador del sistema en como máximo 3 acciones, sin salir
  de la app ni usar el navegador.
- **SC-002**: En las pruebas de aceptación, 0 actualizaciones ofrecidas cuando
  la versión instalada es igual o mayor que la última release, y 0 avisos
  cuando la respuesta del servicio es mal formada.
- **SC-003**: La comprobación automática realiza como máximo 1 consulta cada
  6 horas por dispositivo y exactamente 0 consultas con la preferencia
  desactivada.
- **SC-004**: Sin conexión, la app abre en el 100 % de las pruebas sin avisos de
  error por esta función y sin bloquear el arranque.
- **SC-005**: En las pruebas, el 100 % de las descargas con huella no
  coincidente o ausente son descartadas antes de llegar al instalador, y las
  canceladas no dejan archivo parcial residual.
- **SC-006**: Tras instalar una actualización por este flujo, el 100 % de los
  datos previos del usuario (servidores, credenciales, favoritos, historial y
  descargas) siguen presentes al reabrir la app.

## Assumptions

- La distribución sigue siendo la APK firmada con la misma clave publicada en
  GitHub Releases (fuera de Play Store); el procedimiento de publicación solo
  añade el asset con nombre estable `tolocharadio.apk` junto al versionado
  actual (Clarifications 2026-12-12).
- El mecanismo concreto de descarga dentro de la app (propio o del sistema) se
  decide en el plan; esta spec solo fija el comportamiento observable.
- En esta primera versión no se muestran las notas de la release: solo versión
  y tamaño (mismo alcance que tolochatracks). Mostrar el cuerpo de la release
  queda fuera de alcance.
- No hay actualización forzada: nunca se bloquea el uso ni se impone un plazo
  para actualizar.
- Quedan fuera de alcance la instalación desatendida (Android no la permite a
  una app normal), la descarga en segundo plano con la app cerrada, reanudar
  descargas interrumpidas y cualquier actualización automática de contenido.
- Las instalaciones anteriores a esta feature no recibirán nunca el aviso,
  porque el código que lo muestra aún no existe en ellas: deberán instalar a
  mano la primera versión que incorpore el actualizador. Hay que anunciarlo en
  las notas de esa release y en la documentación de instalación.
- La verificación manual de esta feature requiere un dispositivo o emulador con
  una build firmada con la misma clave que las releases publicadas; una build
  de depuración no puede ejercitar la instalación (de ahí FR-011).
- La misma funcionalidad ya existe y está verificada en tolochatracks
  (actualización desde GitHub Releases, archivado 2026-12-11); aquí se replica
  el comportamiento, no el código.
- La constitución v3.2.0 ya declara este destino externo, su frecuencia, la
  verificación de integridad y el permiso de instalación (Technology Stack →
  Seguridad); esta spec no añade destinos ni permisos nuevos.
