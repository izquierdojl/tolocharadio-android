# Bug Verification: audio duplicado y cola parada al emitir en Chromecast

- **Slug**: 0074-izquierdojl-20261226-cast-reconexion-audio-duplicado
- **Tested**: 2026-12-26
- **Assessment**: ./assessment.md
- **Fix**: ./fix.md
- **Result**: verified (episodios y cola; radio en emisión larga sin probar)

## Summary

El móvil no volvió a sonar a la vez que el receptor: ni en 19 min de emisión con la pantalla apagada, ni en tres cambios de episodio seguidos, ni al cortar el Wi-Fi. La notificación y el primer plano se mantienen entre episodios. Falta la radio en emisión larga.

## Checks Performed

| Check | Command / Action | Result | Notes |
|-------|------------------|--------|-------|
| Reproducción con episodio | Emisión manual al Chromecast «Dormitorio», 18:09:30-18:28:38 | pass | Versión `.bug0074` del commit `e25ad23`, Xiaomi M2101K7AG, Android 17 |
| Avance de la cola en Cast | Prueba manual, 18:32:33-18:37:19 | pass | Un cambio automático a las 18:35:51 con la pantalla apagada; el siguiente sonó 2 s después |
| Primer plano tras el cambio de episodio, `e25ad23` | Registro de la misma prueba | fail | Retirado a las 18:35:51; Android rechazó recuperarlo. Motivó la segunda corrección |
| Cola y primer plano, `c8636ef` | Prueba manual, 18:48:33-18:55:40 | pass | Tres cambios automáticos (18:50:13, 18:52:46, 18:54:56) con la pantalla apagada; cada uno sonó en 2 s o menos y el primer plano no se perdió |
| Corte de Wi-Fi, `c8636ef` | Wi-Fi apagado de 18:55:42 a 18:55:50, conectado a las 18:55:54 | pass | Suspendida a las 18:55:44 y terminada a las 18:55:59; el móvil calló y dejó el episodio en pausa en 1225 s. No se recuperó la sesión |
| Final de la cola | Prueba manual | not-run | El cuarto episodio se interrumpió con el corte de Wi-Fi |
| Radio en Cast más de 15 min | Prueba manual | not-run | Solo 80 s en Cast (18:31:12). La emisora de las 18:56:17 sonó en el móvil: la sesión Cast ya había terminado |
| Tests, regresión y análisis | `./gradlew assembleDebug testDebugUnitTest detekt ktlintCheck lintDebug` | pass | 1247 tests, 0 fallos, con la segunda corrección incluida |

## Output Excerpts

- `WakeLock` `tolocharadio:cast` retenido durante la emisión y soltado a las 18:29:08, 30 s después de la pausa.
- CPU dormida: 0 veces durante la emisión, con `device_idle=full` desde las 18:12:29. En el fallo original durmió 28 s seguidos antes del corte.
- Audio de la app en el móvil: ninguno. Sesiones suspendidas o terminadas: ninguna.
- Posición continua de 73 s a 1207 s; 49 respuestas del servidor, todas 200, con renovación de sesión a las 18:22.
- El final de esa emisión fue voluntario: pausa y parada desde la notificación.
- Cola: el primer episodio salió de la cola del servidor a las 18:35:51 y el segundo avanzó hasta 86 s sin saltos ni audio en el móvil.
- Con `e25ad23`: `18:35:53.060 Background started FGS: Disallowed [... uidState: SVC; BFGS denied: true ...]` y `startForegroundService() not allowed`, dos veces. El primer plano no volvió hasta las 18:37:19, con la app abierta.
- Con `c8636ef`: ningún `Disallowed`; `+fg` a las 18:48:16 y sin retirarse hasta las 18:56:16, ya con la app abierta. CPU dormida: 0 veces.
- Corte: `Sesión Cast suspendida reason=2260` y, 15 s después, `Sesión Cast terminada: userInitiated=false code=2260 reason=8`, cerrada por Google Play Services.

## Residual Risks

- Google Play Services cierra la sesión a los 15 s de suspenderla, así que un corte más largo no se recupera solo: el receptor acaba lo que suena, la cola no sigue y hay que volver a conectar. El límite propio de 5 min casi nunca llega a actuar.
- La vuelta de una sesión suspendida (reconexión en menos de 15 s) no se ha visto en dispositivo.
- Consumo de batería al emitir durante horas sin medir.

## Recommendation

Cerrar: con episodios, el síntoma original y la parada de la cola quedan resueltos en dispositivo. El usuario decide cerrarlo el 2026-12-26 sin la prueba de radio de más de 15 min, que hará más adelante. La radio usa la misma protección (`isCastActive` y `WakeLock`), pero eso no se ha comprobado en una emisión larga; si falla, reabrir con `/speckit-bug-assess`.
