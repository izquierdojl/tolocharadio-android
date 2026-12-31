# Contrato: contenido compartido

Intent `ACTION_SEND`, `type = text/plain`, con `EXTRA_TEXT` y `EXTRA_SUBJECT`, envuelto en `createChooser`
con título «Compartir episodio» o «Compartir podcast».

| Caso | `EXTRA_TEXT` |
|---|---|
| Episodio con programa y web | `Título del episodio — Programa` + salto de línea + URL |
| Episodio sin web | `Título del episodio — Programa` |
| Episodio sin programa | `Título del episodio` |
| Podcast con autor y web | `Programa — Autor` + salto de línea + URL |
| Podcast sin autor ni web | `Programa` |

- Los valores en blanco se omiten, sin separadores sueltos.
- La URL sigue el filtro de [research.md](../research.md).
- Nunca contiene `feedUrl`, URL del servidor, URL de audio ni identificadores.
