# Contrato de UI: Descargas

No hay cambios en la API del servidor. Los estados y acciones están en [data-model.md](../data-model.md).

## Acceso

- Cajón: «Descargas», entre el temporizador y «Servidores». Visible si el servidor activo ofrece podcasts o hay alguna descarga.
- Configuración → Descargas: fila «Gestionar descargas».
- Ruta: `downloads`.

## Pantalla

| Zona | Contenido |
|------|-----------|
| Cabecera | «Descargas»; subtítulo con número y espacio total; «Eliminar todas» (solo con elementos) |
| Fila | título; programa; tamaño y estado; servidor si no es el activo |
| Acciones de fila | reproducir o reintentar según estado; eliminar |
| Selección | pulsación larga; cabecera con «N seleccionadas», cancelar y eliminar; Atrás sale de la selección |
| Vacío | «No tienes descargas» y cómo descargar un episodio |

## Confirmación de borrado

- Indica cuántas descargas y cuánto espacio liberan.
- Si incluye la cargada en el reproductor desde su archivo (sonando o en pausa): «Se detendrá la reproducción.»
- Botones: «Eliminar» y «Cancelar».

## Mensajes

| Caso | Texto |
|------|-------|
| Borrado correcto | «Descarga eliminada.» / «N descargas eliminadas.» |
| Reintento iniciado | «Descarga iniciada.» |
| Una descarga en curso pasa a fallida | «No se pudo completar la descarga. Puedes reintentarla.» |
| Error de red o servidor | mensaje de `userMessage()` |

## Accesibilidad

Cada icono tiene `contentDescription` con la acción y el título. El estado se expresa con texto, no solo con color.
