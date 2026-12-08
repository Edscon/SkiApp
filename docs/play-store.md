# Publicar en Google Play

Qué declarar en Play Console para SkiApp 0.2.0. Todo sale de lo que hace la app:

- Anuncios recompensados de AdMob, siempre a petición del jugador, con el consentimiento de UMP.
- La partida se guarda en el móvil y en la copia de seguridad de Android, si el jugador la tiene
  activada (solo la partida: `res/xml/data_extraction_rules.xml` y `backup_rules.xml`). No hay
  cuentas, servidores ni analíticas propias.
- No hay compras dentro de la app.

> Google cambia de vez en cuando estos formularios y la información que publica sobre su SDK de
> anuncios. Antes de enviar, compara la sección «Seguridad de los datos» con la página de Google
> sobre los datos que recoge el SDK de Google Mobile Ads («Play data disclosure», en la
> documentación de AdMob para Android).

## Antes de la primera versión

1. **AdMob.** Crea la app y un bloque de anuncios **recompensados**. Pon sus IDs en
   `local.properties` (`admob.appId` y `admob.rewardedId`, ver el README). La versión de depuración
   usa siempre los de prueba. Sin ellos, empaquetar la release (`bundleRelease`, `assembleRelease`)
   falla y dice qué falta; con `-PallowTestAds` se empaqueta con los de prueba, solo para probarla.
2. **Mensaje de consentimiento.** En AdMob → Privacidad y mensajes, crea y publica un mensaje del
   RGPD (UE, Reino Unido y Suiza). Sin ese mensaje, UMP no enseña ningún formulario.
3. **app-ads.txt.** Publícalo en la web de desarrollador que pongas en la ficha de Play.
4. **Política de privacidad.** Adapta el borrador de [privacidad.md](privacidad.md) y publícalo en
   una URL pública.
5. **App Bundle firmado.** Play pide un `.aab`: `./gradlew bundleRelease` (queda en
   `app/build/outputs/bundle/release/`). Fírmalo con tu clave de subida, o añade un `signingConfig`.
   Cada versión que subas necesita un `versionCode` mayor que la anterior (en
   `app/build.gradle.kts`; la 0.2.0 es la 2).

## Anuncios

- ¿La app contiene anuncios? **Sí.**
- Son solo recompensados: el jugador decide verlos (Turbo, «Doblar» y +25 % de Cristales). No hay
  intersticiales, banners ni anuncios que salgan solos.

## ID de publicidad

- ¿La app usa el ID de publicidad? **Sí.** Lo usa el SDK de AdMob, que añade el permiso
  `com.google.android.gms.permission.AD_ID`.
- Para qué: **Publicidad o marketing**, **Estadísticas** y **Prevención de fraudes, seguridad y
  cumplimiento**.

## Seguridad de los datos

La app no recoge nada por su cuenta: la partida solo sale del móvil en la copia de seguridad de
Android, que va a la cuenta de Google del jugador y que tú no recibes. Lo que hay que declarar es lo
que recoge el SDK de anuncios de Google en cuanto empieza a cargar anuncios (desde la Zona media).

> **La copia de seguridad de Android.** La ayuda de Google sobre esta sección no habla de ella. Llama
> «recoger» a enviar datos fuera del móvil, pero no pide declarar lo que va cifrado de extremo a
> extremo y nadie más que el emisor y el receptor puede leer. La copia de Android va así en Android 9
> o más con bloqueo de pantalla, y tú no puedes leerla en ningún caso. Por eso no se declara aquí. La
> decisión es tuya: revisa la ayuda de Google antes de enviar el formulario.

| Tipo de dato | Recogido | Compartido | Para qué |
|---|---|---|---|
| Ubicación aproximada (sale de la dirección IP) | Sí | Sí | Publicidad, estadísticas y prevención de fraude |
| Actividad en la app: interacciones (aperturas, anuncios vistos y tocados) | Sí | Sí | Publicidad, estadísticas y prevención de fraude |
| Información y rendimiento de la app: fallos y diagnóstico | Sí | Sí | Estadísticas y prevención de fraude |
| Dispositivo u otros identificadores (ID de publicidad, ID de conjunto de apps) | Sí | Sí | Publicidad, estadísticas y prevención de fraude |

