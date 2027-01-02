# Validación

Requisitos: dispositivo o emulador, servidor con podcasts y un programa con web y otro sin ella.

```bash
./gradlew testDebugUnitTest
./gradlew detekt ktlintCheck lintDebug
./gradlew assembleDebug
```

Comprobar el texto según [contracts/share-content.md](./contracts/share-content.md):

1. Pulsación larga en un episodio → «Compartir».
2. Ficha del episodio → icono de compartir, también en pantalla de 360 dp.
3. Reproductor completo → compartir; el audio no se detiene.
4. Ficha del programa y vista previa de Descubrir (sin suscribirse).
5. Favoritos con un programa no suscrito: aparece el nombre del programa.
6. Episodio reproducido desde descargas, sin red: el panel se abre en unos 2 s como máximo.
7. Cerrar el panel sin elegir: no cambia nada.

## Resultado (2026-12-31)

- Automático: `testDebugUnitTest`, `detekt`, `ktlintCheck`, `lintDebug`, `assembleDebug` y `compileDebugAndroidTestKotlin` correctos.
- Manual en emulador `Medium_Phone_API_37.0`:
  - Correctos: pasos 1 a 4 (ficha de episodio, ficha de programa, vista previa y menú a 360 dp de ancho) y 7.
  - Correcto sin red: compartir desde el menú de un episodio ya visible.
  - Correcto: una emisora en reproducción sigue sonando al compartir un programa.
  - Pasos 5 (favorito de un programa no suscrito) y 6 (descargas sin red): verificados manualmente por el usuario (2026-12-31).

---

# Entrega 2: enlaces compartidos

Requisitos: móvil real y servidor por HTTPS con la función (el contenedor local la tiene; la imagen publicada, desde 0.56.0). Automático: los mismos comandos de la entrega 1.

1. Compartir un episodio: diálogo con 30 días y aviso; cancelar no crea nada.
2. Crear y enviar por una app de mensajería; revisar la vista previa.
3. Abrir el enlace en un navegador sin sesión.
4. «Copiar enlace» y pegar: la misma URL.
5. Con el episodio en el reproductor, «Empezar en mm:ss»: abre en ese punto y el audio de la app sigue.
6. Pulsar «Crear» dos veces seguidas: un solo enlace en la lista.
7. Compartir un podcast desde su ficha y desde la vista previa de Descubrir.
8. Configuración → «Enlaces compartidos» → «Retirar»: el enlace deja de funcionar.
9. Girar la pantalla con el enlace creado: sigue disponible y el panel no se reabre.
10. Servidor con IP privada: aparece el aviso.
11. Servidor sin la función: «Compartir» envía texto y no hay entrada en Configuración.
12. Sin conexión: error comprensible y se puede reintentar.

## Resultado de la entrega 2 (2027-01-02)

- Automático: `testDebugUnitTest` (1325 tests, 0 fallos), `detekt`, `ktlintCheck`, `lintDebug`, `assembleDebug` y `compileDebugAndroidTestKotlin` correctos. Los tests instrumentados se compilan, no se han ejecutado.
- Manual en emulador `Medium_Phone_API_37.0` contra un contenedor local 0.55.3 por HTTP (excepción temporal solo en debug, no commiteada): el usuario confirma que funciona (2027-01-02).
- Pendiente de T046: móvil real, servidor por HTTPS y vista previa en una app de mensajería.
