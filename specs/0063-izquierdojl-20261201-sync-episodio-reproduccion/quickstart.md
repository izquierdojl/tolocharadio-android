# Quickstart: validar la sincronización del episodio

## Requisitos

- JDK 17+ y Android SDK (`ANDROID_HOME`).
- Instancia TolochaRadio >= 0.45.0 con podcasts, y la web abierta con la misma
  cuenta (segundo dispositivo). Para compatibilidad, una instancia 0.44.x.

## Gates

```bash
./gradlew assembleDebug
./gradlew testDebugUnitTest
./gradlew detekt ktlintCheck lintDebug
./gradlew connectedDebugAndroidTest   # con dispositivo o emulador
```

## Guion manual

| # | Pasos | Esperado |
|---|---|---|
| 1 | Web: dejar un episodio en 12:00. Android: abrir la app | Panel en pausa en 12:00, sin notificación; play continúa |
| 2 | Android: pausar en 10:00. Web: avanzar a 30:00. Android: a segundo plano y volver | Progreso sigue en 30:00 y el panel muestra 30:00 |
| 3 | Web: elegir otro episodio con Android en pausa y visible | En <= 30 s aparece el nuevo en pausa |
| 4 | Web: terminar o quitar el actual | El panel de Android se vacía |
| 5 | Android sonando; web cambia de episodio | Android no cambia |
| 6 | Reproducir en Android desde lista, cola, notificación y auriculares | La web muestra ese episodio como actual |
| 7 | Cerrar con el botón del panel | Panel vacío; episodio primero en «A continuación» |
| 8 | Pasar a radio; temporizador; «Stop» de la notificación | El actual se conserva; tras temporizador o Stop queda en pausa en el panel |
| 9 | Reordenar en la web mientras suena y dejar terminar | Suena el nuevo primero, en su posición |
| 10 | Vista de cola: pausar, quitar cabecera, vaciar, encolar el actual | Según `contracts/current-episode.md`; aviso «Ya está en reproducción» |
| 11 | Cambiar de servidor con episodio cargado | Posición guardada, reproductor vacío, actual intacto en el origen |
| 12 | Cast: reproducir y dejar la app en primer plano | Sin cambios por sincronización |
| 13 | Instancia 0.44.x: reproducir, cerrar, abrir cola | Sin errores ni cabecera; la cola funciona |
| 14 | Auriculares Next/Previous | Siguen saltando en el tiempo |