- ¿Se cifran en tránsito? **Sí** (el SDK usa HTTPS).
- ¿Es obligatoria la recogida? **Sí**: el SDK la hace para poder cargar anuncios. En la UE, el
  consentimiento decide si los anuncios son personalizados.
- ¿Se pueden pedir que se borren? La app no guarda datos del jugador fuera del móvil (borrarla o
  reiniciar la partida los elimina). La copia de seguridad de Android está en la cuenta de Google del
  jugador, que puede borrarla desde allí. Los del SDK los trata Google: el jugador puede restablecer o
  eliminar su ID de publicidad en los ajustes de Android y, en la UE, cambiar el consentimiento en
  Ajustes → Privacidad de anuncios.

## Clasificación del contenido (cuestionario IARC)

- Categoría: **Juego**.
- Violencia, miedo, sexo, lenguaje malsonante, drogas y humor grosero: **No**.
- Apuestas o juegos de azar: **No**. No hay dinero real, ni apuestas simuladas, ni cajas de botín.
- ¿Los jugadores pueden comunicarse o compartir contenido? **No.** ¿Se comparte la ubicación?
  **No.**
- ¿Compras digitales? **No.**
- Resultado esperado: para todos los públicos (PEGI 3, ESRB «Everyone»).

## Público objetivo

- Edades: **18 años o más**.
- El contenido es para todos los públicos (PEGI 3, arriba); el público objetivo es otra cosa: a
  quién va dirigida la app. No limita quién puede descargarla (eso lo marca la clasificación).
- Por qué 18 o más: así todos los jugadores llegan a la edad de consentimiento digital de cualquier
  país de la UE (entre 13 y 16) y la app queda fuera de la política de Familias (SDK de anuncios
  certificado para familias y peticiones marcadas como dirigidas a niños). Las peticiones de
  anuncios van marcadas como no dirigidas a niños ni a menores de la edad de consentimiento
  (`AdMobAds.FOR_CHILDREN = false`).
- **Anuncios aptos para todos los públicos (G)**, como el juego: cada petición lleva
  `MAX_AD_CONTENT_RATING_G` (`AdMobAds.REQUESTS`; lo comprueba `AdRequestsTest`). En AdMob →
  Controles de bloqueo, pon también la clasificación máxima de los anuncios en **G**, para que
  coincida.

## Otros formularios

- Acceso a la app: toda la funcionalidad está disponible sin cuenta ni contraseña.
- App de noticias, de salud, financiera o gubernamental: **No**.
- Ficha: categoría **Juegos → Simulación**, correo de contacto y URL de la política de privacidad.

## Permisos

Solo uno se pide al jugador, el de los avisos, y solo desde Android 13:

| Permiso | Quién lo añade y para qué |
|---|---|
| `INTERNET` | La app, para los anuncios |
| `POST_NOTIFICATIONS` | La app, para el aviso «Tu estación está a tope». Se pide al cerrar el primer «Mientras no estabas…», nunca al abrir la app |
| `ACCESS_NETWORK_STATE` | SDK de AdMob: saber si hay conexión |
| `com.google.android.gms.permission.AD_ID` | SDK de AdMob: ID de publicidad |
| `ACCESS_ADSERVICES_AD_ID`, `ACCESS_ADSERVICES_ATTRIBUTION`, `ACCESS_ADSERVICES_TOPICS` | SDK de AdMob: Privacy Sandbox de Android |
| `WAKE_LOCK`, `FOREGROUND_SERVICE` | WorkManager y la API de medición, que trae el SDK de AdMob |
| `com.skiapp.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` | AndroidX: interno de la app |
