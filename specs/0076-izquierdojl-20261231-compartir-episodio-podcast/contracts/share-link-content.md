# Contrato: enlace compartido en la app

## Panel de Android

`ACTION_SEND`, `text/plain`, con `createChooser`.

| Caso | `EXTRA_SUBJECT` | `EXTRA_TEXT` |
|---|---|---|
| Episodio | título del episodio | `Episodio — Programa` + salto de línea + URL |
| Podcast | nombre del programa | `Programa` + salto de línea + URL |

Los títulos salen de la respuesta del servidor. «Copiar enlace» copia solo la URL.

## URL

`base del servidor` (sin `/` final) + `path`; con «Empezar en mm:ss», `?t=<segundos>`. Se conserva el subdirectorio de la base.

## Textos

- Aviso: «Cualquiera con el enlace podrá escuchar este contenido sin cuenta, hasta que caduque o lo retires».
- Red privada: «La dirección del servidor es local: el enlace no funcionará fuera de esa red».
- Opción: «Empezar en mm:ss» (`h:mm:ss` a partir de una hora).
