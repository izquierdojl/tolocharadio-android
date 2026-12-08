# Quickstart: validación de Descargas

## Requisitos

Dispositivo o emulador, un servidor con podcasts y descargas habilitadas (dos para el paso 6).

## Gates

```bash
./gradlew assembleDebug testDebugUnitTest detekt ktlintCheck lintDebug
./gradlew connectedDebugAndroidTest
```

## Escenarios

1. **Actualización**: instalar la versión anterior, descargar dos episodios y actualizar. Aparecen en «Descargas» con título y tamaño, y se reproducen.
2. **Lista**: descargar de dos programas. Se ven progreso, programa, tamaño y total.
3. **Sin conexión**: activar modo avión y reiniciar la app. El menú muestra «Descargas», la lista se ve y un episodio suena.
4. **Borrado**: eliminar uno, luego una selección y luego todas. Cancelar no borra nada. Las filas del programa vuelven a «no descargado».
5. **Borrar lo que suena**: la confirmación avisa, el audio se detiene y al reanudar sigue en línea desde la misma posición.
6. **Dos servidores**: cambiar de servidor. Las descargas del otro muestran su nombre y solo se pueden eliminar.
7. **Reintento**: provocar un fallo (cortar la red y cancelar desde el sistema) y reintentar.
8. **Persistencia (riesgo de D1)**: con una descarga completada, ejecutar la limpieza en reposo del proveedor de descargas con la fecha del dispositivo adelantada 8 días. El archivo debe seguir. Anotar el resultado en `research.md`.

Pasos del escenario 8: desactivar la hora automática, adelantar la fecha 8 días, localizar el identificador del trabajo y forzarlo.

```bash
adb shell dumpsys jobscheduler | grep -i -B2 -A4 DownloadIdleService
adb shell cmd jobscheduler run -f com.android.providers.downloads <JOB_ID>
```

El paquete y el identificador son los que muestre el primer comando. Al terminar, restaurar la hora automática.

9. **Posición protegida (FR-015)**: escuchar en línea un episodio descargado hasta el minuto 5 y cerrar la app. En modo avión, reproducirlo desde «Descargas» un minuto, recuperar la red y comprobar que el servidor sigue en el minuto 5.
10. **Letra grande**: con el tamaño de letra al máximo, la lista se desplaza y todas las acciones siguen accesibles.

## Resultado (2026-12-08, emulador API 37)

- Gates y las 173 pruebas instrumentadas, en verde.
- Con datos sembrados y sin conexión: acceso desde el menú, lista y total, reproducción local, borrado del episodio que sonaba y letra al máximo.
- Descarga antigua (destino en la caché del sistema): rescatada a `kept/` al arrancar.
- **Sin ejecutar** por falta de un servidor real y un dispositivo físico: escenarios 2, 6, 7 y 9 de principio a fin, y la actualización desde la versión publicada (escenario 1). Su lógica está cubierta por pruebas unitarias y de migración.

**Cierre (2026-12-08)**: el usuario verificó manualmente en el emulador, con su servidor, los escenarios que aquí figuraban sin ejecutar y dio todos por buenos (T039).
