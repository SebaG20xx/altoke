# AlToke: Tren Limache-Puerto

App para Android que te dice al toque cuánto le falta al próximo tren en tu estación, hacia Puerto o hacia Limache.

<p>
  <img src="play/captura-1.png" width="200" alt="Próximo tren en Viña del Mar">
  <img src="play/captura-2.png" width="200" alt="Aviso de tren atrasado en modo oscuro">
  <img src="play/captura-3.png" width="200" alt="Selector de estaciones con minutos">
  <img src="play/captura-4.png" width="200" alt="Mapa de la línea con trenes">
</p>

- Minutos al próximo tren, la hora a la que pasa y de dónde viene.
- Aviso cuando un tren viene atrasado.
- Mapa de toda la línea con los trenes en camino.
- Sugiere la estación más cercana (ubicación opcional, se usa solo en el teléfono).
- Modo claro y oscuro. Sin cuenta, sin publicidad, sin rastreo.

**App no oficial:** no pertenece a EFE ni a Metro Valparaíso (Merval). Los tiempos son los que publica el Merval y pueden tener diferencias con la realidad.

## Descargar

Baja el APK desde [Releases](../../releases). Requiere Android 8.0 o superior.

> El APK de GitHub y la versión de Google Play están firmados con llaves distintas: si cambias de una a otra, desinstala primero.

## Compilar

Requiere JDK 17+ y el SDK de Android.

```sh
cd android
./gradlew assembleRelease   # APK en app/build/outputs/apk/release/
./gradlew assembleDemo      # versión con trenes simulados, para capturas
```

Sin `android/keystore.properties` la versión release se firma con la llave de debug. Para firmar con tu llave, copia `keystore.properties.ejemplo` como `keystore.properties` y complétalo.

## Estructura

- `android/` — la app (Kotlin + Jetpack Compose).
- `web/` — sitio, [política de privacidad](https://altoke.sebag20xx.cl/privacidad/) y la versión web en `/app/`, publicado con Cloudflare Workers (`npx wrangler deploy`; para probar en local, `npx wrangler dev`).
  - `web/src/worker.js` — `/api/trenes`: la API del Merval no permite llamadas desde el navegador (no tiene CORS), así que el Worker consulta todas las estaciones y entrega una sola respuesta, guardada 20 s en caché.
  - `web/public/app/` — la webapp (HTML, CSS y JS sin compilación). Se puede instalar como app desde el navegador (PWA).
- `play/` — ícono, gráfico destacado y capturas de la ficha de Google Play.

## Licencia

El código se distribuye bajo la [GNU GPL v3](LICENSE): puedes usarlo, modificarlo y redistribuirlo, pero si publicas una versión modificada debes liberar su código con la misma licencia.

El nombre "AlToke" y su ícono no están incluidos en la licencia: si publicas una versión modificada, usa otro nombre y otro ícono.

## Créditos

Tipografía [Barlow Semi Condensed](https://fonts.google.com/specimen/Barlow+Semi+Condensed), licencia SIL Open Font License 1.1.

Contacto: contacto@sebag20xx.cl
