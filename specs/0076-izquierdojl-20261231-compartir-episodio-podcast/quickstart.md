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
