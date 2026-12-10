# Publicar en Google Play

Qué declarar en Play Console para SkiApp 0.2.0. Todo sale de lo que hace la app:

- Anuncios recompensados de AdMob, siempre a petición del jugador, con el consentimiento de UMP.
- La partida se guarda en el móvil y en la copia de seguridad de Android, si el jugador la tiene
  activada (solo la partida: `res/xml/data_extraction_rules.xml` y `backup_rules.xml`). No hay
  cuentas, servidores ni analíticas propias.
- Compras dentro de la app con Google Play Billing: tres packs de Cristales, una oferta al día e
  «Ingresos ×2 para siempre» ([tienda.md](tienda.md)). **En Play Console todavía no hay ningún
  producto creado.** Hasta que los haya, la tienda de la versión de publicación dice que no está
  disponible. Los pasos están en [Compras dentro de la app](#compras-dentro-de-la-app).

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
6. **Prueba la versión de publicación en un móvil.** La de depuración no pasa por R8; la de
   publicación sí, y R8 puede romper cosas que solo se ven al abrirla. Ya pasó: ver
   [La versión R8 no abría](../README.md#la-versión-r8-no-abría). Antes de subir cada versión,
   ábrela y juega un rato, con la prueba interna de Play o instalando el APK firmado.
7. **Compras.** Antes de publicar una versión con la tienda, sigue
   [Compras dentro de la app](#compras-dentro-de-la-app): el perfil de pagos, los cinco productos y
   una prueba cerrada con testers de licencia.

## Anuncios

- ¿La app contiene anuncios? **Sí.**
- Son solo recompensados: el jugador decide verlos (Turbo, «Doblar» y +25 % de Cristales). No hay
  intersticiales, banners ni anuncios que salgan solos.

## Compras dentro de la app

La tienda está hecha y probada con una tienda de pruebas ([tienda.md](tienda.md)), pero en Play
Console no hay nada. **No lo hagas hasta que decidas publicar la tienda.**

1. **Perfil de pagos.** En Play Console, crea el perfil de pagos (la cuenta de comerciante). Sin
   él no se pueden crear productos de pago.
2. **La dirección pública.** Con compras dentro de la app, Google Play enseña en la ficha la
   dirección completa del perfil de pagos
   ([ayuda de Play Console](https://support.google.com/googleplay/android-developer/answer/13634081)).
   Con una cuenta personal, esa dirección es la tuya. Según la prensa, todas las cuentas tienen que
   declarar si son comerciantes antes del 1 de febrero de 2027, y desde el 1 de marzo de 2027 las
   cuentas personales que lo sean enseñarán también un teléfono. Compruébalo en Play Console antes
   de publicar.
3. **Una versión con la tienda en Play.** Play Console solo deja crear productos cuando ya hay
   subida una versión que usa Play Billing. Sube antes el `.aab` a una prueba interna o cerrada.
4. **Los productos.** Crea estos cinco productos únicos (in-app), activos, con estos ID exactos. La
   app los busca por su ID, y un ID no se puede cambiar ni volver a usar aunque se borre el
   producto.

   | ID | Nombre | Precio en España | Qué hace la app con él |
   |---|---|---:|---|
   | `cristales_25` | Puñado de Cristales | 0,99 € | Da 25 Cristales y lo consume |
   | `cristales_80` | Saco de Cristales | 2,99 € | Da 80 Cristales y lo consume |
   | `cristales_200` | Cofre de Cristales | 5,99 € | Da 200 Cristales y lo consume |
   | `cristales_oferta` | Oferta del día: 120 Cristales | 2,99 € | Da 120 Cristales y lo consume |
   | `ingresos_x2` | Ingresos ×2 para siempre | 4,99 € | Da el ×2 y lo confirma: no se consume nunca |

   Play pone los precios de los demás países a partir del de España (en la UE, con IVA). Se pueden
   retocar a mano.
5. **Prueba cerrada con testers de licencia.** En Configuración → Pruebas de licencia, añade las
   cuentas de Google de los testers: pagan con tarjetas de prueba y no se les cobra
   ([guía de Google](https://developer.android.com/google/play/billing/test)). Comprueba en un
   móvil:
   - una compra de cada producto, y que los packs se pueden volver a comprar;
   - cerrar la ventana de pago sin comprar;
   - un pago pendiente (la tarjeta de prueba lenta) que se completa más tarde: llega con el aviso
     «Ha llegado tu compra»;
   - un pago rechazado;
   - que el ×2 vuelve al reinstalar y en otro móvil con la misma cuenta, también con «Restaurar
     compras»;
   - que la oferta sale (media hora de juego y la Cumbre abierta) y que «Ver» lleva a «Comprar».
6. **Formularios.** La clasificación del contenido y la seguridad de los datos (abajo), y la
   política de privacidad ([privacidad.md](privacidad.md)): hay que añadir las compras.
7. **Reembolsos.** Sin servidor, la app no se entera de los reembolsos: quien devuelva el ×2 se lo
   queda ([tienda.md §4](tienda.md#4-cerrar-temporada-reiniciar-y-reinstalar)). Se acepta.
   Detectarlos pediría un servidor que consulte a Google las compras anuladas.

## ID de publicidad

- ¿La app usa el ID de publicidad? **Sí.** Lo usa el SDK de AdMob, que añade el permiso
  `com.google.android.gms.permission.AD_ID`.
- Para qué: **Publicidad o marketing**, **Estadísticas** y **Prevención de fraudes, seguridad y
  cumplimiento**.

## Seguridad de los datos

La app no recoge nada por su cuenta: la partida solo sale del móvil en la copia de seguridad de
Android, que va a la cuenta de Google del jugador y que tú no recibes. Lo que hay que declarar es lo
que recoge el SDK de anuncios de Google en cuanto empieza a cargar anuncios (desde la Zona media),
y quizá las compras (al final de esta sección).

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

**Las compras.** La app no manda nada de las compras a ningún sitio. Solo guarda en el móvil el
token de cada una, para no darla dos veces, y eso no se declara porque no sale del móvil. El pago lo
hace Google Play con su biblioteca (Play Billing). La ayuda de Google no deja claro si eso cuenta
como recogido por la app. Por un lado, define «recoger» como enviar datos fuera del móvil, también
desde las bibliotecas de la app
([ayuda de Play Console](https://support.google.com/googleplay/android-developer/answer/10787469)).
Por otro, pone «usa la Billing Library de Google Play» como ejemplo de acceso a información
financiera ([guía para desarrolladores](https://developer.android.com/privacy-and-security/declare-data-use)).
Lo prudente es declararlo:

| Tipo de dato | Recogido | Compartido | Para qué |
|---|---|---|---|
| Información financiera: historial de compras | Sí | No | Funcionalidad de la app |

Es opcional: solo si el jugador compra. La decisión es tuya: revisa la ayuda de Google antes de
enviar el formulario.

## Clasificación del contenido (cuestionario IARC)

- Categoría: **Juego**.
- Violencia, miedo, sexo, lenguaje malsonante, drogas y humor grosero: **No**.
- Apuestas o juegos de azar: **No**. No hay apuestas, ni simuladas ni con dinero real, ni cajas de
  botín: cada compra da siempre lo que dice.
- ¿Los jugadores pueden comunicarse o compartir contenido? **No.** ¿Se comparte la ubicación?
  **No.**
- ¿Compras digitales? **Sí**: Cristales e «Ingresos ×2 para siempre». La ficha dirá que hay
  compras dentro de la app. No hay compras al azar.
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
| `com.android.vending.BILLING` | Google Play Billing Library: las compras dentro de la app |
| `ACCESS_ADSERVICES_AD_ID`, `ACCESS_ADSERVICES_ATTRIBUTION`, `ACCESS_ADSERVICES_TOPICS` | SDK de AdMob: Privacy Sandbox de Android |
| `WAKE_LOCK`, `FOREGROUND_SERVICE` | WorkManager y la API de medición, que trae el SDK de AdMob |
| `com.skiapp.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` | AndroidX: interno de la app |
