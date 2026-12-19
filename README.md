# Fernando IPTV

Reproductor de listas M3U para televisores con Google TV / Android TV. Muestra los canales en una grilla con su logo, los agrupa por categoría y los reproduce a pantalla completa.

## Cómo generar el APK con GitHub

1. Crea un repositorio nuevo en github.com (puede ser privado).
2. Sube todo el contenido de esta carpeta, incluida la carpeta oculta `.github`. Desde la web: *Add file > Upload files* y arrastra las carpetas.
3. Entra a la pestaña **Actions**. La compilación arranca sola al subir los archivos y tarda unos 5 minutos.
4. Cuando termine con el check verde, abre la ejecución y descarga **FernandoIPTV-apk** en la sección *Artifacts*. Es un .zip que trae `FernandoIPTV.apk`.

## Cómo instalarlo en el televisor

- En el TV: *Configuración > Sistema > Acerca de*, pulsa siete veces "Compilación del SO" para activar opciones de desarrollador.
- Instala la app **Downloader** (de AFTVnews) desde Google Play y dale permiso de instalar apps desconocidas.
- Sube el APK a un enlace directo (Google Drive con enlace público funciona) y ábrelo en Downloader. También puedes pasarlo por USB y abrirlo con un explorador de archivos.

## Lista de canales

La app trae 96 canales colombianos incluidos (públicos, regionales, locales, religiosos y musicales) y los muestra apenas se abre. Para cambiar la lista o actualizarla edita `app/src/main/assets/canales.m3u` y vuelve a subir el archivo a GitHub: se compila un APK nuevo.

Si quieres probar otra lista sin recompilar:

- **Lista por URL**: escribe el enlace directo a tu archivo .m3u. Para escribir más cómodo usa el teclado de la app Google TV en el celular.
- **Abrir archivo**: si copiaste el .m3u al televisor (USB o una app de archivos).

La app recuerda la última lista. Para volver a la incluida, abre "Lista por URL" y elige "Usar lista incluida".

## Controles

| En la grilla | En el reproductor |
|---|---|
| Flechas para moverte, OK para abrir | Arriba / abajo: canal siguiente o anterior |
| Fila superior: filtrar por categoría | OK: mostrar controles |
| | Atrás: volver a la grilla |

Los botones CH+ y CH- del control también cambian de canal.

## Notas técnicas

- Kotlin, minSdk 21, targetSdk 34.
- Reproducción con AndroidX Media3 (ExoPlayer) con soporte HLS (.m3u8) y MPEG-TS por HTTP.
- Logos con Coil.
- Se permite tráfico HTTP porque muchos canales no usan HTTPS.
- Algunos canales de una lista pública dejan de funcionar con el tiempo o están geobloqueados; en ese caso la app muestra el aviso y puedes pasar al siguiente.
