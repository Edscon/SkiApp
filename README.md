# SkiApp

Juego incremental y de gestión para Android en el que diriges una estación de esquí. Empiezas con
una colina, una cinta transportadora y una pista verde. Vendes forfaits tocando la Taquilla,
inviertes lo que ganas y la conviertes en un gran dominio esquiable.

La estética es plana y clara: los esquiadores son puntos que hacen cola, suben en los remontes y
bajan por las pistas en tiempo real. La longitud de la cola **es** el indicador de saturación.

Con la Cumbre abierta puedes **cerrar la temporada**: la estación vuelve a empezar y ganas
**Cristales**. Cada Cristal da +2 % de ingresos para siempre, y se gastan en ventajas permanentes.
Cada temporada va más deprisa que la anterior.

Con 90 Cristales ganados se estrena **la Gran Estación**: una montaña más grande, con 4 zonas,
teleférico, snowpark y contenido nuevo. La mudanza es para siempre, y se conservan los Cristales,
las ventajas, los logros y los récords.

Por el camino hay 30 **logros**, como abrir la Cumbre, llegar a 5 estrellas o tener todos los
servicios. Cada uno da +1 % de ingresos para siempre.

Y mientras juegas, cada 8–15 min cruza una **nube de nevada**. Si la tocas, nieva durante un minuto
y los ingresos se triplican. Si se escapa, no pasa nada.

Desde la Zona media hay **anuncios recompensados**, siempre opcionales: el **Turbo** (ingresos ×2
durante 1 h por anuncio, hasta 4 h, también con la app cerrada), doblar lo ganado mientras no
estabas y +25 % de Cristales al cerrar la temporada. No hay banners ni anuncios que salgan solos.

En Progreso está **«Comprar»**, una tienda con dinero real que de momento funciona en modo de
pruebas: packs de Cristales para las ventajas, «Ingresos ×2 para siempre» (se suma al Turbo y a la
nevada) y, como mucho una vez al día, una oferta. Quien no paga juega igual. Detalles en
[docs/tienda.md](docs/tienda.md).

Si lo permites, el móvil te avisa cuando la estación llega al tope de lo que gana sin ti: «Tu
estación está a tope: vuelve a cobrar».

Al tocar el dinero, los esquiadores o la estrella de arriba, un pop-up explica la cifra: su valor
exacto y de dónde sale.

Una estrella en la esquina del icono marca siempre la compra que más capacidad da por su precio.
Cuando falta capacidad, el aviso «Cuello de botella» lleva hasta ella.

Cada tarjeta dice cuánto cambiarían tus ingresos al comprarla: «Ingresos ahora: +12 %». Suben si
faltaba capacidad. Bajan si traes más esquiadores de los que caben: no entran más, y los que
esperan están menos contentos y gastan menos.

Al empezar, un mensaje dice el objetivo: llegar a la Gran Estación. La primera vez que se puede
cerrar la temporada, otro explica qué pasa al cerrarla y cuántos Cristales darían.

Las cifras van en la escala larga: 1,2 K · 3,4 M · 5,6 mil M · 7,8 B (billones) · 9,1 mil B ·
2,5 T (trillones)…

<p>
  <img src="docs/img/inicio.png" width="240" alt="Primera partida: colina, cinta, pista verde y Taquilla">
  <img src="docs/img/cuello_botella.png" width="240" alt="Cuello de botella en los remontes: cola naranja y roja">
  <img src="docs/img/zona_media.png" width="240" alt="Tarjeta para abrir la Zona media">
</p>
<p>
  <img src="docs/img/cumbre.png" width="480" alt="La montaña entera con la Cumbre abierta">
  <img src="docs/img/progreso.png" width="240" alt="Hoja Progreso: Cristales, cerrar la temporada y tienda de ventajas">
</p>
<p>
  <img src="docs/img/gran_llegada.png" width="240" alt="Llegada a la Gran Estación: la montaña entera antes de bajar al Valle">
  <img src="docs/img/gran_estacion.png" width="480" alt="La Gran Estación con los Picos abiertos, el snowpark y el teleférico de pico a pico">
</p>
<p>
  <img src="docs/img/logros.png" width="240" alt="Hoja Progreso: los tres logros más cercanos, cada uno con su barra y su porcentaje">
  <img src="docs/img/nevada.png" width="240" alt="Nevada: copos sobre la montaña, el aviso «¡Nevada! Ingresos ×3 durante 1 min» y «×3» junto a los €/s del HUD">
  <img src="docs/img/turbo.png" width="240" alt="Diálogo del Turbo: ingresos ×2 durante 1 h por anuncio, quedan 2 h 30 min y el botón «Ver anuncio: +1 h»; en el HUD, la cuenta atrás 2:30">
</p>
<p>
  <img src="docs/img/info_reputacion.png" width="240" alt="Pop-up de la estrella: 4,40 ★ de 5, para qué sirve, cuánto multiplica ahora la demanda, la satisfacción y hacia dónde va (4,51 ★)">
  <img src="docs/img/info_dinero.png" width="240" alt="Pop-up del dinero: 2.100.000.000 € y los ingresos por segundo, factor a factor: atendidos, forfait, servicios × satisfacción, Cristales y logros, Turbo">
  <img src="docs/img/info_esquiadores.png" width="240" alt="Pop-up de los esquiadores: 375 esq/min, la demanda (afluencia × reputación × variedad) frente a la capacidad de remontes y pistas">
</p>
<p>
  <img src="docs/img/mejor_opcion.png" width="240" alt="Pestaña Pistas cuando faltan pistas: una estrella naranja en la esquina del icono de Ardilla, la compra que más capacidad da por su precio (165 €)">
  <img src="docs/img/ficha_pista.png" width="240" alt="Ficha de la pista Conejo: capacidad, estado, siguiente nivel y «Capacidad de la estación +60 %», cuánto la sube mejorarla">
</p>
<p>
  <img src="docs/img/mensaje_inicio.png" width="240" alt="Primera partida con el mensaje «Tu objetivo es llegar a la Gran Estación.» y el botón «¡A esquiar!» sobre la montaña">
  <img src="docs/img/mensaje_cumbre.png" width="240" alt="Mensaje «Ya puedes cerrar la temporada»: dónde se cierra, el +2 % de ingresos por Cristal, cuántos darían ahora y que con 90 se estrena la Gran Estación">
  <img src="docs/img/letra_200.png" width="240" alt="La pantalla con la letra al 200 % en 360×640 dp: el HUD, las pestañas y el aviso crecen como mucho 1,15×, la leyenda de los puntos baja bajo el aviso y la tarjeta crece entera, con su «Ingresos ahora: −0,2 %»">
</p>
<p>
  <img src="docs/img/tienda/comprar.png" width="240" alt="«Comprar» en Progreso: la oferta de hoy (120 Cristales por 2,99 €), «Ingresos ×2 para siempre» por 4,99 €, los packs de 25, 80 y 200 Cristales, la línea sobre los Cristales comprados y «Restaurar compras»">
  <img src="docs/img/tienda/aviso_oferta.png" width="240" alt="El aviso de la oferta sobre la montaña: «120 Cristales por 2,99 €. Oferta de hoy: +50 % sobre el Saco», con «Ver» y una X para cerrarlo">
</p>

*(Capturas generadas por los tests de UI con Robolectric. Las reales están en `app/screenshots/`
tras ejecutar `./gradlew test -PuiTests`. Cómo se veía antes, en [Mejora visual](#mejora-visual)
y en [Mejora visual 2](#mejora-visual-2).)*

- Solo necesita internet para los anuncios: sin conexión el juego funciona igual y no salen los
  botones de anuncio. Sin cuentas ni analíticas propias.
- Kotlin + Jetpack Compose (Material 3), una sola Activity, solo en vertical. minSdk 26,
  compileSdk 37.2 y targetSdk 37.
- Todo es vectorial: la montaña se dibuja en un `Canvas` con un bucle `withFrameNanos`.

---

## Compilar e instalar

**Requisitos**

- JDK 17 o superior (probado con OpenJDK 21).
- Android SDK con la plataforma **android-37.2** y build-tools 37. Indica dónde está con la variable
  `ANDROID_HOME` o con `sdk.dir=...` en `local.properties`.
- El wrapper descarga Gradle 9.9.3. El proyecto usa AGP 9.5.3, con su Kotlin integrado (2.5.0).

Para compilar la versión de depuración:

```bash
./gradlew assembleDebug
```

El APK queda en `app/build/outputs/apk/debug/app-debug.apk`. Para instalarlo en un móvil (con la
depuración USB activada) o en un emulador:

```bash
./gradlew installDebug
```

o, con el APK ya compilado:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Para la versión de publicación (minificada con R8):

```bash
./gradlew assembleRelease
```

Esto genera `app/build/outputs/apk/release/app-release-unsigned.apk`, sin firmar. Fírmala con tu
clave (`apksigner`) o añade un `signingConfig` en `app/build.gradle.kts`. Al empaquetarla,
`checkReleaseR8` comprueba que R8 no ha quitado constructores que las librerías usan por reflexión
(ver [La versión R8 no abría](#la-versión-r8-no-abría)). La versión de depuración no pasa por R8:
antes de publicar, abre también la de publicación en un móvil.

**Anuncios (AdMob).** La versión de depuración usa siempre los anuncios de prueba de Google. Para
publicar, pon los IDs de tu cuenta de AdMob (la app y un bloque de anuncios recompensados) en
`local.properties`, que no se sube al repositorio:

```properties
admob.appId=ca-app-pub-0000000000000000~0000000000
admob.rewardedId=ca-app-pub-0000000000000000/0000000000
```

También valen en `~/.gradle/gradle.properties` o con `-Padmob.appId=…`. Si falta alguno,
empaquetar la versión de publicación (`assembleRelease`, `bundleRelease`) falla y dice cuál: si no,
llevaría los anuncios de prueba, que no pagan. Para empaquetarla con los de prueba a propósito (por
ejemplo, para probar la versión minificada):

```bash
./gradlew assembleRelease -PallowTestAds
```

Los tests no empaquetan, así que `./gradlew test` no necesita los IDs.

**Compras (Google Play Billing).** La versión de depuración compra con una tienda de pruebas: no
cobra nada y, al comprar, pregunta qué pasa (se paga bien, queda pendiente, da error o se cancela).
La de publicación usa Google Play Billing con los productos de [docs/tienda.md](docs/tienda.md),
que hay que crear antes en Play Console. Mientras no existan, «Comprar» dice que la tienda no está
disponible.

**Publicar en Google Play.** [docs/play-store.md](docs/play-store.md) explica qué preparar antes de
la primera versión y qué declarar en Play Console: anuncios, compras dentro de la app, ID de
publicidad, seguridad de los datos, clasificación y público objetivo.
[docs/privacidad.md](docs/privacidad.md) es un borrador de la política de privacidad, para completar
y publicar en una URL.

## Tests

```bash
./gradlew test
```

Son 226 tests JVM, sin emulador, que tardan unos 10 s sin contar la compilación:

| Archivo | Qué comprueba |
|---|---|
| `engine/CostsTest` | Costes geométricos, compra ×10 y Máx (serie geométrica) y bordes de lo asequible |
| `engine/EconomyTest` | Capacidad = mínimo de remontes y pistas, cuello de botella, satisfacción, reputación, variedad e hitos; y que las cuentas de los pop-ups del HUD dan justo sus cifras (también con el ×2 comprado) |
| `engine/GameEngineTest` | Toque, compras, remontes y pistas, zonas, mejoras, desbloqueo progresivo, tick, reinicio y el dinero infinito de pruebas |
| `engine/OfflineTest` | Ganancia al ritmo del cierre, tope de 4 h y su mejora, tiempos negativos, cuándo se avisa y a qué hora sale «Tu estación está a tope» (nunca con el aviso apagado ni sin nada que ganar) |
| `engine/FmtTest` | Números compactos en la escala larga (1,2 K · 5,6 mil M · 7,8 B · 2,5 T…, y el redondeo que salta de sufijo), sin un espacio por donde partirse; las cifras exactas (104.321) y los multiplicadores (×1,38) de los pop-ups, lo que sube la capacidad en la ficha (+2,7 %), lo que cambian los ingresos con su signo (−0,4 %), duraciones, la cuenta atrás del Turbo (h:mm) y extremos |
| `engine/PreviewTest` | Lo que promete una tarjeta es lo que luego da la economía; cuánto sube la capacidad de la estación cada compra (construir un remonte cuenta la pista que abre; con ×1, ×10 y Máx) y que la estrella vaya a la que más da por cada €, también cuando aún caben todos. «Ingresos ahora»: más afluencia de la que cabe los baja (sin servicios no cambia nada), la capacidad que falta los sube, y lo que dice es lo que se gana al comprar |
| `engine/TipsTest` | Los dos mensajes: el de inicio sale en cada partida nueva y al reiniciar, no al cerrar la temporada; el de la Cumbre, solo la primera vez que se puede cerrar y nunca si ya se cerró una. Las partidas guardadas de antes no ven ninguno |
| `engine/SeasonTest` | Fórmula de los Cristales, qué se reinicia y qué se conserva al cerrar la temporada, ventajas y récords |
| `engine/GreatStationTest` | Cuándo se puede estrenar la Gran Estación, qué se conserva al mudarse, que allí se siguen cerrando temporadas, sus tablas propias (teleférico, contenido nuevo) y el snowpark como quinto color |
| `engine/WeatherTest` | Nevadas: la primera nube a los 8 min de juego, el azar entre 8 y 15 min (la mitad con la ventaja), el ×3 de ingresos y toques durante 1 min, que fuera de la app ni nieva ni pasan nubes (tampoco con el reloj hacia atrás) y que cada temporada empieza en calma |
| `engine/AdRewardsTest` | Premios de anuncio: salen al abrir la Zona media; el Turbo suma 1 h por anuncio hasta 4 h, dobla ingresos y toques (×6 con nevada), se gasta jugando y con la app cerrada (la ausencia se parte donde acaba, también pasado el tope), no cambia con el reloj hacia atrás y sigue al cerrar la temporada; el +25 % de Cristales y «Doblar» |
| `engine/ShopTest` | **Tienda con dinero real:** cada compra se da una sola vez (los tokens se guardan) y cada producto da lo suyo; los Cristales comprados no suben el bonus ni cuentan para la Gran Estación; lo pendiente no da nada hasta que se paga y lo desconocido no se toca; los packs se consumen y el ×2 se confirma, y vuelve al restaurar. El ×2 se suma al Turbo y a la nevada (×4 y ×12, también en los toques y con la app cerrada) y sigue al cerrar la temporada y al mudarse; al reiniciar vuelven los Cristales comprados. Y cuándo sale la oferta |
| `engine/AchievementsTest` | Que haya unos 30 logros, su bonus (que se suma al de los Cristales), que el tick los apunte una sola vez, el progreso de cada tipo de objetivo (abrir una zona o mudarse no cuentan hasta hacerlo), los 3 más cercanos y que se conserven al cerrar la temporada y al mudarse |
| `engine/PacingTest` | **Test de ritmo**, primera temporada: un bot juega 4 h y comprueba sus hitos (ver más abajo). La partida entera va en `PacingFullGameTest`, con `-Ppacing` |
| `data/MountainMapTest` | Que cada mapa sea coherente: ids únicos, cada pista sale de un remonte y lleva a algún sitio, la cadena de requisitos, un sitio para cada servicio y todo dentro de la pantalla |
| `data/SaveCodecTest` | Guardar y cargar devuelve la misma partida (también en la Gran Estación), tolera campos nuevos o que faltan y JSON corrupto, migra las partidas de la v0.1, corrige una estación que no existe, devuelve a la calma una nube o una nevada imposibles y recorta un Turbo imposible. Las compras van y vuelven, y los Cristales por gastar solo pasan de los ganados en lo comprado |
| `data/SaveRepositoryTest` | El DataStore real en un archivo temporal: ida y vuelta y el último guardado gana. Una partida ilegible se copia a `save_json_bad`, se avisa y la partida nueva no pisa la copia; un archivo dañado se copia a `.bad` antes de vaciarlo. «Guardar ya» (para las compras) espera a que esté escrito, y nada más viejo lo pisa después |
| `data/BackupRulesTest` | La copia de seguridad de Android (en la nube y al pasar a otro móvil, y en Android 8–11) solo lleva el archivo de la partida, y el manifiesto usa esas reglas |
| `ads/AdRequestsTest` | Cada petición de anuncio pide anuncios aptos para todos (G) y no va marcada como dirigida a niños ni a menores de la edad de consentimiento |
| `ads/RewardGateTest` | El premio de un anuncio solo llega si el SDK lo confirma, y una sola vez; el `AdService` falso solo premia si el anuncio se ve entero |
| `render/SkierSimTest` | **Esquiadores sin bugs** (`DotRules`, con la geometría exacta que se dibuja): 12 situaciones (cada zona de las dos estaciones, cuello de botella en remontes y en pistas, compras y una zona nueva a mitad) simuladas 2 min a 60 fps con su cámara. En cada paso, ningún punto salta; todos van por su pista (en fila junto a los extremos), en su silla, en el recorrido de su cola o por los caminos de la plaza; nadie entra en un edificio ni cruza otro zigzag, y ninguna cola se desborda. En la Gran Estación, más de la mitad de las pistas abiertas tiene a alguien bajando. Además, la cola que se ve crece con cuello de botella y se vacía al mejorar el remonte, y el pool nunca se desborda; las eses no sacan a nadie de la cinta en ninguna dificultad y son más cortas cuanto más difícil es la pista. Por todas las pistas: con todo comprado, en las dos estaciones, cada pista abierta tiene al menos un cuarto de las bajadas que le tocan por su capacidad (también las de arriba), y en los Picos, las tres del pie de los remontes grandes, al menos la mitad (ver [Esquiadores por todas las pistas](#esquiadores-por-todas-las-pistas)). Y lo que cuesta el `prewarm`, medido (ver [Rendimiento](#rendimiento)) |
| `render/SlopeLookTest` | **Pistas:** en las dos estaciones, con cada zona y en una pantalla de 360 dp y otra grande, la señal de salida de cada pista se ve entera (no cae en el cuadrado de ningún nodo, en ningún edificio ni en la plaza, y no pisa otra señal), y la cinta se estrecha en los extremos y tiene tope. Los puntos (o su aro) se leen sobre cada pista, al menos a 3:1, también con la sombra de otra pista encima y con el velo de la nevada; la sombra de cada pista cae del lado contrario al sol, cerca y suave |
| `render/LiftLookTest` | **Remontes:** la cinta se ve sobre la nieve y la plaza, las sillas sobre la nieve y los pasajeros sobre la silla. En las dos estaciones, dos sillas o cabinas seguidas no se pisan con ninguna inclinación del cable (con cada aspecto que puede tener cada remonte); las torres quedan fuera de la plaza y de los cuadrados de las puntas, y la insignia «+k» no tapa cables, señales ni la fila de las colas, con cada zona y en dos pantallas |
| `render/BaseLookTest` | **Base:** en las dos estaciones, con cada zona y en dos pantallas, los pinos nunca pisan pistas (con su borde, su señal y los saltos), remontes (con lo que cuelga, sus torres y el pie del cable), los cuadrados de los nodos (con su insignia), la fila de las colas de la montaña, edificios ni la plaza (`PineRules`); los caminos que bajan del final de las pistas no cruzan colas ni el pie de un remonte; los edificios del pueblo caben en su fila con margen entre ellos, con el paseo y con el borde de la plaza, la Taquilla queda en medio y cada servicio se ve entero desde la zona en que se compra; y los edificios de la montaña quedan lejos de pistas, remontes y colas |
| `render/SceneryLookTest` | **Fondo:** la nieve se separa del cielo de arriba (al menos 1,35:1), las franjas del cielo van de la más azul a la más clara, lo lejano es más pálido, la nieve de los pinos queda dentro de la copa, y el borde de nieve y el paseo se ven en la plaza |
| `render/PaletteTest` | **Paleta pintada:** el naranja y el rojo son solo de la cola (nada a ΔE 0,09 o menos de ellos); la luz es cálida, la sombra fría y no hay gris neutro; lo pequeño (pinos, edificios, Taquilla, cabinas) tiene su lado al sol más claro que el de la sombra; las dificultades se distinguen entre sí; los iconos, el texto de la montaña y el «+5 €» se leen; la nube y los copos se ven sobre todo lo que pueden tener detrás |
| `render/BrushworkTest` | **Pinceladas:** salen siempre las mismas, cada mancha va en la nieve de su sitio y con el tono de su luz, siguen la ladera, y los destellos van en la nieve al sol, cerca de la cresta |
| `render/CameraTest` | **Cámara:** al abrir una zona empieza donde estaba y se para justo donde dice; la llegada a una estación empieza en la montaña entera, espera y baja a la primera zona |
| `render/FlashesTest` | **Destello al comprar:** comprar o mejorar un remonte o una pista destella 0,8 s y se apaga; lo que ya había al abrir, bajar de nivel o cambiar de estación no destellan |
| `ui/PreviewCacheTest` | «Ingresos ahora» y la estrella no se calculan en cada tick: sin comprar, nada en 600 ticks. «Ingresos ahora», al comprar o cambiar de modo, como mucho una vez por segundo; la estrella, en cuanto cambia lo comprado; en Máx, los dos siguen al dinero una vez por segundo. Y lo que cuesta, medido (ver [Rendimiento](#rendimiento)) |
| `ui/GameViewModelTest` | Cada test para el bucle de ticks al acabar, también si falla (`vmTest`): si no, se quedaría colgado. Ciclo de vida: cargar, cerrar, volver 2 h después con aviso offline, no pisar la partida antes de cargarla, una partida ilegible empieza una nueva y avisa, reiniciar, avisos de zona, cierre de temporada, estreno de la Gran Estación, avisos de logros (varios a la vez van en uno), la nevada al tocar la nube, «Doblar» una sola vez, el Turbo hasta 4 h, el +25 % de Cristales, los ajustes del aviso de estación a tope y el dinero infinito (lo gastado vuelve al momento; al apagarlo, vuelve el dinero de antes). La tienda con dinero real, con la tienda de pruebas: el ×2 vuelve al abrir, lo pendiente se da al pagarse, sin guardar no se consume nada, «Restaurar compras» (también sin conexión), reiniciar conserva las compras y la oferta sale como mucho una vez al día, nunca sin precio ni justo después de una compra |
| `ui/theme/ThemeTest` | **Interfaz pintada:** el texto del tema (la tinta y el secundario sobre las tarjetas, cada uno de sus grises y el fondo crema; el de los botones y los contenedores) y el texto de color (el naranja oscuro, el verde, el rojo y el azul; el naranja oscuro, también sobre el naranja suave) cumplen AA (≥ 4,5:1), y la estrella de la mejor opción, 3:1. La interfaz es cálida (ni blanco puro ni azul) y el texto del principio habla de la taquilla dorada |

```bash
./gradlew test -Ppacing
```

Añade las partidas enteras del test de ritmo (`engine/PacingFullGameTest`, unos 7 min): el bot juega
la partida entera, con las dos estaciones, y comprueba los hitos (ver más abajo). También la juega
por sesiones, con la app cerrada entre medias: con 4 × 10 min al día lo tiene todo en 11 días, y con
2 × 5 min en 27,5 (±20 %; ver [docs/balance.md](docs/balance.md#por-sesiones)). Con el Turbo
siempre activo tiene que ir al menos un 20 % más rápido. El bot que paga (el ×2 o un Saco en su
primer cierre, o el ×2 con el Turbo) llega a todo; el ×2 acaba entre un 30 y un 50 % antes, nunca
antes que con el Turbo, y el Saco como mucho un 20 % antes (ver
[docs/tienda.md](docs/tienda.md#6-ritmo-medido-con-el-bot)). Y no es fácil pasarse de demanda: en la
primera temporada, Máx de un generador con 1 min de ingresos sube la demanda como mucho un 150 % de
la capacidad (de mediana, menos de un 50 %) y cada mejora ×2 cuesta al menos 1 min de ingresos al
salir; en toda la partida, Máx con 10 s de ingresos no la sube más de un 120 %. **Lánzalo antes de
cada commit que toque `engine/` o `data/`, y al cerrar cada fase.**

```bash
./gradlew test -PuiTests
```

Añade 130 tests de interfaz (Robolectric + Roborazzi, sin emulador). Abren la pantalla completa con
un juego de prueba que usa el motor real: tocar la Taquilla, comprar, el aviso de cuello de botella
(que lleva a la mejor opción) y la estrella de esa tarjeta, que sigue aunque quepan todos, las
fichas, el aviso offline, el de la partida ilegible, los ajustes (también con la letra al 130 % y al
200 % en 360×640: se puede bajar hasta «Privacidad de anuncios» y «Reiniciar» y pulsarlos, y las
cifras no se parten), la hoja Progreso (cerrar la temporada, comprar ventajas, estrenar la Gran
Estación y la lista de logros), tocar la nube de nevada y los pop-ups de las cifras del HUD. Los
dos mensajes: el de inicio deja jugar con él a la vista y se aparta mientras sale un aviso; el de
la Cumbre espera a que acabe el aviso de la zona. «Ingresos ahora» sale en las tarjetas, en rojo y
con el menos si bajan. Y la pantalla con la letra al 100, 130 y 200 % en 360×640 y 392×850, con
todas las pestañas, ×10 y Máx: ningún texto se corta (se miden las líneas de cada uno). Los
anuncios se prueban con un `AdService` falso: no salen antes de la Zona media, sus botones solo se
ven con un anuncio cargado, el premio solo llega si se ve entero y la privacidad de anuncios sigue
en Ajustes tras reiniciar sin pedir el consentimiento antes de tiempo. Y que todo lo que se toca
mida al menos 48 dp, en todas las pantallas (también los pop-ups) y en la montaña
(`MountainTouchTest`). El aviso de estación a tope se prueba con la alarma y las notificaciones de
Robolectric (`FullReminderTest`): se programa al salir, se cancela al volver y sin permiso no sale;
su permiso se pide al cerrar el primer «Mientras no estabas…». `GameRouteTest` es una prueba de humo
con el ViewModel de verdad: la pantalla sale al cargar la partida y los avisos llegan a ella.
`ShopScreenTest` prueba «Comprar» y la oferta con el ViewModel de verdad y la tienda de pruebas:
comprar un pack (la línea «¡Gracias!…» se lee sola con el lector de pantalla), la ventana de la
versión de pruebas (error, cancelada, pendiente y luego pagada), «Restaurar compras» (también sin
conexión), el ×2 comprado en el pop-up del dinero y en «Comprar», sin packs cuando ya no quedan
ventajas, el aviso de la oferta (con «Ver» y ✕ de 48 dp, que se va solo a los 10 s, sale como mucho
una vez al día y nunca encima de una hoja; «Ver» abre Progreso ya en «Comprar») y el aviso de
reiniciar con compras.
`BackdropTest` comprueba que el fondo guardado en un cuadro es igual, píxel a píxel, que pintado en
directo; que con la cámara quieta cada frame es solo su cuadro, con la plaza dentro; cuándo se
pinta cada cuadro; que al mover la cámara no se ve el borde de ninguno, y que al plegar y desplegar
el panel de compras no se pinta nada mientras cambia el alto (solo la primera vez, un cuadro al
empezar y otro al acabar) y se ve igual que en directo. `GameScreenTest` comprueba que al plegar el
panel la montaña gana justo lo que espera el fondo.
`BuildingPlacementTest` comprueba que el renderer dibuja los edificios donde los vigilan `DotRules`
y `BaseLookTest` (con las mismas funciones de `Layout`). `ZoneLabelTest`, que el cartel de la zona
siguiente no sale cortado ni pisa el aviso de cuello de botella ni la leyenda de los puntos, en el
lienzo de la montaña de un móvil pequeño y de uno grande; y que ni la leyenda (con su texto de
verdad), ni el aviso, ni el cartel tapan ninguna insignia «+k», y que las insignias, donde queden,
no tapan cables, colas ni señales. Lo mira con la letra de la montaña normal y en su tope (1,15×).
`MountainFontTest`, que con la letra del sistema al 130 y al 200 % la montaña se ve igual que al
115 %. `ManifestTest` comprueba que Android ve la app como juego (`CATEGORY_GAME`).
`RenderCostTest` mide lo que cuesta un frame de la montaña (ver
[Rendimiento](#rendimiento)). `PhoneShotsTest` saca las 12 situaciones de la montaña y un toque en
la Taquilla (con el «+5 €» subiendo) en la pantalla entera, al tamaño de un móvil. Con `-Pscreen=w360dp-h640dp` (`ScreenSizeRule`), esas capturas y las
de la galería salen a otro tamaño, en `app/screenshots/w360dp-h640dp/`. También guardan capturas en
`app/screenshots/`, entre ellas la llegada a la Gran Estación y sus cuatro zonas con estados sacados
de la partida del bot, los dos cuellos de botella, una mejora a mitad y un primer plano de la
entrada del teleférico con cola. Son más lentos y la primera vez descargan la imagen de Android de
Robolectric, así que solo se compilan con `-PuiTests`. Las capturas no se comparan con nada: hay que
mirarlas.

Todo junto, unos 8 min:

```bash
./gradlew test -PuiTests -Ppacing
```

Si una tarea de tests se cuelga, Gradle la corta a los 10 min (`timeout` en `app/build.gradle.kts`).

Al empaquetar la versión de publicación (`assembleRelease`, `bundleRelease`) corren dos
comprobaciones más: `checkReleaseAdMob`, que pide los IDs reales de AdMob (ver
[Compilar e instalar](#compilar-e-instalar)), y `checkReleaseR8`, que mira en el informe de R8 que
la base de datos de WorkManager y sus `InputMerger` conservan su constructor (ver
[La versión R8 no abría](#la-versión-r8-no-abría)).

## Ajustar el balance

Todos los números están en
[`app/src/main/java/com/skiapp/data/Balance.kt`](app/src/main/java/com/skiapp/data/Balance.kt), y
**[docs/balance.md](docs/balance.md)** los documenta: fórmulas, tablas, ritmo medido y qué tocar en
cada caso.

Después de cambiar algo, lanza el test de ritmo con la partida del bot en pantalla (la primera
temporada y la partida entera):

```bash
./gradlew testDebugUnitTest --tests 'com.skiapp.engine.Pacing*' -Ppacing -PshowTestOutput --rerun
```

Sin `-Ppacing` solo va la primera temporada (`PacingTest`, unos segundos).

El bot toca 2 veces por segundo, compra siempre lo que antes se amortiza y toca todas las nubes.
Estos son sus resultados actuales:

| Hito | Objetivo | Bot |
|---|---|---|
| Primera automatización | < 1 min | 2,3 s |
| Primera mejora de remonte | < 5 min | 0,8 min |
| Zona media | 20–40 min | 26,5 min |
| Cumbre | 1,5–3 h | 1 h 39 min |
| Rato más largo sin nada útil que comprar (extra) | < 25 min | 15,2 min |

Y cuando juega la partida entera, con temporadas, logros y Gran Estación:

| Objetivo | Bot |
|---|---|
| Cerrar la primera temporada compensa entre las 2 y las 3 h | 2 h 50 min, 26 Cristales |
| Cada temporada llega antes a la última zona, sin bajar de ~30 min | Primera estación: 99 → 65 → 41 → 34 min. Gran Estación: 140 → 94 → 76 → 66 → 59 → 52 → 46 min |
| La Gran Estación se puede estrenar entre las 5 y las 8 h | 6 h 39 min |
| Su primera temporada llega a los Picos en 2–4 h | 2 h 20 min |
| Tienda, logros y las dos estaciones completas entre las 15 y las 25 h | 18 h 8 min |
| Varios logros en la primera hora | 11 (el último logro llega a las 18 h 8 min) |
| Ningún rato de más de 25 min sin nada útil que comprar | 19,2 min |

Con el perfil «Turbo siempre activo» (un anuncio cada vez que cabe otra hora de Turbo), el bot llega
a todo a las 9 h 37 min, un 47 % antes, viendo 13 anuncios. El objetivo es ir al menos un 20 % más
rápido sin que el Turbo haga falta para ningún hito.

Y no es fácil pasarse de demanda: en la primera temporada, gastar 1 min de ingresos en Máx de un
generador sube la demanda de mediana un 22 % de la capacidad y como mucho un 135 % (el test exige
menos de un 50 % y no más de un 150 %), y la mejora ×2 más barata cuesta 85 s de ingresos al salir
(se exige al menos 1 min). En toda la partida, 10 s de ingresos en Máx la suben como mucho un 91 %
(se exige no más de un 120 %). Ver [Afluencia más cara](#afluencia-más-cara).

La tabla completa de temporadas está en [docs/balance.md §4](docs/balance.md#la-partida-entera), con
y sin Turbo, y cuándo llega cada logro, en [§2](docs/balance.md#logros).

---

## Estructura del proyecto

```
app/src/main/java/com/skiapp/
├── MainActivity.kt          Única Activity: tema, pantalla y ciclo de vida (onStart/onStop → ViewModel)
├── SkiApp.kt                La aplicación: guarda los anuncios y la tienda, que duran más que la Activity
├── ads/                     Anuncios recompensados
│   ├── AdService.kt         La interfaz (¿hay anuncio? / mostrar → premio), NoAds y RewardGate
│   └── AdMobAds.kt          AdMob con el consentimiento de UMP
├── billing/                 Tienda con dinero real
│   ├── Store.kt             La interfaz (precios, comprar, compras sin consumir, consumir y confirmar) y NoStore
│   ├── PlayStore.kt         Google Play Billing Library 9.1.0
│   └── FakeStore.kt         Tienda de pruebas (tests y versión de depuración): no cobra y pregunta qué pasa
├── notify/
│   └── FullReminder.kt      Aviso local «Tu estación está a tope»: alarma, aviso y permiso
├── engine/                  Lógica y fórmulas en Kotlin puro (sin Android)
│   ├── GameState.kt         Estado serializable e inmutable de la partida
│   ├── GameEngine.kt        tick(dt), toque, presupuestos, compras, zonas, nevadas, premios de anuncio y offline
│   ├── Economy.kt           Foto derivada del estado: demanda, capacidad, satisfacción, ingresos…
│   ├── Costs.kt             Costes geométricos y compra múltiple
│   ├── Unlocks.kt           Desbloqueo progresivo de pestañas y tarjetas
│   ├── Achievements.kt      Logros: cuánto falta para cada uno y cuáles se acaban de conseguir
│   ├── Preview.kt           «Qué cambiaría si compro esto» para las tarjetas y fichas, y la mejor opción para la capacidad
│   ├── Shop.kt              Tienda con dinero real: dar cada compra una vez, qué consumir y confirmar, y cuándo sale la oferta
│   └── Fmt.kt               Números compactos en español (1,2 K · 3,4 M · 5,6 mil M…)
├── data/                    Balance y guardado
│   ├── Balance.kt           TODOS los números de balance
│   ├── Products.kt          Los productos de la tienda con dinero real y lo que da cada uno
│   ├── Station.kt           Las estaciones (`StationDef`): mapa, zonas y contenido de cada una
│   ├── MountainMap.kt       Formato de los mapas (0–1): ranuras de remontes y pistas, grafo, relieve y pinos
│   ├── FirstMountain.kt     Mapa de la primera estación
│   ├── GreatMountain.kt     Mapa de la Gran Estación
│   ├── SaveCodec.kt         JSON ↔ GameState, con versión y migraciones
│   └── SaveRepository.kt    DataStore: carga, guardado en segundo plano, archivo corrupto
├── render/                  Montaña y puntos
│   ├── MountainRenderer.kt  Dibujo plano de relieve, pinos, pistas, remontes, edificios y puntos
│   ├── SkierSim.kt          Simulación visual de los puntos (pool fijo de 400)
│   ├── Layout.kt            Medidas compartidas: plaza, paseo, pie de los remontes, colas en zigzag, pistas y sus señales, edificios y pinos
│   ├── Camera.kt            Encuadre por zona, zoom out al abrir zonas y llegada a una estación
│   ├── Geo.kt               Geometría precalculada (curvas de las pistas muestreadas, longitudes)
│   └── Palette.kt           Paleta del juego
├── sound/                   Sonido y música
│   ├── Moment.kt            Lo que pasa en el juego y puede sonar o vibrar
│   ├── Sfx.kt               Los efectos: prioridad y cuánto bajan la música
│   ├── Sound.kt             Qué suena y cuándo (sin Android): topes, escala de compras, ajustes, foco y anuncios
│   ├── MusicLevel.kt        Fundidos y bajada de 6 dB de la música
│   ├── AudioOut.kt          La interfaz con lo que suena de verdad, y NoAudio
│   ├── AndroidAudio.kt      SoundPool para los efectos y dos MediaPlayer encadenados para el bucle
│   └── SoundFiles.kt        El archivo de res/raw de cada sonido
└── ui/                      Pantalla y componentes Compose
    ├── GameViewModel.kt     Bucle a 10 Hz, StateFlows, autoguardado, offline y acciones
    ├── GameActions.kt       Lo que la interfaz puede pedirle al juego
    ├── GameScreen.kt        HUD + montaña + panel; aviso de cuello de botella, fichas y diálogos
    ├── Hud.kt               Dinero, €/s, esq/min, reputación y barra demanda/capacidad (se tocan)
    ├── HudInfo.kt           Pop-ups del HUD: de dónde salen el dinero, los esquiadores y la reputación
    ├── MountainView.kt      Canvas con bucle de frames, toques y texto flotante «+5 €»
    ├── WeatherLayer.kt      La nube de nevada que cruza la pantalla y los copos mientras nieva
    ├── AdViews.kt           Botón y diálogo del Turbo, y los botones de «ver anuncio»
    ├── ShopPanel.kt         Panel plegable con pestañas y selector ×1 / ×10 / Máx
    ├── OfferCard.kt         Tarjeta de compra con barra de progreso hasta poder pagarla y la estrella de la mejor opción
    ├── DetailSheet.kt       Ficha de remonte, pista, edificio o zona
    ├── ProgressSheet.kt     Hoja Progreso: Cristales, cerrar temporada, Gran Estación, logros, ventajas, «Comprar» y récords
    ├── ShopSection.kt       «Comprar»: la oferta de hoy, el ×2, los packs, cómo ha ido la última compra y «Restaurar compras»
    ├── Dialogs.kt           «Mientras no estabas…» (con «Doblar») y Ajustes
    ├── Feedback.kt          Cada momento suena (Sound) y vibra
    └── …                    Textos, iconos propios y tema
```

Los tests están en `app/src/test` (JVM, con el `AdService` y la tienda falsos) y `app/src/uiTest` (solo con
`-PuiTests`). En `docs/` están el balance ([balance.md](docs/balance.md)), la guía para Play Console
([play-store.md](docs/play-store.md)), el borrador de la política de privacidad
([privacidad.md](docs/privacidad.md)), la tienda con dinero real ([tienda.md](docs/tienda.md)) y el
sonido ([audio.md](docs/audio.md)). El script que prepara la música y los efectos, a partir de
grabaciones CC0, está en `tools/sound`.

## Modelo de datos

**`GameState`** es todo lo que se guarda: un `data class` inmutable que el motor copia en cada
cambio.

| Campo | Qué es |
|---|---|
| `version` | Versión del formato de guardado (migraciones en `SaveCodec.migrate`) |
| `money`, `totalEarned`, `totalSkiers`, `taps`, `playSeconds` | Dinero y estadísticas de la temporada en curso |
| `reputation` | 0–5 ★ (empieza en 2,5) |
| `zone` | Zona más alta abierta (1–3 en la primera estación, 1–4 en la Gran Estación) |
| `generators`, `services` | Unidades compradas de cada uno, por id |
| `lifts`, `slopes` | Nivel de cada ranura por id (0 = sin construir o cerrada) |
| `upgrades` | Mejoras únicas compradas |
| `weather` | Nevadas (`Weather`): segundos de juego hasta la próxima nube, los que le quedan a la que cruza y los que quedan de nevada |
| `revealed` | Pestañas y tarjetas ya desveladas (no vuelven a ocultarse, ni al cerrar la temporada; al estrenar una estación solo se olvidan sus zonas) |
| `progress` | Lo que dura toda la partida (`Progress`, abajo) |
| `purchases` | Lo comprado con dinero real (`Purchases`): el ×2, cuántos Cristales se han comprado (vuelven al reiniciar), los tokens de Play ya dados (cada compra se da una sola vez) y el día en que salió la última oferta. Se conserva siempre, también al reiniciar |
| `lastSeenEpochMs` | Última vez que se vio la partida, para el progreso offline |
| `music`, `effects`, `vibration`, `notifyFull` | Ajustes: música, efectos de sonido, vibración y aviso de estación a tope |
| `notifyAsked` | Si ya se pidió el permiso de los avisos (se pide una sola vez) |
| `infiniteMoney`, `moneyBeforeInfinite` | Ajuste de la versión de pruebas: dinero infinito, y el dinero que había al encenderlo (vuelve al apagarlo) |

Todo lo de arriba hasta `weather` es de la temporada en curso: al cerrarla vuelve a empezar.
**`Progress`** se conserva:

| Campo | Qué es |
|---|---|
| `station` | Estación en la que se juega (1 la primera, 2 la Gran Estación) |
| `seasons` | Temporadas cerradas |
| `crystals`, `crystalsEarned` | Cristales por gastar y ganados en total (el bonus va con los ganados; los comprados solo van a los de gastar) |
| `perks` | Ventajas compradas en la tienda |
| `achievements`, `achievementsSeen` | Logros conseguidos (ids) y cuántos se han visto ya en Progreso: el punto del HUD avisa de los nuevos |
| `records` | Mejor tiempo de temporada en abrir cada zona, con clave `"estación:zona"` |
| `turboSeconds` | Segundos de Turbo que quedan (0–4 h): el tick los gasta y, con la app cerrada, el tiempo fuera |
| `pastEarned`, `pastSkiers`, `pastTaps`, `pastSeconds` | Lo acumulado en temporadas cerradas, para las estadísticas de toda la partida |

Los mapas usan **ids de texto**, no posiciones, así que añadir contenido no rompe las partidas
guardadas.

**`Economy`** es una foto derivada del estado: demanda, capacidad, atendidos, satisfacción,
ingresos, valor del toque y cuello de botella. Nunca se guarda; se recalcula con
`Economy.of(state)`.

**`Balance` y `MountainMap`** son contenido estático: qué hay y dónde.

**Guardado.** El estado se guarda como JSON (kotlinx.serialization) en DataStore Preferences
(archivo `skiapp`, clave `save_json`). Al cargar se ignoran los campos desconocidos y los que faltan
toman su valor por defecto. Todo pasa por `migrate`, que también sanea valores imposibles.

Una partida nunca se pierde sin dejar copia. Si el texto guardado no se puede leer, se copia a la
clave `save_json_bad` (la partida nueva se guarda en `save_json` y no la pisa); si el archivo entero
está dañado o no se puede leer, se copia a `datastore/skiapp.preferences_pb.bad` antes de vaciarlo.
En los dos casos se apunta en el registro (`Log.w`), se empieza una partida nueva en vez de cerrar
la app y un aviso lo dice: «No se ha podido leer tu partida. Hemos guardado una copia y empezamos
una nueva.»

La copia de seguridad de Android (Auto Backup, en la nube y al pasar a otro móvil) solo lleva ese
archivo: `res/xml/data_extraction_rules.xml` (Android 12 o más) y `res/xml/backup_rules.xml`
(Android 8–11). Lo dice la política de privacidad.

Las partidas de la v0.1 (formato 1) se cargan tal cual: lo que tenían pasa a ser la temporada en
curso de la primera estación, sin Cristales. Al guardarlas ya quedan en el formato 2.

## Cómo funciona por dentro

```
toques y compras ──▶ GameActions ──▶ GameViewModel ──▶ GameEngine (puro) ──▶ GameState nuevo
       ▲                                                                       │
       └──────────── Compose (HUD, montaña, panel) ◀── StateFlow<GameState> ◀──┘
```

- **Lógica a tick fijo.** Mientras la app está visible, el ViewModel llama a
  `GameEngine.tick(state, 0,1 s)` 10 veces por segundo. Si la app se atasca, recupera hasta 1 s de
  golpe.
- **Render a cada frame.** `MountainView` redibuja el `Canvas` con `withFrameNanos`. Compose solo se
  recompone cuando cambia el estado del juego, no en cada frame.
- **Puntos.** `SkierSim` vive en arrays de tamaño fijo, un pool de 400 puntos, y no crea objetos por
  frame. Representa las mismas tasas que la economía divididas por una escala (● = 1, 2, 3, 5, 10…
  esquiadores) y no cambia nada de ella. Cuando la economía dice que los remontes son el cuello de
  botella, cada remonte embarca solo la parte que atiende (1 / ocupación) de los que le llegan, y
  las colas crecen en todos a la vez. Los puntos van por los caminos de `Layout`, que el renderer
  dibuja con las mismas medidas. Eligen remonte y pista al azar: en la plaza, cada remonte según su
  capacidad; en la montaña, cada pista según la suya y cada remonte según la de las pistas a las
  que lleva. Así no se compara nunca un remonte con una pista, y llega gente a todas.
- **Guardado y offline.** Se guarda cada 15 s y al pasar a segundo plano (`onStop`). Al volver
  (`onStart`), una vez cargada la partida, se suma lo ganado fuera y aparece «Mientras no
  estabas…». Hasta que la carga termina no se guarda nada, para no pisar la partida buena.
- **Aviso de estación a tope.** Al pasar a segundo plano, `MainActivity` programa una alarma
  inexacta de `AlarmManager` para la hora que da `GameEngine.offlineFullAt`. Al volver, la cancela y
  quita el aviso si ya había salido. La alarma la recibe `FullReceiver`, que saca el aviso si hay
  permiso. Sin servidor.
- **Anuncios.** La pantalla habla con un `AdService`: `ready` dice si hay un anuncio cargado (si no,
  no hay botón) y `show` lo enseña. El premio llega solo cuando el SDK lo confirma, y una sola vez
  (`RewardGate`). Entonces la pantalla llama a `GameActions` (`grantTurbo`, `doubleOffline`,
  `closeSeason(adBonus = true)`), que lo aplica con funciones puras de `GameEngine`. En la app, el
  `AdService` es `AdMobAds`; en los tests, uno falso que decide si el anuncio se ve entero.
- **Compras.** La pantalla habla con una `Store`: en la app, `PlayStore`; en la versión de
  depuración y en los tests, `FakeStore`. Lo que dice Play pasa por `Shop.settle`, una función pura
  del motor: da lo pagado que aún no se había dado (los tokens ya dados se guardan) y dice qué
  consumir y qué confirmar. El ViewModel guarda la partida en el momento (`persistNow`) y solo
  entonces consume los packs y confirma el ×2. Si no se puede guardar, no consume nada y Play lo
  vuelve a dar. Al volver a la app y con «Restaurar compras» se pregunta a Play por lo comprado.

### Rendimiento

- **Nada de las tarjetas se calcula en cada tick.** «Ingresos ahora» se recalcula al comprar o al
  cambiar ×1/×10/Máx, como mucho una vez por segundo de juego. La estrella de la mejor opción, en
  cuanto cambia lo comprado (el aviso de cuello de botella lleva a ella y no puede ir por detrás).
  En Máx, que depende del dinero, los dos se recalculan una vez por segundo. Lo vigila
  `PreviewCacheTest`: 600 ticks sin comprar no recalculan nada.
- **Trazas.** `MountainView` marca tres secciones: `prewarm` (los 150 s de simulación de golpe al
  abrir la pantalla, para que la estación ya tenga vida), `sim.step` (los puntos, en cada frame) y
  `renderer.draw` (el dibujo de la montaña, en cada frame).
- **Medido en la JVM** (`SkierSimTest`, `PreviewCacheTest`), con la estación más grande (la Gran
  Estación con los Picos, 340 puntos): el `prewarm` tarda unos 23 ms y un paso de frame, 8–9 µs.
  «Ingresos ahora» cuesta 3–5 µs por tarjeta, y leerlo de la caché, 0,2–0,3 µs.
- **El dibujo, medido en la JVM** (`RenderCostTest`, con `-PuiTests`), con la misma estación en el
  lienzo de la montaña de un móvil de 392 × 850: con la cámara quieta, `renderer.draw` graba el
  frame en unos 0,2 ms (lo que mide su traza en el móvil) y lo pinta en la CPU en unos 5 ms (en el
  móvil lo pinta la GPU, en otro hilo). Mientras se mueve la cámara, el frame típico se graba
  en unos 0,5–0,6 ms, y los dos o tres primeros, en unos 30 ms: pintan los cuadros del fondo (ver
  [Mejora visual 3](#mejora-visual-3)). `sim.step` no crea ningún objeto. `renderer.draw` crea unos
  200–240 bytes: los del `VectorPainter` de Compose al pintar los iconos de los edificios.
- **Al plegar o desplegar el panel de compras**, el lienzo de la montaña cambia de alto en cada frame
  de la animación (250 ms). Antes, cada frame repintaba el fondo entero y se grababa en 32–70 ms en
  la JVM. Ahora la montaña sale de un cuadro pintado una vez y el frame se graba en 0,1–2,5 ms.
  La primera vez después de mover la cámara, dos frames tardan más (30–90 ms): pintan la montaña de
  los dos altos, al empezar, y el cuadro entero, al acabar (ver
  [Mejora visual 3](#mejora-visual-3)).
- **El `prewarm` no se ha tocado.** Con menos segundos o pasos más largos, la estación se vería
  distinta al abrir (otros puntos en otros sitios), y la regla era cambiarlo solo si la imagen
  quedaba igual. En un móvil puede tardar varias veces más que en la JVM, así que conviene medirlo
  allí:
  1. Instala la versión debug (la release necesita `<profileable android:shell="true"/>` en el
     manifiesto).
  2. Graba una traza de 10 s mientras abres la app:

     ```bash
     adb shell perfetto -o /data/misc/perfetto-traces/skiapp.perfetto-trace -t 10s -a com.skiapp sched gfx view
     ```

  3. Descárgala y ábrela en [ui.perfetto.dev](https://ui.perfetto.dev):

     ```bash
     adb pull /data/misc/perfetto-traces/skiapp.perfetto-trace
     ```

  4. Busca las secciones en el hilo principal de `com.skiapp`. `prewarm` sale una vez al abrir;
     `sim.step` y `renderer.draw`, en cada frame, y juntas deberían quedar muy por debajo de 16 ms
     (8 ms a 120 Hz). El System Trace del profiler de Android Studio enseña lo mismo.

---

## Decisiones y desviaciones

Donde el enunciado era ambiguo se eligió la opción más simple. Estas son las decisiones que
cambian algo visible.

**Economía** (con números y motivos en [docs/balance.md §6](docs/balance.md#6-decisiones-y-desviaciones-del-enunciado))

- La Cinta da 10 esq/min y la pista verde 12; el enunciado sugería 6 y 8. Se midieron ambas con el
  test de ritmo, y con 6/8 la zona baja se atasca.
- Ingresos = `atendidos/60 × (forfait + gasto × satisfacción)`: con colas, los esquiadores gastan
  menos en servicios. Así saturar la estación cuesta dinero, no solo reputación.
- Abrir una zona multiplica los precios del forfait **y de los servicios** (×2,5 y ×7,5). Si no,
  las zonas apenas se notaban.
- Los remontes siguen subiendo después de la Telecabina («Telecabina +k», capacidad ×1,5 por
  coste ×2,5), y construir un remonte abre su pista principal.
- Además de los cuatro hitos pedidos, el test de ritmo comprueba que nunca pasen más de 25 min sin
  nada que merezca la pena comprar.

**Interfaz**

- El aviso «Cuello de botella» flota sobre la montaña, arriba a la derecha, en vez de ir dentro del
  HUD. Así, al aparecer y desaparecer, no mueve la montaña ni el panel. Al tocarlo, abre la pestaña
  de la mejor opción para la capacidad y baja la lista hasta ella.
- El panel de compras tiene altura fija: cambiar de pestaña no mueve la montaña. Su lista mide un
  30 % del alto de la pantalla (entre 170 y 280 dp).
- Las cifras del HUD se tocan: el dinero, los esquiadores y la estrella abren un pop-up con la cifra
  exacta y de dónde sale (ver «Pop-ups del HUD»).
- La compra que más capacidad da por su precio lleva una estrella en la esquina del icono, y la
  ficha de cada remonte y pista dice cuánto sube la capacidad de la estación (ver «Estrella en la
  mejor opción»).
- Tocar la Taquilla siempre vende, así que no tiene ficha. Los remontes, pistas, edificios y el
  cartel de la zona siguiente sí abren su ficha.
- Los ajustes van en un diálogo (engranaje del HUD) con vibración, aviso de estación a tope,
  estadísticas, versión y «Reiniciar partida» con confirmación. En la versión de pruebas (debug),
  también «Dinero infinito (pruebas)»; en la de la tienda, solo si está encendido, para apagarlo
  (ver «Dinero infinito para probar»). Reiniciar crea la pantalla de nuevo
  (simulación, cámara y pestañas desde cero) y conserva los ajustes.
- El aviso offline solo aparece si la ausencia pasa de 60 s y se ganó algo; las ausencias más
  cortas se suman sin avisar.
- La escala de los puntos se elige con los que se ven (sin contar a los que van tapados en las
  cabinas cerradas), medidos con lo que dura de verdad cada esquiador: unos 200 a la vista
  como mucho, y que las colas puedan avanzar al ritmo de su remonte. La leyenda «● = 10
  esquiadores» aparece al pasar de 1. Si con la letra grande no cabe al lado del aviso de cuello de
  botella, va debajo.
- **«Ingresos ahora»** en cada tarjeta que se puede comprar: cuánto cambian los ingresos por
  segundo si la compras ahora, con su signo (+12 %, −0,4 %; el menos se lee sin el color). Lo
  calcula el motor (`Preview.incomeChange`, con la misma `Economy.of` del juego, así que lo que dice
  es lo que se gana). Sube con la capacidad que falta. Con más afluencia de la que cabe baja, pero
  solo si hay servicios: el forfait no cambia y lo que baja es el gasto, con la satisfacción. Los
  multiplicadores (Cristales, logros, nevada, Turbo) no cambian el tanto por ciento.
  `PreviewCache` lo guarda: se recalcula al comprar o al cambiar ×1/×10/Máx, como mucho una vez
  por segundo de juego, y en Máx, que depende del dinero, una vez por segundo. Medido en la JVM
  (`PreviewCacheTest`), calcular el de una tarjeta cuesta unos 5 µs y leerlo de la caché, 0,2 µs:
  con dos o tres tarjetas a la vista, menos de 20 µs por segundo.
- **Letra grande.** El HUD, las pestañas, el selector ×1/×10/Máx, el resumen de la pestaña y el
  aviso de cuello de botella crecen como mucho 1,15× (`CappedFontScale`): no tienen sitio para
  más, y a 200 % se cortaban. Los textos de la montaña (la leyenda de los puntos, el cartel de la
  zona, las insignias «+k» y el «+5 €») también: al crecer tapaban la escena. Lo demás crece entero.
  En 360 dp, «Remontes» no cabe en su pestaña
  ni a 1,15×, así que las etiquetas encogen lo justo (hasta 8 sp). Desde el 150 %, el botón de cada
  tarjeta va debajo del texto, y los títulos tienen hasta dos líneas. Los tests de interfaz miran
  la pantalla al 100, 130 y 200 % en 360×640 y 392×850, con todas las pestañas, y fallan si algún
  texto se corta.
- **Las cifras no se parten**: entre la cifra, su sufijo y su unidad va un espacio que no se parte,
  y en «esq/min» la barra tampoco. Así «98,2 mil M €» o «−0,2 %» nunca quedan en dos líneas.
- **Mensaje de inicio** (la opción B de las maquetas): una tarjeta sobre la montaña,
  arriba, con «Tu objetivo es llegar a la Gran Estación.» y «¡A esquiar!». No bloquea: se puede
  jugar con ella a la vista, y se aparta mientras sale un aviso. Sale en cada partida nueva y al
  reiniciar; al cerrar la temporada, no. Las partidas guardadas de antes no lo ven (el campo
  `introSeen` vale «visto» si falta).
- **Mensaje de la Cumbre** (la opción A): un diálogo la primera vez que se puede cerrar la temporada,
  con dónde se cierra, el +2 % de ingresos por Cristal, cuántos darían ahora (de `Balance`, como el
  botón de cerrar) y que con 90 se estrena la Gran Estación. Espera a que acabe el aviso de la zona
  abierta. Sale una vez por partida, y nunca si ya se cerró alguna temporada.
- La vibración usa el *haptic feedback* de la vista, así que no hace falta el permiso `VIBRATE`.

**Temporadas y Cristales** (detalles en [docs/balance.md §6](docs/balance.md#6-decisiones-y-desviaciones-del-enunciado))

- Solo se puede cerrar la temporada con la última zona abierta. La hoja Progreso (botón del Cristal
  en el HUD) enseña cuántos Cristales darías y un punto naranja avisa cuando hay algo nuevo: se
  puede cerrar la temporada, comprar una ventaja o hay logros sin ver.
- Cristales = `⌊7 × (ganado / 1 mil M €)^(1/8)⌋`. Con una raíz tan suave, el mejor momento para cerrar
  la primera temporada cae entre las 2 y las 3 h.
- La tienda tiene 8 ventajas (415 Cristales). No hay «empezar con todo desvelado», porque lo
  desvelado ya se conserva entre temporadas.
- Las ventajas de inicio (dinero, Taquilleros, remonte, Zona media) se notan desde la temporada
  siguiente, y la tienda lo indica. Las demás actúan al momento.
- «Reiniciar partida» en Ajustes lo borra todo, Cristales y ventajas incluidos; el diálogo lo avisa.
- Al abrir una zona aparece un aviso breve con el tiempo de temporada, y «¡récord!» si mejora el
  anterior. Al empezar una temporada, otro con el bonus nuevo.

**La Gran Estación** (detalles en [docs/balance.md §6](docs/balance.md#6-decisiones-y-desviaciones-del-enunciado))

- Se estrena con **90 Cristales ganados** en total (gastarlos no cuenta en contra), desde la hoja
  Progreso. El botón «Estrenar la Gran Estación» cierra la temporada como «Cerrar temporada» y,
  además, se muda. Al ritmo del bot llega en la cuarta temporada, a las 6 h 39 min.
- La mudanza es para siempre: no se vuelve a la primera estación, que queda en Progreso con sus
  récords. Elegir estación en cada temporada habría duplicado el balance.
- Se conservan los Cristales, las ventajas, los logros, los récords y las pestañas desveladas. Las
  zonas se descubren de nuevo. Las ventajas de inicio también valen allí: «Remonte renovado» mejora
  El Valle y «Accesos abiertos» abre los Lagos.
- Cada estación es un `StationDef` (`Station.kt`): mapa, zonas, generadores, servicios, tipos de
  remonte, mejoras y base de los Cristales. El motor, el render y la interfaz leen la de la
  partida, así que una tercera estación sería otro `StationDef` con su mapa.
- Tiene todo lo de la primera más contenido propio: 2 generadores, 2 servicios y 15 mejoras. Lo
  aprendido sigue valiendo y hay cosas nuevas que descubrir.
- **Teleférico**: el tipo que sigue a la Telecabina, con cabinas de 40 plazas. Allí los remontes
  suben hasta «Teleférico +k», y «De pico a pico» empieza ya como teleférico. Se dibuja con doble
  cable y cabinas rojas.
- **Snowpark**: un quinto color de pista, morado y con saltos dibujados, que sube la variedad
  a +75 %.
- La llegada tiene un destello (0,8 s), la montaña entera sin velo durante 1,4 s y la bajada hasta
  el Valle (2,6 s). Es la única animación de más de 300 ms, como permite el enunciado.
- Récords agrupados por estación en Progreso, con el nombre de cada una encima.

**Logros** (detalles en [docs/balance.md §6](docs/balance.md#6-decisiones-y-desviaciones-del-enunciado))

- 30 logros, todos con el mismo premio: +1 % de ingresos para siempre. Se suma al bonus de los
  Cristales (`1 + 2 % × Cristales ganados + 1 % × logros`), así que los 30 juntos dan +30 %. Se nota
  en la primera hora y no descuadra el final de la partida.
- El motor los comprueba en cada tick y los apunta en `Progress`, así que no se pierden ni al cerrar
  la temporada ni al mudarse. Los que miden algo de la temporada (ingresos, esquiadores, mejoras)
  se pueden conseguir en cualquiera.
- Al conseguir uno aparece un aviso breve con su bonus. Si llegan varios a la vez, van en un solo
  aviso.
- En Progreso salen primero los 3 más cercanos, con su barra y el porcentaje escrito. «Ver todos los
  logros» despliega la lista entera, con los conseguidos marcados. El punto naranja del HUD también
  avisa de los logros nuevos, hasta abrir Progreso.
- Abrir una zona o estrenar la Gran Estación se quedan en el 99 % hasta hacerlo: poder pagarlo no
  basta.
- La lista entera enseña desde el principio los de la Gran Estación, como anticipo de lo que viene.

**Nevadas** (detalles en [docs/balance.md §6](docs/balance.md#6-decisiones-y-desviaciones-del-enunciado))

- Todo se cuenta en segundos de juego, no con el reloj: la nube sale tras 8–15 min jugando, al azar,
  y nunca con la app cerrada. Cambiar la hora del móvil no la adelanta ni la retrasa.
- La nube cruza la montaña de izquierda a derecha en 20 s, por debajo del HUD. Se toca en un área de
  92 × 52 dp (el mínimo es 48 dp) y lleva «×3» escrito, no solo el color.
- Tocarla da 1 min de nevada: ingresos ×3, también los de los toques. El €/s del HUD ya lo incluye y
  a su lado aparece «❄ ×3». Si se escapa, la siguiente sale a los 8–15 min.
- Fuera de la app no nieva: lo ganado offline va sin el ×3, y la nevada y la nube siguen donde
  estaban al volver.
- Cada temporada empieza en calma: la primera nube sale a los 8 min.
- La tienda gana una 8.ª ventaja, «Meteorólogo propio» (40 Cristales): las nubes pasan el doble de a
  menudo.
- El bot toca todas las nubes. Con ellas tardaba un 15–17 % menos y se salía de los rangos, así que
  se encarecieron las zonas: la Zona media pasa de 60 K a 100 K € y su contenido cuesta ×120 en vez de
  ×80; la Cumbre, de 12 mil M a 20 mil M €. En la Gran Estación, el contenido de los Lagos cuesta ×110, el del
  Glaciar ×1.200 y los Picos 5 mil B €. Sin tocar ninguna nube, la partida va un 20 % más lenta y sigue
  dentro de los rangos salvo el primer cierre (3 h 6 min). Más tarde, al encarecer la afluencia, la
  Cumbre bajó a 15 mil M € y después a 8 mil M €, y el Glaciar a 220 mil M € (ver
  [Afluencia más cara](#afluencia-más-cara)).
- En el HUD, si la fila de cifras no cabe (pantalla estrecha, letra grande o nevada), se recorta con
  «…» la de esquiadores, que también sale en la barra de debajo. Así el HUD nunca cambia de altura.

**Anuncios** (detalles en [docs/balance.md §6](docs/balance.md#6-decisiones-y-desviaciones-del-enunciado))

- Solo hay anuncios recompensados, y siempre los pide el jugador. Salen en tres sitios: el Turbo del
  HUD, «Doblar (ver anuncio)» en «Mientras no estabas…» y +25 % de Cristales al cerrar la temporada
  (también al estrenar la Gran Estación). No hay intersticiales, banners ni anuncios que salgan solos.
- Aparecen al abrir la Zona media por primera vez. Antes no hay botones ni se pide el
  consentimiento.
- Un botón de anuncio solo se ve si hay un anuncio cargado. Si el anuncio falla o se cierra antes de
  tiempo, no pasa nada: no hay premio y el diálogo sigue abierto. Con el premio, los diálogos del
  Turbo y del cierre se cierran solos, y «Mientras no estabas…» enseña la cantidad ya doblada.
- El Turbo da ×2 de ingresos y toques durante 1 h por anuncio, hasta 4 h. Otro anuncio solo cabe con
  3 h o menos, para no perder parte del premio. En el HUD, el botón Turbo enseña «×2» o la cuenta
  atrás (h:mm), y el €/s ya incluye el ×2.
- El Turbo se guarda como los segundos que quedan. Jugando lo gasta el tick y, con la app cerrada,
  el tiempo fuera: lo ganado offline va a ×2 hasta que se acaba y después al ritmo normal. Con el
  reloj hacia atrás no se gasta nada, igual que el offline no cobra nada. Se conserva al cerrar la
  temporada y al mudarse.
- «Doblar» vale una vez por aviso. Si vuelves a salir con el aviso abierto, lo nuevo se suma pero ya
  no se puede doblar.
- El +25 % se aplica a la fórmula de los Cristales antes de redondear hacia abajo.
- El consentimiento va con UMP, como pide Google: se consulta una vez por arranque (desde la
  primera Zona media) y, si hace falta (en la UE, por ejemplo), sale el formulario antes del primer
  anuncio. Solo con el consentimiento se inicia el SDK, en un hilo aparte, y se carga el primer
  anuncio. Ajustes ofrece «Privacidad de anuncios» siempre que UMP lo pide, también tras reiniciar
  la partida: mientras los anuncios no vuelven, solo se consulta a UMP si el jugador ya pasó por el
  consentimiento en ese móvil, sin enseñar formularios ni cargar anuncios.
- Las peticiones van marcadas como no dirigidas a niños ni a menores de la edad de consentimiento,
  desde una sola constante (`AdMobAds.FOR_CHILDREN`), y con anuncios aptos para todos los públicos
  (`MAX_AD_CONTENT_RATING_G`), como el juego (PEGI 3). En Play, el público objetivo es de 18 años o
  más (ver [docs/play-store.md](docs/play-store.md#público-objetivo)). Las etiquetas de AdMob para esto están
  obsoletas, pero la que las sustituye no tiene un valor «no va dirigido a niños», así que se
  mantienen.
- Si un anuncio no carga (sin conexión o sin anuncios que dar), se reintenta a los 30 s, 1, 2, 4, 8
  y 16 min, y cada vez que se vuelve a la app. Si se pierde la conexión con un anuncio ya cargado,
  su botón sigue mientras se pueda enseñar; si falla al enseñarlo, no pasa nada.
- Con el Turbo siempre activo, el bot llega a todo un 47 % antes (9 h 37 min frente a 18 h 8 min).
  Sin anuncios cumple todos los hitos, así que el Turbo no hace falta para ninguno.

**Pulido**

- Todo lo que se toca mide al menos 48 dp. En la montaña, algunas zonas de toque eran más pequeñas
  desde la primera fase, y ahora miden 48 dp:
  - Los edificios se tocan a 24 dp de su centro y ganan a remontes y pistas, que se pueden tocar en
    cualquier punto de su recorrido.
  - Remontes y pistas tienen una franja de 48 dp. Si el dedo cae cerca de dos, gana el más cercano.
  - El cartel de la zona siguiente se toca en 48 dp de alto, aunque se dibuje más bajo.
  - La Taquilla ya tenía 64 dp.
- Las animaciones de la interfaz duran entre 200 y 300 ms. Dos de la montaña son más largas a
  propósito:
  - el zoom al abrir una zona (1,6 s), que es el premio de abrirla, como la llegada a la Gran
    Estación;
  - el «+5 €» que sube al tocar la Taquilla (0,9 s), que en 300 ms no daría tiempo a leer.

  Los puntos, la nube y la nieve son simulación, no transiciones.
- Nada depende solo del color:
  - la barra de demanda escribe el porcentaje;
  - las pistas dicen su dificultad en su tarjeta y en su ficha, y el snowpark lleva saltos
    dibujados;
  - el cartel de zona cambia de candado cuando se puede pagar;
  - el cuello de botella tiene su aviso con texto;
  - el Turbo enseña «×2» o su cuenta atrás.
- El balance final es el de las fases anteriores: el bot sin anuncios cumple todos los objetivos, y
  con el Turbo va un 46 % más rápido. No hizo falta tocar ningún número. (Después, la afluencia se
  encareció: ver [Afluencia más cara](#afluencia-más-cara).)
- Versión 0.2.0 (`versionCode` 2).

**Aviso de estación a tope** (opcional)

- Sale una vez por ausencia, cuando se llena el tope offline (4 h, o más con la mejora y la
  ventaja). Si vuelves antes, no sale; si vuelves después, desaparece al abrir la app.
- Es una alarma inexacta: Android puede retrasarla un poco para ahorrar batería, pero así no hace
  falta el permiso de alarmas exactas. Si el móvil se reinicia, ese aviso se pierde; el siguiente se
  programa la próxima vez que salgas de la app.
- El permiso (Android 13 o más) se pide una sola vez, al cerrar el primer «Mientras no estabas…», y
  nunca al abrir la app. Si lo niegas, el aviso se queda apagado. Encenderlo en Ajustes lo vuelve a
  pedir; si Android ya no deja pedirlo (tras dos negativas), hay que darlo en los ajustes de Android.
  El interruptor solo sale encendido si el aviso puede llegar.
- Antes de Android 13 no hay permiso que pedir: el aviso viene encendido y se apaga en Ajustes.
- Tocar el aviso vuelve a la partida, igual que el icono de la app.
- Los ajustes, el aviso incluido, sobreviven al cierre de temporada y al reinicio.

**«Sin anuncios»** (opcional, no se ha hecho)

- En su lugar está la tienda con dinero real ([docs/tienda.md](docs/tienda.md)), hecha en modo de
  pruebas. Una compra de verdad necesita los productos creados en Play Console y testers de licencia
  para comprobarla y ver que se restaura al reinstalar. Aquí no hay forma de probarla: la lógica se
  prueba con una tienda falsa.
- Si se quiere, encaja sin rehacer nada: un producto no consumible más en `Products` y en Play
  Console. Si está comprado, la pantalla da el premio sin enseñar el anuncio. Se restauraría como el
  ×2, al abrir la app.

**Técnica**

- El Kotlin integrado de AGP 9 sustituye al plugin `kotlin-android`.
- Robolectric está fijado en **4.17**: el runtime nativo de 4.18.x daba HTTP 429 (límite de
  peticiones) al descargarse de Maven Central. Para no depender de esa descarga, los tests de UI
  quedan detrás de `-PuiTests`.
- kotlinx-coroutines-test está en 1.9.0, la misma versión de corrutinas que ya traen DataStore y
  Lifecycle.
- Anuncios con `play-services-ads` 25.5.0 y consentimiento con `user-messaging-platform` 4.0.0, que
  ya no viene dentro de `play-services-ads` y hay que añadirlo aparte. El SDK añade sus permisos
  (internet, estado de la red e ID de publicidad).
- Compras con Google Play Billing Library 9.1.0 (`billing-ktx`), que añade su permiso
  (`com.android.vending.BILLING`).
- Lint no da errores. Quedan 3 avisos a propósito:
  - Dos `NewerVersionAvailable`, por las versiones fijadas que se explican arriba.
  - `ObsoleteSdkInt`, por la carpeta `mipmap-anydpi-v26`: renombrarla a `mipmap-anydpi` rompe el
    enlazado de recursos con esta versión de AGP.

## Segunda fase

Se hace por partes, cada una en su commit:

- [x] **Temporadas y Cristales**: cerrar la temporada, tienda de ventajas, récords y hoja Progreso.
- [x] **La Gran Estación**: una segunda estación más grande (4 zonas, 10 remontes, 20 pistas) con
  teleférico, snowpark, contenido nuevo y una llegada animada.
- [x] **Logros**: 30 logros con +1 % de ingresos cada uno, aviso al conseguirlos y lista en Progreso
  con los más cercanos primero.
- [x] **Nevadas**: cada 8–15 min de juego cruza una nube; tocarla da 1 min de ingresos ×3.
- [x] **Anuncios recompensados**, siempre opcionales: Turbo ×2, «Doblar» y +25 % de Cristales, con
  AdMob y el consentimiento de UMP.
- [x] **Pulido y publicación**: zonas de toque de 48 dp también en la montaña, versión 0.2.0, la
  guía para Play Console y un borrador de la política de privacidad.
- [x] **Aviso de estación a tope** (opcional): «Tu estación está a tope: vuelve a cobrar» cuando se
  llena el tope offline, con el permiso pedido tras la primera vuelta y un interruptor en Ajustes.
- [ ] **«Sin anuncios»** (opcional): no se ha hecho. Los motivos, y cómo encajaría, están en
  [Decisiones y desviaciones](#decisiones-y-desviaciones). En su lugar está la tienda con dinero
  real, hecha en modo de pruebas: «Ingresos ×2 para siempre» y packs de Cristales
  ([docs/tienda.md](docs/tienda.md)).

Fuera de esta fase, la arquitectura admite sin rehacer nada:

- **Precio del forfait ajustable.** El forfait se calcula en un único sitio (`Economy.of`). Bastaría
  un factor de precio en el estado y una curva de elasticidad sobre la demanda.
- **Esquí nocturno.** Una mejora (`Effect`) que amplía las horas de apertura: un multiplicador de
  afluencia o una franja horaria en `Economy`. Los efectos son un `sealed interface` al que se le
  añaden casos.

## Mejora visual

Objetivo: que la estación se vea bonita y viva, sin bugs en los esquiadores. Va por fases, cada
una en su commit.

**Antes y después.** A la izquierda, antes de la fase 0; a la derecha, como está ahora. La leyenda
de los puntos cambia porque antes se dibujaban de 2 a 5 veces menos de los previstos (fase 1); el
juego es el mismo. Las 12 situaciones de `MountainScreenshotTest` están con el mismo nombre en
`docs/img/antes/` y `docs/img/despues/`. Las casetas y estaciones de las fases 1 y 3, y las
casitas con tejado de la fase 4, ya no están: se quitaron después (ver «Sin casetas», al final). Más
tarde, la plaza ganó margen (ver «Más margen en la plaza»).

<table>
  <tr><th>Antes</th><th>Después</th></tr>
  <tr>
    <td><img src="docs/img/antes/inicio.png" width="360" alt="Antes, primera partida: la pista es una línea fina y la Taquilla es un cuadrado naranja"></td>
    <td><img src="docs/img/despues/inicio.png" width="360" alt="Después, primera partida: la pista es una cinta con su señal, la cinta tiene un cuadradito en cada punta y hay pinos"></td>
  </tr>
  <tr>
    <td><img src="docs/img/antes/cumbre.png" width="360" alt="Antes, la primera estación entera: pistas sin señal, remontes sin torres y los servicios como cuadrados al pie de las pistas"></td>
    <td><img src="docs/img/despues/cumbre.png" width="360" alt="Después, la primera estación entera: pistas con su señal, remontes con torres y un cuadradito en cada punta, pinos y los servicios en fila en la plaza"></td>
  </tr>
  <tr>
    <td><img src="docs/img/antes/gran_picos.png" width="360" alt="Antes, la Gran Estación entera: casi nadie en las pistas, y los servicios y las colas amontonados a su pie"></td>
    <td><img src="docs/img/despues/gran_picos.png" width="360" alt="Después, la Gran Estación entera: esquiadores en la mayoría de las pistas, colas de puntos bajo cada remonte y los edificios en fila"></td>
  </tr>
  <tr>
    <td><img src="docs/img/antes/teleferico_cola.png" width="360" alt="Antes, la entrada del teleférico: la cola es un bloque de puntos encima de los edificios"></td>
    <td><img src="docs/img/despues/teleferico_cola.png" width="360" alt="Después, la entrada del teleférico: la cola espera en zigzag bajo el cable, solo con puntos, y los edificios tienen su fila"></td>
  </tr>
</table>

- **Primera partida:** la pista pasa de línea a cinta con su señal (●) y hay pinos, también bajo el
  velo de la Zona media. La cinta sigue con un cuadradito en cada punta y la Taquilla, naranja con
  su icono.
- **La primera estación entera:** cada pista tiene su señal (■ ▲ ◆) y los remontes, torres y
  cabinas más pequeñas. Los servicios van en fila en la plaza, que tiene caminos.
- **La Gran Estación entera, a 360 dp:** antes casi nadie bajaba por las pistas, y los servicios y
  las colas se amontonaban a su pie. Ahora se ven esquiadores en la mayoría de las pistas y cada
  cosa tiene su sitio.
- **La entrada del teleférico:** antes la cola era un bloque de puntos encima de los edificios.
  Ahora espera en zigzag bajo el cable, solo con puntos, y los edificios tienen su fila.

**Fase 0, diagnóstico.** Las capturas de antes están en `docs/img/antes/`, una por situación de
`MountainScreenshotTest`. Los 12 tests de «Esquiadores sin bugs» de `SkierSimTest` fallan con el
código de esta fase, como se esperaba. Lo que fallaba:

- Los puntos salían de la pista ya repartidos a lo ancho y al acabarla saltaban al punto final.
- Al subir al remonte saltaban 14 dp, del hueco de la cola al cable. Arriba, del asiento a la pista.
- La cola era un bloque de 4 filas, pintado encima de los edificios y de la Taquilla.
- En un nodo de montaña sin salida cruzaban la montaña andando. En la base andaban en línea recta,
  a través de los edificios, hasta un punto por debajo de la plaza.
- Los enfadados se hundían al irse, y los pasajeros se pintaban sobre las cabinas cerradas.
- Gran Estación con los remontes como cuello de botella: cada remonte del pueblo embarcaba solo su
  parte. En los Picos se iban enfadados 132 puntos en 2 minutos y las pistas se quedaban vacías.
- La escala de puntos suponía 140 s por esquiador, pero en realidad pasan de 28 a 65 s: salían de 2
  a 5 veces menos puntos de los previstos.
- Con la montaña entera, la plaza mide 24 dp: no caben edificios, colas y paseo.

**Fase 1, esquiadores sin bugs.** Los 12 tests de `SkierSimTest` pasan, con `DotRules` reescrito
para medir con la geometría exacta que se dibuja.

- Las medidas que comparten la simulación, el dibujo y los tests están en `Layout`. La plaza es una
  franja de 45 dp abajo, con cualquier zoom: puerta de las estaciones, cola, paseo y fila de
  edificios. La cámara encaja la montaña en el resto.
- Por la plaza se anda por caminos: de la puerta de la Taquilla al paseo, por el paseo hasta la
  cola, y del final de una pista al paseo. Los que se van se desvanecen en el paseo, sin moverse.
- La cola entra por la puerta de su estación: un zigzag de tres carriles en un pasillo vallado bajo
  ella y, si no cabe, sigue por el paseo. En la montaña, una fila recta desde el costado de la
  estación. Las estaciones de telesilla, telecabina y teleférico tapan a los que esperan dentro y
  a los que suben y bajan.
- Las sillas y cabinas se guardan una a una, así que sus pasajeros van siempre en ellas, también
  si cambia el ritmo o el remonte mejora a mitad. Salen siempre del embarque. En el telesquí se
  coge la percha a ras de suelo. En las cabinas cerradas los pasajeros se funden al subir.
- En las pistas salen en fila, se abren poco a poco y se juntan al acabar. Su ancho cambia poco a
  poco al mejorarlas o saturarse.
- En un nodo sin salida, el punto se desvanece en la estación: nadie cruza la montaña andando.
- Gran Estación: con los remontes como cuello de botella, cada uno embarca la parte que atiende de
  los que le llegan. La escala se elige con los que se ven y con el tiempo que dura de verdad cada
  esquiador, medido en esquiadores para que no se dispare al cambiarla, con pasos 1, 2, 3, 5 y un
  pool de 400. Ahora tienen a alguien bajando el 98 % de las pistas abiertas en el Valle, el 81 %
  en los Lagos, el 62 % en el Glaciar (con los remontes muy saturados) y el 73 % en los Picos.
- Mapas: tres finales de pista se apartan unos dp para no caer en el zigzag de un remonte, dos colas
  crecen hacia el centro para no salirse de la pantalla, y el restaurante de la primera estación,
  el de la Gran Estación y el helisquí salen de encima de las pistas.

**Fase 2, pistas.** Las pistas parecen pistas, y la dificultad se lee también sin color.

- Cada pista abierta es una cinta del mismo ancho por el que bajan sus esquiadores. Se estrecha a la
  mitad en los extremos, que son redondos. El ancho crece con el nivel hasta un tope de 11 dp.
- Un borde blanco fino la separa de lo que cruza: otra pista, la sombra, el hielo.
- Señal de salida: un disco blanco sobre la pista, pasada la estación de arriba, con el símbolo de
  su dificultad. ● verde, ■ azul, ▲ roja, ◆ negra y ★ snowpark. Se pinta encima de los remontes
  para que ninguna cabina la tape; los esquiadores pasan por encima.
- La señal va a 22 dp de recorrido desde arriba, o al 20 % de la pista si es más, para apartarse
  de los remontes que salen de esa estación. `SlopeLookTest` comprueba que se ve entera en las dos
  estaciones, con cada zona y en dos pantallas.
- Mapas: Vértigo sale más recta del Pico Sur, porque su señal pisaba la de Helada.
- Balizas no: la Gran Estación ya va justa de sitio y no ayudaban a leer el mapa.
- Los trazos se guardan sin cajas (`SparseArray`): dibujar no crea un objeto por cada grosor.

**Fase 3, remontes y estaciones.** Cada remonte tiene sus estaciones abajo y arriba, según el tipo.
Caben en los mismos rectángulos que ya usaban la simulación y `DotRules`, así que los esquiadores
siguen sin entrar en ellas.

- Cinta: arranca de una caseta baja con un arco de entrada oscuro. Un arco o un pórtico sueltos,
  encima del pasillo de la cola, parecían un candado o el asa de una maleta.
- Telesquí: caseta con tejado a dos aguas y puerta, abajo al lado del arranque y arriba sobre el
  nodo.
- Telesilla: estación con tejado y la polea donde da la vuelta el cable.
- Telecabina y teleférico: edificio más grande con ventanas y una entrada con marquesina mirando a
  la plaza. El del teleférico lleva una franja roja, como sus cabinas.
- La cola entra por esa entrada. El pasillo vallado del zigzag tiene el suelo del color del paseo,
  vallas más visibles y postes. Si no cabe, sigue por el paseo. Los naranjas y rojos de la
  impaciencia no cambian.
- Torres: postes con brazo bajo el cable, una cada 42 dp como mucho y a 24 dp de cada punta, para
  que no caigan en la estación más grande con ninguna inclinación.
- Cabinas más pequeñas: la de telecabina pasa de 11 × 8 a 8,5 × 6,5 dp y la del teleférico, de
  17 × 12 a 13 × 9,5. En su ventana se ve una cabeza por cada pasajero.

**Fase 4, la base y los detalles.** La plaza tiene sus caminos, los servicios son casitas y en
la montaña hay pinos.

- Caminos: además del paseo, desde el final de cada pista abierta baja un camino hasta él. Es por
  donde ya andaban los esquiadores.
- Casitas: los servicios y la Taquilla son casitas planas con tejado a dos aguas y su icono en la
  fachada. Las de los servicios tienen tejado de teja; la Taquilla es naranja, con el tejado más
  oscuro. Crecen un poco para que el icono se siga leyendo: 20 × 16 dp los servicios y 26 × 20 la
  Taquilla. La fila baja medio dp para no tocar a quien anda por el paseo. Se tocan igual, a 24 dp
  de su centro.
- Pinos: 65 en la primera estación y 53 en la Gran Estación, en grupos y con claros, solo en la
  parte baja de la montaña. Son fijos: un script los sacó una vez con las reglas de `PineRules`, y
  `BaseLookTest` comprueba que ninguno pisa pistas, remontes, estaciones, edificios ni la plaza
  con ningún zoom. Los de las zonas cerradas quedan bajo el velo; los de la colina del primer
  plano, no.
- Insignias «+k»: texto pequeño y gris sobre una pastilla blanca suave, al lado de la estación de
  arriba. Van del lado del que no sale casi en horizontal ningún cable ni pista. En el Pico Norte
  van a la izquierda, para no tapar el cable del teleférico.
- Mapas: los dos restaurantes y el balneario se apartan unos dp de los remontes y de la insignia
  del Hielo.
- Dibujar no crea objetos en cada frame: los textos (insignias, rótulo de zona y leyenda) se miden
  una vez, el degradado del velo se crea una vez y los bucles van por índice.

**Fase 5, repaso final.** Repaso con ojo de jugador, a 360 dp, de las 12 situaciones de
`MountainScreenshotTest` y de las capturas de la galería, contra los criterios de aceptación:

- Se reconocen las pistas (cintas con su señal), los remontes con sus dos estaciones, la entrada
  del teleférico con su cola y los esquiadores bajando.
- Ningún esquiador salta, atraviesa la montaña o los edificios, flota ni se hunde: lo comprueba
  `SkierSimTest` en sus 12 situaciones, 2 min a 60 fps cada una.
- La cola sigue diciendo cuánto se satura: llena el zigzag, sigue por el paseo, y los que esperan
  se ponen naranjas y rojos.
- En la Gran Estación se ven esquiadores en las pistas, también con la montaña entera:
  `SkierSimTest` pide que, de media, más de la mitad de las abiertas tenga a alguien bajando.
- La dificultad se distingue sin color, por el símbolo de la señal.
- Pasan los 141 tests JVM y los 67 de interfaz. La economía no ha cambiado: de `Balance` solo
  cambió `MAX_DOTS`, el tamaño del pool de puntos, y los tests de ritmo son los mismos.

No hizo falta tocar el dibujo. La galería de arriba usa ya las capturas nuevas; las dos de la
montaña entera, a 480 px, el ancho al que se muestran.

**Sin casetas.** Al jugador no le gustaron las casetas ni la cola vallada, así que los remontes y
los edificios vuelven a ser como antes de la mejora:

- Cada remonte tiene un cuadradito en cada punta, sin casetas, edificios ni arcos. Las torres, las
  cabinas pequeñas y las señales de las pistas se quedan.
- La Taquilla y los servicios son otra vez un rectángulo redondeado de su color con el icono en
  blanco, sin tejado. Miden lo mismo que las casitas (26 × 20 y 20 × 16 dp), así que la fila de la
  plaza y los toques no cambian.
- La cola son solo puntos. En el pueblo esperan en el mismo zigzag de tres carriles bajo el
  remonte y, si no cabe, siguen por el paseo: sin vallas, postes, rayas ni suelo, y sin pisar los
  edificios. En la montaña, en fila desde el nodo.
- Los que van a subir esperan en el pie del cable. En la telesilla, la telecabina y el teleférico
  el cable arranca un poco por encima de la plaza (5,5, 9,1 y 13,1 dp), para que lo que cuelga no
  la toque. En los primeros 8 dp de recorrido pasan a su silla, percha o cabina, y en los últimos 8
  vuelven: nadie salta. En las cabinas cerradas se funden al subir y reaparecen al bajar.
- La insignia «+k» va a un lado de la punta de arriba, tan apartada como antes y por encima de la
  fila de la cola. Seis pinos se mueven un poco porque quedaban debajo.
- Los tests miden los cuadrados en vez de las estaciones. `PineRules` añade el pie del cable y la
  fila de las colas de la montaña, y `LiftLookTest` comprueba que la insignia no tapa esa fila.

La economía y el ritmo no cambian.

**Más margen en la plaza.** El jugador pidió más espacio entre el paseo de los esquiadores y los
edificios, con la Taquilla en medio y los demás un poco más separados:

- La fila de edificios baja 6,5 dp: su centro pasa de 33,5 a 40 dp bajo la línea de la plaza.
  Entre el paseo y la Taquilla quedan 5,5 dp (antes se tocaban), y 7,5 con los servicios. La plaza
  crece de 45 a 54 dp para que también quede margen abajo: 4 dp bajo la Taquilla y 6 bajo los
  servicios. La montaña se encaja en el resto: en una pantalla baja, con la montaña entera, se ve
  un poco más pequeña.
- La Taquilla sigue en medio y los servicios se abren a sus lados, igual en las dos estaciones: la
  Cafetería y el Alquiler, a 0,12 del ancho del mapa (antes 0,105), y cada uno de los demás, a 0,11
  del anterior (antes 0,095). Con la montaña entera, a 360 dp, entre edificio y edificio quedan unos
  17 dp; antes, unos 12.
- Los que compran el forfait siguen saliendo por la puerta de la Taquilla y subiendo al paseo; ahora
  andan unos dp más.
- `BaseLookTest` lo comprueba con cada zona y en dos pantallas: los edificios dejan 4 dp con el
  paseo y 2 con el borde de la plaza (la Taquilla, también cuando crece al tocarla) y 15 dp entre
  ellos; la Taquilla queda en medio de sus vecinos, y cada servicio se ve entero desde la zona en
  que se compra. Con la plaza de antes, el test falla.

La economía y el ritmo no cambian.

**Panel más bajo.** El jugador quería ver más montaña, así que el panel de compras ocupa menos
pantalla. Su lista pasa de un 38 % del alto de la pantalla (entre 200 y 340 dp) a un 30 % (entre
170 y 280 dp). En un móvil de 850 a 915 dp de alto, el panel empieza unos 65 dp más abajo y la
montaña se queda con la mitad de la pantalla. Se siguen viendo dos o tres tarjetas, y plegado
(con la flecha de la derecha de las pestañas) sigue mostrando solo las pestañas.

**Pop-ups del HUD.** El jugador preguntó para qué sirve la estrella y pidió que, al tocarla, lo
explicara un pop-up; y lo mismo con el dinero y los esquiadores, con el número exacto y de dónde
sale. Cada pop-up da la cifra exacta en grande, qué es, y la cuenta fila a fila con los números del
momento:

- **Estrella (Reputación).** La reputación con dos decimales (4,40 ★ de 5) y para qué sirve:
  multiplica a los que quieren venir, ×0,5 con 0 ★, ×1 con 2,5 ★ y ×1,5 con 5 ★. Debajo, cuánto
  multiplica ahora, demanda / capacidad, la tolerancia a colas y el mínimo de satisfacción (si hay
  mejoras que los den), la satisfacción y hacia dónde va: satisfacción × 5, a la que se acerca en
  más o menos un minuto. La nota de debajo da la fórmula; con la Megafonía o las Colas VIP, con su
  margen. Acaba con cómo subirla.
- **Dinero.** La cifra exacta (2.100.000.000 €) y los ingresos por segundo, factor a factor: los
  esquiadores atendidos, el forfait, servicios × satisfacción y los multiplicadores que actúan
  (Cristales y logros, nevada, Turbo). Debajo, lo que da cada toque en la Taquilla.
- **Esquiadores.** Los atendidos por minuto: la demanda (afluencia × reputación × variedad ×
  mejoras) frente a la capacidad, la menor de remontes y pistas. Acaba diciendo qué los frena: los
  remontes, las pistas o nada.
- Se abren tocando la cifra o su icono. Los €/s y la nevada también abren el del dinero, y la barra
  demanda/capacidad, el de los esquiadores. El HUD no cambia de tamaño: Compose ya amplía la zona de
  toque de cada cifra hasta los 48 dp, y el test lo comprueba.
- Las cuentas son las mismas que usa la economía. `EconomyTest` comprueba, en tres partidas (la
  nueva, una con 20 Taquilleros y otra con todos los multiplicadores), que las filas dan justo las
  cifras del HUD y que la reputación va hacia satisfacción × 5.

La economía y el ritmo no cambian.

**Estrella en la mejor opción.** El jugador contó que, al subir la afluencia, la demanda pasa de
largo a la capacidad y cuesta saber qué comprar para cubrirla, y pidió una señal de cuánto mejora
cada compra. Tras ver capturas de varias versiones (el porcentaje bajo el botón, en una o en dos
líneas, la tarjeta coloreada…), eligió la más sencilla:

- La mejor compra lleva una **estrella** naranja en la esquina de arriba a la izquierda del icono.
  La tarjeta no cambia de color ni lleva cifras. Al principio solo salía cuando la demanda pasaba de
  la capacidad; el jugador pidió verla siempre, y ahora sigue aunque quepan todos.
- La mejor es la que más sube la capacidad de la estación (la menor de remontes y pistas) **por
  cada €**, entre los remontes, las pistas y las mejoras a la venta en las pestañas que ya se ven.
  Cuenta el precio: mejorar Conejo la sube un 6,8 % por 799 €, y Ardilla, un 2,7 % por 165 €; por
  cada €, Ardilla da casi el doble y se lleva la estrella. Puede marcar algo que aún no se puede
  pagar si compensa esperar: al empezar, construir El Prado (+180 % por 420 €) antes que mejorar la
  cinta (+20 % por 120 €). La barra de la tarjeta dice cuánto falta.
- Cada compra se prueba con el motor de verdad, como si se comprara: construir un remonte cuenta la
  pista que abre, una mejora de los remontes no suma nada si faltan pistas, y en las pistas se
  respeta ×1, ×10 o Máx.
- El aviso «Cuello de botella» abre la pestaña de la estrella y baja la lista hasta su tarjeta.
  Antes abría la del cuello; ahora «Pistas» puede llevar a una mejora o a un remonte que trae su
  pista.
- Los porcentajes se quedan en la ficha: la de cada remonte y pista dice «Capacidad de la estación
  +2,7 %», cuánto la sube esa compra.
- La estrella va sobre un círculo blanco que la despega del icono, con un contraste de más de 3:1, y
  TalkBack lee «Mejor opción: la que más capacidad da por su precio».
- `PreviewTest` comprueba que cada cifra es justo lo que da la compra (con ×1, ×10 y Máx) y que la
  estrella sigue al precio; `GameScreenTest`, que hay una sola estrella, en la tarjeta de Ardilla,
  que el aviso lleva hasta ella, que se mueve al comprarla y que sigue aunque quepan todos.

La economía y el ritmo no cambian.

## Afluencia más cara

El jugador contó que, en cuanto salió el Autobús, en un segundo tenía dinero para 13 de golpe: la
demanda llegó al 1.000 % de la capacidad, las colas hundieron la satisfacción y el dinero se vino
abajo. Pidió revisar toda la afluencia, no solo el Autobús. Después de una primera vuelta, vio que
las mejoras de afluencia seguían saliendo demasiado baratas y que era fácil pasarse de demanda, así
que hubo una segunda.

**Cómo se mide.** El bot del test de ritmo juega la partida entera y guarda una foto por minuto. En
cada foto se prueba a gastar unos segundos de ingresos en Máx de cada generador y se apunta cuánto
sube la demanda, en veces la capacidad de ese momento. También se mira cuánto cuesta cada mejora ×2
de un generador cuando sale, en segundos de ingresos.

### Primera vuelta

**Qué pasaba.** Los generadores costaban casi lo mismo toda la partida, mientras lo que deja cada
esquiador crece ×20.000 o más (zonas, servicios y mejoras). Desde la Zona media, +10 % de demanda
costaba 0–5 s de ingresos, frente a 13–423 s para +10 % de capacidad. Cada tipo nuevo salía tan
barato que Máx compraba docenas.

**Qué cambió.**

- Cada unidad de un generador cuesta un 25 % más que la anterior (antes, un 15 %), así que el
  mismo dinero compra menos de golpe.
- Desde la Web, cada tipo pasó a costar más cuanto más tarde aparece (la Web, de 1,2 K € a 2,4 K €;
  los Vuelos internacionales, de 45 mil M € a 22,5 B €), y sus mejoras ×2 subieron más o menos igual.
- Para que el ritmo no se alargara, la Cumbre bajó de 20 mil M € a 15 mil M € y el Glaciar de 300 mil M € a
  220 mil M €.
- Los textos dicen «esquiadores» en vez de «producción», que podía leerse como dinero: la mejora
  de un generador dice «Web de reservas: esquiadores ×2».

Con 10 s de ingresos, Máx pasó de subir la demanda hasta un 18.961 % de la capacidad a un 171 %.
Pero quedaba mucho: con 1 min de ingresos, en la primera temporada, Máx aún podía comprar 12
Autobuses y subir la demanda un 233 %, y las mejoras ×2 salían por menos de 30 s de ingresos (la Web
en varios idiomas, por menos de 1 s) cuando cada una sube la demanda un 40–70 % de la capacidad.

### Segunda vuelta

**Qué cambia.**

- Los generadores cuestan unas 6 veces más: el Taquillero 20 € (antes 15), el Cartel 220 € (110),
  la Web 15 K € (2,4 K), el Autobús 600 K € (100 K), la Agencia 22 M € (3,6 M), el Hotel 500 M €
  (85 M), el Tren 8 mil M € (1,25 mil M), el Aeropuerto 240 mil M € (40 mil M), el AVE 10 B € (1,75 B) y los Vuelos
  internacionales 140 B € (22,5 B). Ahora, +10 % de demanda y +10 % de capacidad cuestan parecido
  (antes, la capacidad salía 6 veces más cara).
- Cada mejora ×2 cuesta 150 veces el precio base de su generador, más o menos la mitad de lo que
  costarían otras 10 unidades: los Uniformes 3 K € (antes 400), los Carteles luminosos 33 K € (3,5 K),
  la Web en varios idiomas 2,25 M € (90 K), los Autobuses eléctricos 90 M € (4,5 M), y así hasta el
  Aeropuerto propio, 21 mil B € (200 B). En la primera temporada, cada una sale por entre 85 s y 5 min
  de ingresos. La regla está en el código (`GENERATOR_UPGRADE_COST`), así que los precios no se
  desajustan al tocar un generador.
- Para que el ritmo no se alargue, la Cumbre baja de 15 mil M € a 8 mil M €. El Glaciar y los Picos se
  quedan como estaban.
- Con el nuevo ritmo, «Quince mejoras» llega a la 1 h 6 min y vuelve a su sitio en la lista de
  logros, detrás de «1 M € por segundo». «Primera mejora» pasa delante de «Primer servicio» y
  «Primera telesilla» delante de «Cinco estrellas»: la lista sigue el orden en que llegan.

**Antes y después** de la segunda vuelta:

| Qué mide | Antes | Ahora |
|---|---:|---:|
| Primera temporada, Máx con 1 min de ingresos: subida mediana | +59 % de la capacidad | +22 % |
| Primera temporada, Máx con 1 min de ingresos: la peor | +233 % (12 Autobuses) | +135 % (10 Carteles) |
| Primera temporada, la mejora ×2 más barata al salir | menos de 1 s de ingresos | 85 s |
| Partida entera, Máx con 10 s de ingresos: la peor | +171 % | +91 % |
| Partida entera, Máx con 1 min de ingresos: la peor | +701 % | +214 % |

El ritmo sigue dentro de sus rangos, algo más pausado: la Zona media llega a los 26,5 min, la Cumbre
a la 1 h 39 min, el primer cierre a las 2 h 50 min, la Gran Estación a las 6 h 39 min y todo
completo a las 18 h 8 min (antes, 24,8 min, 1 h 38 min, 2 h 36 min, 6 h 1 min y 16 h 11 min).

**Lo que queda.** Con el bonus de los Cristales todo sale más barato en segundos de ingresos, también
la afluencia: en la primera temporada de la Gran Estación (+303 %), los Uniformes salen por 9 s de
ingresos, y en la cuarta temporada, Máx con 1 min de ingresos puede comprar 10 Webs de golpe y subir
la demanda un 214 %. En los Picos se invierte y manda la demanda: allí ampliar la capacidad sale más
barato que llenarla. Y al empezar temporada con «Plantilla fija», los 10 Taquilleros dejan la
demanda al 333–400 % hasta comprar el primer remonte (el bot tarda 1 s).

`PacingFullGameTest` lo vigila (`no es facil pasarse de demanda`, con `-Ppacing`): en la primera temporada, Máx con 1 min de
ingresos no puede subir la demanda más de un 150 % de la capacidad y, de mediana, menos de un 50 %;
cada mejora ×2 tiene que costar al menos 1 min de ingresos al salir; y en toda la partida, Máx con
10 s de ingresos no puede subirla más de un 120 %. Con los precios de antes, el test falla. Detalles
y medidas en [docs/balance.md §4](docs/balance.md#la-afluencia-no-se-dispara) y
[§6](docs/balance.md#6-decisiones-y-desviaciones-del-enunciado).

## Tienda con dinero real

Hecha en modo de pruebas. Todo está en [docs/tienda.md](docs/tienda.md):

- «Comprar» va en Progreso, tras la tienda de ventajas: la oferta de hoy, «Ingresos ×2 para
  siempre» (4,99 €) y tres packs de Cristales (0,99 €, 2,99 € y 5,99 €), con el precio que da Play.
  Cada botón mide al menos 48 dp y el lector de pantalla dice qué compra y por cuánto.
- Los Cristales comprados solo sirven para las ventajas: no suben el bonus ni cuentan para la Gran
  Estación. Al reiniciar vuelven todos, también los gastados.
- El ×2 dobla ingresos y toques, también con la app cerrada, y se suma al Turbo y a la nevada (×4 y
  ×12). No se pierde nunca: ni al cerrar la temporada, ni al mudarse, ni al reiniciar.
- La oferta (120 Cristales por 2,99 €) sale como mucho una vez al día, en un momento tranquilo y
  nunca encima de una hoja o un diálogo. «Ver» abre Progreso en «Comprar».
- La versión de depuración compra con una tienda de pruebas que pregunta qué pasa con cada compra.
  Para publicar faltan los productos en Play Console y lo que dice
  [docs/play-store.md](docs/play-store.md#compras-dentro-de-la-app).
- Quien no paga juega igual: el test de ritmo da lo mismo que antes, al minuto.

## Dinero infinito para probar

El jugador pidió, de forma temporal, una opción en Ajustes que le diera dinero infinito para probar
la app.

- **«Dinero infinito (pruebas)»** es un interruptor más de Ajustes. En la versión de pruebas (el
  APK debug) sale siempre. En la de la tienda, solo para apagarlo: sale si estaba encendido al abrir
  los Ajustes, porque la partida viene de la versión de pruebas (al instalar la optimizada encima,
  la partida sigue). Apagado, deja de salir y allí ya no se puede encender: una partida nueva de la
  tienda nunca lo ve. Mientras los Ajustes siguen abiertos, el interruptor no desaparece al
  apagarlo.
- Encendido, la cartera se llena hasta 1 trillón de € (1,0 T €), más que la compra más cara del
  juego, y lo que se gasta vuelve al momento. Ojo con Máx: compra todo lo que permite ese dinero
  (unos 160 Taquilleros de golpe).
- Lo que se desvela al ganar dinero (tarjetas, pestañas, la zona siguiente y las mejoras que piden
  dinero ganado) sale ya, para no tener que esperar.
- Lo ganado no cambia: el dinero de la cartera no cuenta como ganado, así que los Cristales del
  cierre de temporada siguen siendo los de verdad.
- Al apagarlo vuelve el dinero que había al encenderlo; lo comprado se queda. Como los demás
  ajustes, sobrevive al cierre de temporada y al reinicio. Para volver a empezar de verdad, «Reiniciar
  partida».

`GameEngineTest` y `GameViewModelTest` comprueban que lo gastado vuelve (también con Máx), que la
Zona media sale y se abre, que al apagarlo vuelve el dinero de antes y que lo ganado no cambia;
`GameScreenTest`, el interruptor de Ajustes: en la versión de pruebas lo enciende y lo apaga, y en
la de la tienda solo lo apaga, y al volver a abrir los Ajustes ya no sale.

## Mejora visual 2

Segunda ronda para que la estación se vea más bonita y más viva, sin cambiar el juego. Va por
fases, cada una en su commit; el detalle está en [docs/visual2.md](docs/visual2.md).

**Antes y después, a 360 × 640.** A la izquierda, antes de la fase 1; a la derecha, como está
ahora. Cada fila es la misma partida. Todas las capturas, a 360 × 640 y a 392 × 850, están con el
mismo nombre en `docs/img/visual2/antes/` y `docs/img/visual2/despues/`.

<table>
  <tr><th>Antes</th><th>Después</th></tr>
  <tr>
    <td><img src="docs/img/visual2/antes/360x640/01_inicio.png" width="360" alt="Antes, primera partida a 360 dp: el cielo, liso y casi del color de la nieve; la cinta transportadora casi no se ve y el cartel de la Zona media sale cortado por arriba"></td>
    <td><img src="docs/img/visual2/despues/360x640/01_inicio.png" width="360" alt="Después, primera partida a 360 dp: el cielo va de azul a casi blanco, con una cordillera lejana; la cinta transportadora, gris; pinos con nieve y el borde de nieve de la plaza"></td>
  </tr>
  <tr>
    <td><img src="docs/img/visual2/antes/360x640/04_cumbre.png" width="360" alt="Antes, la primera estación entera a 360 dp: pistas de color liso; sobre las negras no se ven los esquiadores"></td>
    <td><img src="docs/img/visual2/despues/360x640/04_cumbre.png" width="360" alt="Después, la primera estación entera a 360 dp: las pistas, de su color como antes, y los esquiadores con un aro blanco que se ven en todas, también en las negras"></td>
  </tr>
  <tr>
    <td><img src="docs/img/visual2/antes/360x640/08_gran_picos.png" width="360" alt="Antes, la Gran Estación con los Picos a 360 dp: pistas de color liso y, sobre las negras, casi no se ven los esquiadores"></td>
    <td><img src="docs/img/visual2/despues/360x640/08_gran_picos.png" width="360" alt="Después, la Gran Estación con los Picos a 360 dp: los esquiadores, con su aro blanco, se ven en todas las pistas, también en las negras; cabinas blancas con su franja roja, pinos con nieve y el cielo en degradado"></td>
  </tr>
  <tr>
    <td><img src="docs/img/visual2/antes/360x640/11_mejora_telecabina.png" width="360" alt="Antes, un segundo después de pasar el remonte del Valle de telesilla a telecabina: en la montaña no se nota la compra"></td>
    <td><img src="docs/img/visual2/despues/360x640/11_mejora_telecabina.png" width="360" alt="Después, a los 0,4 s de la misma mejora: un halo naranja a lo largo del cable y un aro que se abre en la punta de arriba"></td>
  </tr>
  <tr>
    <td><img src="docs/img/visual2/antes/360x640/galeria/cuello_botella.png" width="240" alt="Antes, la pantalla entera a 360 × 640: el cartel «Zona media · 100 K €» sale cortado por arriba y el aviso de cuello de botella le tapa la mitad"></td>
    <td><img src="docs/img/visual2/despues/360x640/galeria/cuello_botella.png" width="240" alt="Después, la pantalla entera a 360 × 640: el cartel baja y se lee entero bajo el aviso de cuello de botella"></td>
  </tr>
</table>

- **Primera partida:** el cielo va de azul a casi blanco, con una cordillera lejana, y la montaña
  se separa de él. La cinta transportadora se ve construida y los pinos llevan nieve. La plaza
  tiene un borde de nieve.
- **La primera estación entera:** las pistas son como antes, de su color con el borde blanco fino.
  Los esquiadores llevan un aro blanco y se ven en todas, también en las negras.
- **La Gran Estación con los Picos:** los esquiadores se ven en todas las pistas, y las cabinas del
  teleférico, blancas con su franja roja, ya no se confunden con las pistas rojas.
- **Al mejorar un remonte:** destella en naranja 0,8 s. La captura de después está a los 0,4 s de
  la mejora; la de antes, a 1 s, pero antes no había destello.
- **El cartel de la zona, a 360 × 640:** antes salía cortado por arriba y el aviso de cuello de
  botella le tapaba la mitad. Ahora baja y se lee entero.

**Fase 0, diagnóstico.** Sin tocar la app:

- Capturas de antes, a 360 × 640 y a 392 × 850, en `docs/img/visual2/antes/`: las 12 situaciones
  de `MountainScreenshotTest` (solo la montaña, del tamaño que tiene en cada móvil) y la galería de
  arriba. Las saca `PhoneShotsTest`; con `-Pscreen=w360dp-h640dp`, a otro tamaño.
- `renderer.draw` ya tiene medida en la JVM (`RenderCostTest`). Con la Gran Estación y los Picos,
  graba un frame en unos 320 µs y lo pinta en la CPU en unos 6,2 ms; `sim.step` tarda 25 µs. El
  renderer no crea objetos en cada frame. Los iconos de los edificios sí, unos 65 bytes cada uno:
  los crea el `VectorPainter` de Compose.
- Lo más importante que se ha visto:
  - En las pistas negras no se ven los esquiadores: punto azul marino sobre negro, 1,3:1.
  - La cinta construida se ve menos que un remonte sin construir.
  - El teleférico es del mismo rojo que las pistas rojas.
  - A 360 dp, las sillas de 4 y 6 plazas parecen una escalera.
  - La montaña es muy pálida: nieve sobre cielo, 1,13:1.
  - A 360 × 640, el rótulo de la Zona media sale cortado y medio tapado por el aviso de cuello de
    botella.

**Parada para elegir.** Dos o tres opciones por área, hechas con el renderer de verdad en una copia
aparte (su código no está en la rama), con su coste medido y su riesgo: el apartado 4 de
[docs/visual2.md](docs/visual2.md) y una imagen por área en `docs/img/visual2/parada/`. Lo
recomendado, todo junto, dibuja más barato que ahora: −11 % grabado y −15 % pintado.

Elegido: pistas B, remontes A, esquiadores B, montaña B, plaza B y vida A. Después de la fase 5,
las pistas volvieron a ser como antes (al final de este apartado).

**Fase 1, pistas (B).** *(Deshecha después de la fase 5: ver «Las pistas, como antes», más abajo.)*
Cada pista es una cinta con un borde de su color por dentro, el interior de
nieve con la mitad de su color y el borde blanco fino por fuera. Los esquiadores se ven en todas:
sobre la negra, el punto pasa de 1,3:1 a 3,9:1. Las tres cintas de cada pista se guardan hechas y
solo se rehacen si se mueve la cámara o cambia la pista, así que la montaña se dibuja más barata:
296 → 237 µs grabado (−20 %) y 5,9 → 5,0 ms pintado (−17 %). Test nuevo en `SlopeLookTest`: el
contraste de los puntos y del borde sobre el interior de cada pista. De paso, `serviceCenter` ya no
crea un objeto en cada frame. Antes y después:
[docs/img/visual2/fases/1_pistas.png](docs/img/visual2/fases/1_pistas.png).

**Fase 2, remontes (A).** La cinta transportadora es gris medio y se ve construida (2,9:1 sobre la
nieve, antes 1,5:1). Las sillas, más finas y más claras que el cable, ya no parecen una escalera y
dejan ver a sus pasajeros. El teleférico es blanco con una franja roja abajo: ya no se confunde con
las pistas rojas. Las torres se ven más. Nada cambia de sitio. Test nuevo en `LiftLookTest`: el
contraste de la cinta y de las sillas. Con las pistas, 357 → 242 µs grabado y 6,6 → 5,2 ms pintado.
Antes y después: [docs/img/visual2/fases/2_remontes.png](docs/img/visual2/fases/2_remontes.png).

**Fase 3, esquiadores (B).** Cada punto lleva un aro blanco fino y se ve sobre cualquier fondo: las
negras, las sillas y la gente de la plaza. El naranja y el rojo de la cola se leen igual. Las eses
van según la dificultad: anchas y lentas en las verdes, cortas en las negras, cada uno con su ritmo
y siempre dentro de la cinta. Test nuevo en `SkierSimTest`: las eses no salen de la cinta en
ninguna dificultad y son más cortas cuanto más difícil es la pista. Los puntos normales se dibujan
con dos pinturas ya preparadas, así que el aro cuesta poco: con todo lo anterior, 310 → 262 µs
grabado y 6,3 → 5,8 ms pintado. Antes y después:
[docs/img/visual2/fases/3_esquiadores.png](docs/img/visual2/fases/3_esquiadores.png).

**Fase 4, montaña (B), plaza (B) y vida (A).** El cielo va de azul arriba a casi blanco abajo, en
franjas, con una cordillera lejana muy pálida. La montaña se separa del cielo (1,40:1, antes
1,13:1) y los pinos llevan nieve. La plaza tiene un borde de nieve y los edificios, una sombra
corta. El cartel de la zona siguiente ya no sale cortado ni tapado por el aviso de cuello de
botella. Al comprar o mejorar un remonte o una pista, destella en naranja 0,8 s. Tests nuevos:
`SceneryLookTest`, `ZoneLabelTest` y `FlashesTest`. Grabar sigue más barato que antes
(300 → 256 µs); pintar, un 5 % más caro (5,9 → 6,2 ms), por el cielo y la cordillera. Antes y
después:
[docs/img/visual2/fases/4_montana_plaza_vida.png](docs/img/visual2/fases/4_montana_plaza_vida.png).

**Fase 5, repaso final.** Repasadas a 360 dp, a tamaño de móvil, las 12 situaciones de la montaña y
la galería, también con la letra al 200 %: todo se lee y nada se pisa, así que el código no cambia.
Arriba, el cielo de la montaña es algo más azul que la barra de la pantalla. Se queda así: esa
franja es la que separa las cimas del cielo. Las capturas de después están en
`docs/img/visual2/despues/`. Las de antes se han vuelto a guardar con el mismo método, que respeta
las franjas del cielo. La galería de arriba se ha rehecho con el aspecto nuevo. Con todo, la
montaña graba un frame un 17 % más barato que antes (324 → 268 µs) y lo pinta en casi lo mismo:
6,3 → 6,1 ms en esta tanda, y un 5 % más caro en la de la fase 4. 322 tests, ninguno falla.

**Las pistas, como antes.** Después de la fase 5, las pistas vuelven a ser como antes de la fase 1:
una cinta de su color, casi opaca, con el borde blanco fino. Lo demás se queda. Los esquiadores se
siguen viendo en las negras por su aro blanco (fase 3): 11,4:1 sobre la cinta negra, donde el
punto solo tiene 1,25:1. Las cintas se siguen guardando hechas, y el borde blanco ya no es un trazo
sino un relleno ya hecho (lo que queda entre la cinta algo más ancha y la algo más estrecha). Se ve
igual que antes y no encarece el dibujo: respecto a la versión de antes, 308 → 231 µs grabado y
5,97 → 5,99 ms pintado. En `SlopeLookTest`, el test de la fase 1 deja paso a otro: en cada pista,
el punto o su aro tienen al menos 3:1 sobre la cinta. Las capturas de después y la galería de
arriba están rehechas con las pistas de antes.

## Mejora visual 3

Tercera ronda: que la estación parezca una ilustración pintada, con luz cálida, sombras frías,
degradados suaves y una paleta corta, sin cambiar el juego. Va por fases, cada una en su commit; el
detalle está en [docs/visual3.md](docs/visual3.md).

**Antes y después, a 360 × 640.** A la izquierda, antes de la fase 1; a la derecha, como está
ahora. Cada fila es la misma partida. Todas las capturas, a 360 × 640 y a 392 × 850, están con el
mismo nombre en `docs/img/visual3/antes/` y `docs/img/visual3/despues/`.

<table>
  <tr><th>Antes</th><th>Después</th></tr>
  <tr>
    <td><img src="docs/img/visual3/antes/360x640/01_inicio.png" width="360" alt="Antes, primera partida a 360 dp: el cielo, la montaña y la plaza, del mismo gris azulado claro; la nieve, blanco puro, y la Taquilla, naranja"></td>
    <td><img src="docs/img/visual3/despues/360x640/01_inicio.png" width="360" alt="Después, primera partida a 360 dp: rayos de sol arriba a la izquierda; la ladera al sol en crema con pinceladas que siguen la pendiente; la sombra lavanda con el borde coral; la plaza cálida y la Taquilla dorada"></td>
  </tr>
  <tr>
    <td><img src="docs/img/visual3/antes/360x640/02_cola.png" width="360" alt="Antes, con cola en el remonte: los puntos de la cola, naranja y rojo, junto a una Taquilla del mismo naranja"></td>
    <td><img src="docs/img/visual3/despues/360x640/02_cola.png" width="360" alt="Después, con cola en el remonte: la cola sigue naranja y roja, y en la montaña es lo único de esos colores; la Taquilla, dorada, con el anillo dorado del primer toque"></td>
  </tr>
  <tr>
    <td><img src="docs/img/visual3/antes/360x640/04_cumbre.png" width="360" alt="Antes, la primera estación entera a 360 dp: la montaña blanca sobre un cielo gris azulado y montañas del fondo grises"></td>
    <td><img src="docs/img/visual3/despues/360x640/04_cumbre.png" width="360" alt="Después, la primera estación entera: la ladera al sol, crema y melocotón, y la sombra lavanda; las montañas del fondo, más azules y suaves; pinos a dos tonos y edificios con su lado en sombra"></td>
  </tr>
  <tr>
    <td><img src="docs/img/visual3/antes/360x640/08_gran_picos.png" width="360" alt="Antes, la Gran Estación con los Picos a 360 dp: todo en blanco y gris azulado, con pistas y remontes de colores lisos"></td>
    <td><img src="docs/img/visual3/despues/360x640/08_gran_picos.png" width="360" alt="Después, la Gran Estación con los Picos: la luz dorada de la tarde en la ladera y la sombra lavanda; cada pista con su sombra en la nieve; cables con un brillo y cabinas con su lado en sombra; los esquiadores se ven en todas las pistas"></td>
  </tr>
  <tr>
    <td><img src="docs/img/visual3/antes/360x640/galeria/nevada.png" width="240" alt="Antes, la pantalla entera durante una nevada: el fondo azul pálido, la montaña gris azulada y copos blancos"></td>
    <td><img src="docs/img/visual3/despues/360x640/galeria/nevada.png" width="240" alt="Después, la pantalla entera durante una nevada: el fondo crema, las tarjetas en blanco cálido, la montaña bajo un velo azul violeta y copos blanco cálido con el borde lavanda"></td>
  </tr>
</table>

- **Primera partida:** hay luz. El sol está arriba a la izquierda: lo iluminado es cálido (crema,
  melocotón, dorado) y la sombra, fría (lavanda), con un borde coral entre las dos y pinceladas
  suaves que siguen la ladera. La Taquilla es dorada.
- **Con cola:** el naranja y el rojo son solo de la cola. Lo que se toca en la montaña (la
  Taquilla, su anillo y el cartel de una zona que ya se puede pagar) es dorado.
- **La primera estación entera:** lo lejano, más azul y con el borde deshecho; lo cercano,
  marcado. Los pinos tienen dos tonos y los edificios, su lado en sombra y nieve encima.
- **La Gran Estación con los Picos:** cada pista deja su sombra en la nieve; los cables tienen un
  brillo del lado del sol y las cabinas, su lado en sombra. Los esquiadores se siguen viendo en
  todas las pistas, también en las negras.
- **La nevada y la interfaz:** la pantalla entera pasa al blanco cálido de la tarde, como la
  montaña.

**Fase 0, diagnóstico.** Sin tocar la app:

- **Capturas de antes**, a 360 × 640 y a 392 × 850, en `docs/img/visual3/antes/`. Son el aspecto
  de ahora: las mismas que las de después de la mejora visual 2.
- **Hoja de paleta:** cada tono de ahora por su uso, junto a los de las tres direcciones, con su
  contraste: [docs/img/visual3/paleta.png](docs/img/visual3/paleta.png).
- **Coste de partida**, con `RenderCostTest` en la Gran Estación con los Picos: 175 µs grabado y
  4,95 ms pintado por frame. El fondo fijo (cielo, montañas, pinos y plaza) es el 17 % del pintado.
- **Lo más importante que se ha visto:**
  - No hay luz: del cielo a la plaza, todo es del mismo gris azulado claro, y la nieve, blanco puro.
  - El naranja de la cola es el de la Taquilla, y su rojo es casi el de las pistas rojas y el de la
    franja del teleférico (ΔE 0,03).
  - El icono blanco de la Taquilla tiene 2,4:1 (un icono pide 3:1).
  - En la CPU, los degradados son caros: pintados en cada frame, el frame pasa de 5,3 a 21–22 ms.
    El fondo fijo hay que pintarlo una vez en un bitmap.

**Parada para elegir.** Tres direcciones completas, hechas con el renderer de verdad en una copia
aparte (su código no está en la rama): A · Tarde dorada, B · Mañana fría y C · Pastel. Cada una
tiene su imagen en `docs/img/visual3/parada/`, su coste medido y su riesgo: apartado 5 de
[docs/visual3.md](docs/visual3.md). Recomiendo A, con la textura de pincel y la interfaz, y con el
fondo fijo en un bitmap. Con la cámara quieta, el frame cuesta un 21 % menos que ahora. Mientras
la cámara se mueve (unos segundos al abrir una zona o al llegar a una estación), el fondo se pinta
en directo y, en esta medida, cuesta 4 veces más: está entre lo que falta decidir.

**Lo elegido:** la dirección A, llevada más lejos que el color: la luz (el borde coral entre luz y
sombra, la luz de borde, resplandores y destellos), los bordes suaves en lo lejano, pinceladas que
siguen la ladera y más volumen en lo pequeño. Con la interfaz, la Taquilla dorada y la textura de
pincel; mientras se mueve la cámara, en directo.

**Fase 1, paleta.** `Palette.kt` con los tonos de la dirección A por su uso, ya en la montaña en
colores lisos. La Taquilla pasa a dorada con el icono en tinta (8,2:1); en la montaña, el dorado es
lo que se toca (el anillo del primer toque y el cartel de una zona que ya se puede pagar) y el
naranja y el rojo son solo de la cola. Test nuevo, `PaletteTest`: nada a ΔE 0,09 o menos de los
colores de la cola, la luz cálida y la sombra fría sin grises neutros, las dificultades distintas
entre sí y los iconos legibles. `SlopeLookTest` mira el punto y su aro sobre seis fondos.

**Fase 2, cielo, luz y montañas** (`Backdrop.kt` y `Brushwork.kt`):

- **Lo que se ve:** el cielo en degradado con el sol; lo lejano, más azul y con el borde deshecho;
  la nieve al sol en degradado y la sombra lavanda; el borde coral entre las dos; la luz de borde
  dorada; destellos; una textura de pincel suave; y pinceladas que siguen la ladera.
- **Cómo se dibuja:** todo se pinta una vez en un cuadro (un bitmap) y en cada frame solo se dibuja
  el cuadro. Mientras se mueve la cámara, en vez de pintarlo en directo (lo elegido, que costaba 8
  veces más), se funden dos cuadros pintados al empezar. Se ve igual y no hay salto al parar.
- **Coste:** con la cámara quieta, lo mismo que en la fase 1: 163–179 µs grabado y 4,7 ms
  pintado por frame (en la fase 1, 160–192 µs y 4,8–5,5 ms). Con la cámara en marcha, el frame
  típico se graba en 0,5 ms (0,4–0,5 en la fase 1), pero los dos o tres primeros pintan un cuadro
  cada uno: unos 27 ms en la CPU. El detalle, en el apartado 8 de [docs/visual3.md](docs/visual3.md).
- **Tests nuevos:** `BackdropTest` (el cuadro es igual que en directo, cuándo se pinta, el margen que
  se desvanece y que no se vea el borde de ningún cuadro), `CameraTest` (la cámara se para justo
  donde el fondo pintó su cuadro) y `BrushworkTest`.
- **Antes y después:** [docs/img/visual3/fases/2_cielo_luz_montanas.png](docs/img/visual3/fases/2_cielo_luz_montanas.png).

**Fase 3, lo pequeño** (pinos, plaza, edificios y remontes):

- **Lo que se ve:** pinos a dos tonos, con luz de borde y su sombra en la nieve; la plaza más cálida
  del lado del sol; edificios con su lado en sombra, el borde al sol, nieve en el tejado y la luz
  cálida de sus ventanas en la nieve (la de la Taquilla, dorada); un brillo en los cables, y las
  cabinas con su lado en sombra. Nada cambia de sitio ni de tamaño.
- **Coste:** con la cámara quieta, el grabado igual que en la fase 2 (180–186 µs) y el pintado en
  la CPU, un 16 % más (5,6 ms frente a 4,8): los degradados de la luz de las ventanas y de la
  plaza. Un 13 % más que al empezar la mejora visual 3, estimado encadenando tandas; medido de una
  vez, salió más (ver la fase 6). Los pinos van en el cuadro del fondo.
- **Tests nuevos:** el volumen y los iconos sobre el lado en sombra (`PaletteTest`), los pasajeros
  en la ventana en sombra (`LiftLookTest`), el icono bajo la nieve del tejado y la sombra dentro de
  la plaza (`BaseLookTest`) y la sombra de los pinos (`SceneryLookTest`).
- **Antes y después:** [docs/img/visual3/fases/3_pinos_plaza_edificios_remontes.png](docs/img/visual3/fases/3_pinos_plaza_edificios_remontes.png).

**Fase 4, lo que se juega y el tiempo** (pistas, nevada, nube y «+5 €»):

- **Lo que se ve:** cada pista con su sombra lavanda en la nieve, abajo a la derecha; la nevada,
  con el velo azul violeta y copos blanco cálido con el borde lavanda; la nube, crema, con el borde
  lavanda, la panza lavanda y la luz dorada arriba a la izquierda; y el «+5 €» de cada toque en la
  Taquilla, con un contorno blanco cálido. Los esquiadores y la cola no cambian.
- **Coste:** con la cámara quieta, el grabado igual que en la fase 3 y el pintado en la CPU, un
  1–4 % más (6,0–6,4 ms frente a 5,8–6,3, en la misma tanda): la sombra de las pistas, que se pinta
  sin antialias (con él, era un 15 % más). Unos 15–18 % más que al empezar la mejora visual 3,
  estimado encadenando tandas; medido de una vez, salió más (ver la fase 6).
- **Tests nuevos:** la sombra de las pistas, del lado contrario al sol, cerca y suave, y los
  esquiadores sobre cada pista con esa sombra y con el velo de la nevada (`SlopeLookTest`); la
  nube y los copos sobre todo lo que pueden tener detrás, la etiqueta de la nube y el «+5 €» sobre
  su contorno (`PaletteTest`). Y una captura nueva, `montana_13_toque_taquilla.png`
  (`PhoneShotsTest`).
- **Antes y después:** [docs/img/visual3/fases/4_pistas_nevada_nube.png](docs/img/visual3/fases/4_pistas_nevada_nube.png).

**Fase 5, la interfaz:**

- **Lo que se ve:** el fondo crema y, en blanco cálido, las tarjetas, las hojas, los diálogos, los
  avisos y el panel de compras; los grises, mezclados con el rosado del paseo de la plaza; el
  naranja de los botones, algo más suave, y el del texto, algo más oscuro, para que llegue a 4,5:1
  también sobre el naranja suave (el ×2 y el turbo se quedaban en 4,2:1). El texto del principio
  dice «Toca la taquilla dorada…».
- **Coste:** el renderer no cambia, así que la montaña cuesta lo mismo que en la fase 4. La
  interfaz dibuja lo mismo, con otros colores.
- **Tests nuevos:** `ThemeTest` (el texto del tema y el de color, en AA sobre las tarjetas, sus
  grises, el fondo y el naranja suave; la interfaz, cálida; el texto del principio, con «dorada»).
- **Antes y después:** [docs/img/visual3/fases/5_interfaz.png](docs/img/visual3/fases/5_interfaz.png).

**Fase 6, repaso final:**

- **Repaso a 360 dp:** las 12 situaciones de la montaña, la galería (las hojas, los diálogos, los
  avisos, la tienda, la nevada y el turbo) y la letra al 200 %. Todo se lee y nada nuevo se pisa.
  Lo único que se ha visto ya estaba antes: en los Picos, la leyenda «= 5 M esquiadores» tapa en
  parte la insignia «+11» de un remonte de arriba. No se tocó en esta fase, porque es cambiar un
  sitio; está arreglado justo después (abajo).
- **Capturas de después**, en `docs/img/visual3/despues/`, con los mismos nombres que las de antes,
  y la tabla de arriba.
- **Coste final:** medido de una vez frente al principio, las fases 3 y 4 costaban más de lo
  estimado: el pintado en la CPU, un 29 % más de media, y el grabado, un 38 % (encadenando tandas
  salía un 15–18 %). Lo que más pesaba era la plaza, pintada en directo en cada frame con dos
  degradados a todo lo ancho. Ahora, con la cámara quieta, la plaza va en el cuadro del fondo
  (mientras se mueve la cámara, sigue en directo) y se ve igual. Con eso, el frame cuesta lo mismo
  que al principio, o algo menos: 5,14–5,30 ms pintado y 170–204 µs grabado, frente a
  5,18–5,46 ms y 200–246 µs, en la misma tanda. Mientras se mueve la cámara, como en las fases 3 a
  5.
- **Test nuevo:** con la cámara quieta, cada frame es solo su cuadro, con la plaza dentro
  (`BackdropTest`).
- **Antes y después:** [docs/img/visual3/fases/6_antes_despues.png](docs/img/visual3/fases/6_antes_despues.png).
  El detalle, en el apartado 12 de [docs/visual3.md](docs/visual3.md).

**Después: la leyenda ya no tapa insignias.** En los Picos, a 360 dp, la insignia «+11» de un
remonte de arriba quedaba en parte bajo la leyenda de los puntos.

- **Lo que cambia:** una insignia que la leyenda taparía pasa al otro lado de su remonte, como ya
  hacía cuando no cabía en la pantalla. Si la leyenda la tapa en los dos lados, va justo a su
  derecha, a la misma altura (más abajo la taparía el cartel de la zona, que también baja por la
  leyenda). En las capturas solo cambian los Picos a 360 dp: la «+11», al otro lado y entera.
- **Test nuevo en `ZoneLabelTest`:** con el texto de verdad de la leyenda, en las situaciones de
  las capturas, en un móvil pequeño y en uno grande, a dos densidades y con y sin aviso de cuello
  de botella, la leyenda no tapa ninguna insignia; y ninguna insignia tapa cables, colas ni
  señales, como pide `LiftLookTest`. Con el código de antes, falla en 8 casos.
- **Coste:** el mismo. Medido con `RenderCostTest` en el mismo proceso, alternando el código de
  antes y el de ahora: de media, un 4 % más grabado y un 3 % más pintado, y en las dos últimas
  vueltas, igual; es el ruido de la máquina. Nada nuevo en cada frame.
- **Antes y después:** [docs/img/visual3/leyenda_insignia.png](docs/img/visual3/leyenda_insignia.png).
  El detalle, en el apartado 13 de [docs/visual3.md](docs/visual3.md).

**Después: tope de letra en la montaña.** Con la letra del sistema al 200 %, la leyenda de los
puntos salía al doble y, a 360 dp, tapaba la punta de una pista roja y cabinas de un telesilla, y
rozaba el icono del restaurante.

- **Lo que cambia:** los textos de la montaña (la leyenda, el cartel de la zona siguiente, las
  insignias «+k» y el «+5 €») llegan como mucho a 1,15×, como el HUD. `MountainView` los mide con
  `rememberCappedTextMeasurer`, lo mismo que `CappedFontScale` para lo que se dibuja en un lienzo.
  El renderer no cambia. En las capturas solo cambian las de la letra al 130 y al 200 %.
- **Tests:** `MountainFontTest`, nuevo: con la letra del sistema al 130 y al 200 %, la montaña se
  ve igual que al 115 %. Con el código de antes, al 130 % cambian 9831 píxeles. `ZoneLabelTest`
  mira también la letra de la montaña en su tope.
- **Coste:** el mismo. Lo que se dibuja en cada frame no cambia.
- **Antes y después:** [docs/img/visual3/letra_montana.png](docs/img/visual3/letra_montana.png).
  El detalle, en el apartado 14 de [docs/visual3.md](docs/visual3.md).

**Después: ni el aviso ni el cartel tapan insignias.** A 360 dp, el aviso de cuello de botella
tapaba más de media insignia «+1» en la Cumbre y dos «+7» en el Glaciar (una entera y otra casi), y
rozaba la «+11» de los Picos. Sin aviso, el cartel de la zona siguiente tapaba casi entera una «+7»
del Glaciar.

- **Lo que cambia:** las insignias se apartan del aviso y del cartel como ya se apartaban de la
  leyenda: pasan al otro lado de su remonte y, si las tapan en los dos lados, van justo encima o
  justo debajo, lo que quede más cerca de su sitio. Del aviso cuenta lo que se ve (una pastilla de
  32 dp de alto), no su zona de toque (48 dp). El cartel se coloca antes de las insignias y se
  sigue dibujando encima. En las capturas solo cambian la Cumbre, el Glaciar y los Picos a 360 dp.
- **Test:** en `ZoneLabelTest`, el de las insignias mira también el aviso tal y como se ve y el
  cartel: ni la leyenda, ni el aviso, ni el cartel tapan ninguna insignia, y las insignias no tapan
  cables, colas ni señales. Con el código de antes, falla en 42 casos, todos a 360 dp: 30 del aviso
  y 12 del cartel.
- **Coste:** el mismo. Con `RenderCostTest`, alternando el código de antes y el de ahora, el frame
  típico se graba igual (de un 5 % menos a un 5 % más) y el pintado sale de un 3 a un 7 % más,
  aunque se dibuja lo mismo: es ruido. Nada nuevo en cada frame (64 bytes en el frame típico, como
  antes).
- **Antes y después:** [docs/img/visual3/aviso_insignia.png](docs/img/visual3/aviso_insignia.png).
  El detalle, en el apartado 15 de [docs/visual3.md](docs/visual3.md).

**Después: plegar el panel sin tirones.** Al plegar o desplegar el panel de compras, la montaña iba
a tirones: el lienzo cambia de alto en cada frame de la animación, y en cada uno se pintaba el
fondo entero (32–70 ms por frame en la JVM, todos los frames de la animación).

- **Lo que cambia:** mientras cambia el alto, como mientras se mueve la cámara, el cielo, la luz y
  la plaza van en directo, y la montaña sale de un cuadro aparte con la montaña de los dos altos del
  panel. Se pinta una vez, en el primer frame, y sirve también para volver. Al acabar, el cuadro
  entero se hace con esa montaña ya pintada, y se guarda también el del otro alto. Así, la primera
  vez después de mover la cámara se pintan dos cuadros (uno al empezar y otro al acabar), y después,
  ninguno. La pantalla le dice al fondo cuánto cambia el alto (`panelRoom`).
- **Coste:** mientras cambia el alto, cada frame se graba en 0,1–2,5 ms (antes, 32–70 ms). La
  primera vez, el primer frame y uno al acabar tardan 30–90 ms, y las siguientes, ninguno. Con el
  panel quieto, lo mismo que antes: con `RenderCostTest`, alternando el código de antes y el de
  ahora en siete vueltas, en mediana el grabado sale un 4 % más y el pintado un 1 % menos (de un
  27 % menos a un 48 % más vuelta a vuelta: es ruido). Se guardan hasta tres cuadros en vez de
  uno (unos 21 MB en un móvil de 1080 px de ancho; mientras se mueve la cámara ya eran unos 20).
- **Tests:** en `BackdropTest`, plegar, desplegar y volver a plegar solo pinta dos cuadros, la
  primera vez, y se ve igual que en directo, también en una pantalla baja donde cambia la escala.
  Con el código de antes, fallan los dos en el primer frame. En `GameScreenTest`, al plegar el
  panel la montaña gana justo lo que espera el fondo.
- **Limitación:** en una pantalla baja (360 × 640) y en las zonas de arriba, la cámara se acerca al
  plegar el panel; mientras dura la animación, los pinos y las pinceladas se ven algo más grandes.
  El detalle, en el apartado 16 de [docs/visual3.md](docs/visual3.md).

## Esquiadores por todas las pistas

En las pistas de arriba se veía poca gente. No era una prioridad: al llegar al pie de un remonte
de la montaña, cada punto elegía al azar entre bajar por una de las pistas de allí o seguir
subiendo, y cada opción contaba según su capacidad, la de cada pista y la del remonte. Pero al
mejorarlos, la capacidad de un remonte y la de una pista crecen de forma muy distinta, y la balanza
se iba a un lado. Con todo mejorado, las pistas del medio pesaban mucho más que el remonte de
arriba y casi nadie seguía subiendo. Y al revés: en los Picos, el remonte del Pico Norte y el
teleférico pesaban tanto que casi nadie bajaba por las pistas que salen de su pie. La economía no
cambia: los puntos solo enseñan lo que pasa en ella.

- **Lo que cambia:** en la montaña, cada remonte cuenta con la capacidad de las pistas a las que
  lleva: las de su punta y, si desde allí sigue otro remonte, también las de más arriba (`reach`
  en `SkierSim`). Así se comparan pistas con pistas. En la plaza no cambia nada: allí solo hay
  remontes, se eligen por su capacidad y las colas siguen siendo las de la economía. Un remonte
  cuyas pistas aún no están abiertas no lleva a nadie.
- **Antes y ahora**, con 5 min de simulación. Cada cifra es la parte de las bajadas que tiene una
  pista frente a la que le toca por su capacidad (1 = justo lo suyo):

  | Pistas de arriba | Antes | Ahora |
  |---|---|---|
  | Primera estación, todo al máximo: las 4 de la Cumbre | 0,18–0,32 | 2,0–3,1 |
  | Gran Estación, todo al máximo: las 10 del Glaciar y los Picos | 0,00–0,24 | 0,43–2,9 |
  | Los Picos de la partida del bot: morrena, norte y corredor | 0,15–0,44 | 0,95–1,6 |

  Con todo al máximo, las que menos tienen ahora son las verdes de abajo (0,35–0,41; antes,
  0,47–0,50): sube más gente.
- **Test nuevo en `SkierSimTest`:** con todo al máximo, en las dos estaciones, cada pista abierta
  tiene al menos un cuarto de lo que le toca; en los Picos, morrena, norte y corredor, al menos la
  mitad. Con el código de antes, falla: a la pista de la Cumbre le llega 0,18 de lo suyo.
- **Capturas:** en las de después de la mejora visual 3 (`docs/img/visual3/despues/`) cambian las de
  las zonas de arriba: la Cumbre, el Glaciar, los Picos, el teleférico y, en la galería, la Cumbre,
  la Gran Estación, la letra al 200 % y, a 392 dp, el mensaje de la Cumbre. Los puntos van por
  otras pistas.
- **Coste:** el mismo. Lo que lleva cada remonte se suma en cada frame con lo comprado, sin crear
  nada: unas pocas sumas por remonte.

## La versión R8 no abría

La primera APK optimizada (la de publicación, que pasa por R8) se cerraba nada más abrirla; la de
depuración, no. No era el juego, sino WorkManager, que llega con el SDK de anuncios:
play-services-ads 25.5.0 pide WorkManager 2.7.0, y este, Room 2.2.5. Al arrancar la app, WorkManager
abre su base de datos, y Room crea su clase (`WorkDatabase_Impl`) por su nombre, con reflexión,
llamando al constructor vacío. La regla de R8 que trae Room 2.2.5,
`-keep class * extends androidx.room.RoomDatabase`, no pide ese constructor. Con el modo completo de
R8, el de AGP desde la versión 8, una regla así ya no lo guarda, y R8 lo quitaba. Sin él, la app
fallaba antes de enseñar nada («Failed to create an instance of androidx.work.impl.WorkDatabase»).

- **Arreglo:** dos reglas en `app/proguard-rules.pro` guardan el constructor vacío de la base de
  datos y el de los `InputMerger` de WorkManager, que también se crean por su nombre, en cada trabajo
  en segundo plano. Sin ellos, esos trabajos fallaban, aunque sin cerrar la app. El SDK de anuncios
  tiene dos: `OfflinePingSender` y `OfflineNotificationPoster`.
- **Test:** `checkReleaseR8`, en `app/build.gradle.kts`, corre al empaquetar la versión de
  publicación. Lee `seeds.txt`, la lista de lo que R8 guarda por las reglas, y falla si una de esas
  tres clases está sin su constructor vacío. Con las reglas de antes falla y nombra las tres.
- **Cómo se encontró:** sin móvil ni emulador, leyendo el APK. En su `classes.dex`,
  `WorkDatabase_Impl` no tenía constructor ni campos, y sus métodos devolvían `null`. El informe de
  R8 (`usage.txt`) confirmaba que había quitado el constructor. Los tests no lo veían: no pasan por
  R8, y Robolectric no arranca los `ContentProvider` del manifiesto, que es donde arranca
  WorkManager.
- **Comprobado en el APK nuevo:** la base de datos tiene su constructor y su código entero, y los
  `InputMerger` también. Todas las referencias a métodos y campos del dex existen. Las clases que
  se crean por su nombre (las del manifiesto, los inicializadores de `androidx.startup` y los
  trabajos de WorkManager) tienen su constructor. El dex crece unos 50 KB: es la parte de
  WorkManager que R8 había quitado. Falta abrirla en un móvil (ver
  [Limitaciones conocidas](#limitaciones-conocidas)).

## Panel de compras igual en las cinco pestañas

El panel de abajo (Afluencia · Remontes · Pistas · Servicios · Mejoras) tiene un alto fijo y no
mueve la montaña, pero por dentro las cosas saltaban al cambiar de pestaña, y cada pestaña contaba
lo suyo a su manera. El objetivo: que nada se mueva al cambiar de pestaña o de ×1/×10/Máx, que
todas las tarjetas sigan el mismo patrón y que el panel se vea más cuidado, sin tocar la economía.
Va por fases, cada una en su commit.

**Fase 0, diagnóstico.** Sin tocar la app, con la partida de la captura de Mejoras (zona media,
95 K €). Las capturas de antes, con las cinco pestañas lado a lado, están en `docs/img/panel/antes/`:
a 360 × 640, a 392 × 850 y, a 392, con la letra al 130 % y al 200 %.

<img src="docs/img/panel/antes/panel_360x640.png" width="100%" alt="Antes, a 360 dp: las cinco pestañas del panel lado a lado. En Remontes y en Mejoras no hay selector ×1/×10/Máx y la lista empieza más arriba; en Remontes el título ocupa dos líneas y «Nv. 3» queda flotando a su lado; en Servicios la frase de la tarjeta ocupa dos líneas; las tarjetas de Mejoras son más bajas">

Medidas en dp, con ×1. Con ×10 y con Máx salen las mismas:

| Pestaña | Cabecera | y del resumen | y de la lista | Alto de las tarjetas | y del 1.er botón |
|---|---|---|---|---|---|
| **392 × 850** | | | | | |
| Afluencia | 57 | 617 | 651 | 94 | 674 |
| Remontes | 25 | 601 | 619 | 94,5 | 642,5 |
| Pistas | 57 | 617 | 651 | 94,5 | 674,5 |
| Servicios | 57 | 617 | 651 | 94 | 674 |
| Mejoras | 25 | 601 | 619 | 78 | 634 |
| **360 × 640** | | | | | |
| Afluencia | 57 | 470 | 504 | 94 | 527 |
| Remontes | 25 | 454 | 472 | 114,5 | 505,5 |
| Pistas | 57 | 470 | 504 | 94,5 | 527,5 |
| Servicios | 57 | 470 | 504 | 110 | 535 |
| Mejoras | 25 | 454 | 472 | 78 | 487 |

- **La cabecera:** mide 57 dp con el selector ×1/×10/Máx (Afluencia, Pistas y Servicios) y 25 sin
  él (Remontes y Mejoras). Al cambiar de pestaña, la lista salta 32 dp y el resumen, 16. Con la
  letra al 130 %, 29,5 dp.
- **Las tarjetas:** 94 dp en casi todas, pero 78 en Mejoras, que no llevan insignia ni nota. A
  360 dp, 114,5 en Remontes, porque «Debutantes · Telesilla 2» ocupa dos líneas y «Nv. 3» queda
  flotando a su lado, y 110 en Servicios, porque la frase ocupa dos. El botón va centrado en la
  tarjeta y sube o baja con ella: de una pestaña a otra, el primero llega a moverse 40,5 dp a
  392 dp y 48 a 360.
- **La nota gris dice algo distinto en cada pestaña:** un hito («×2 al llegar a 50»), el remonte
  siguiente («→ Telesilla 4»), la dificultad («Verde»), una frase («Chocolate caliente entre
  bajadas.») o nada. Y el resumen tiene cuatro formas: «Demanda 1,2 K esq/min»,
  «Capacidad 675 esq/min», «Gasto 26,3 €/esquiador» y «Mejoras compradas: 3 de 27».
- **Los iconos:** azules en Afluencia, gris oscuro en Remontes (parece apagado), del color de la
  dificultad en Pistas y del mismo marrón en Servicios y en Mejoras. Los textos de lista vacía
  tampoco tienen el mismo margen (20 × 12 dp en Afluencia, 16 en Mejoras).
- **Lo que ya no se mueve:** el botón, siempre en la misma x y con 96 dp de ancho, también con
  ×10, con Máx y con precios largos («Comprar ×39», «6,9 mil B €»). Pasar de ×1 a ×10 o a Máx no
  cambia el alto de ninguna tarjeta. La letra de las pestañas tampoco cambia al elegirlas: a 360 dp
  con la letra al 130 %, «Remontes» mide 61 dp y 62 en negrita, y la pestaña tiene 62,4.
- **La lista vuelve arriba** al volver a una pestaña: cada pestaña la crea de nuevo.
- **El fondo gris** de las pestañas ya tocadas que salía en las primeras capturas es cosa del
  test: solo aparece con su toque instantáneo, que baja y sube el dedo en el mismo momento. Con un
  toque de 80 ms, como uno de verdad, o con la acción de accesibilidad, no sale. Las capturas de
  esta sección cambian de pestaña con la acción de accesibilidad.
- **Con la letra al 130 %, a 360 dp,** las etiquetas de las pestañas llenan todo su ancho y se
  tocan: «AfluenciaRemontes» se lee como una sola palabra.

**Parada: opciones con la app de verdad.** Montadas a la vez en el código solo para sacar las
capturas, en `docs/img/panel/parada/`:

- **Cabecera** (`cabecera_360x640.png`). A: una fila fija de 48 dp en las cinco pestañas, con el
  selector solo donde se usa. B: un solo botón, «Comprar ×1», que pasa a ×10, a Máx y vuelta a ×1.
  C: el selector en las cinco, apagado en ×1 en Remontes y Mejoras. Con las tres, la cabecera
  mide 57 dp en todas las pestañas y la lista empieza en el mismo sitio. El resumen de Mejoras
  pasa a «Compradas 3 de 27», con la misma forma que los demás.
- **Tarjeta** (`tarjeta_360x640.png`, `tarjeta_392x850.png` y `tarjeta_360x640_letra130.png`).
  Las mismas cuatro líneas y la barra en todas: nombre con su insignia en la primera línea,
  efecto, «Ingresos ahora» y una nota gris. La línea que no tiene nada guarda su hueco. En
  Remontes, el título es solo el nombre («Debutantes Nv. 3») y el tipo pasa a la nota
  («Telesilla 2 → Telesilla 4»). T1: cada línea en una sola línea, así que todas las tarjetas
  miden igual (94 dp; 116 con la letra al 130 %), pero un texto largo se corta con «…». T2: alto
  mínimo de 94 dp, con el icono y el botón siempre a la misma altura desde arriba; el título y la
  nota pueden ocupar dos líneas y entonces la tarjeta crece. Con las dos, el primer botón está a
  la misma altura en las cinco pestañas.
- **Colores de los iconos**, en las capturas de las tarjetas: azul en Afluencia (como ahora),
  verde azulado en Remontes (`Palette.Tram`, contraste 4,8:1 con su fondo), el de la dificultad
  en Pistas (como ahora; el verde, 3,0:1), marrón en Servicios (como ahora) y morado en Mejoras
  (`Palette.Park`, 4,6:1).

## Sonido y música

El juego suena: música de fondo en bucle y efectos al tocar la Taquilla, al comprar y con los
avisos, con interruptores en Ajustes y sin cambiar la economía. Va por fases, cada una en su
commit. La propuesta y la ficha de cada sonido están en [docs/audio.md](docs/audio.md).

**Fase 0, propuesta (sin tocar la app).**

- **Cuántas veces pasa cada momento,** medido con el bot de ritmo en una partida entera (18 h de
  juego):
  - la Taquilla suena 120 veces por minuto (el bot toca 2 por segundo);
  - comprar, en 3 a 6 segundos de cada minuto;
  - mejorar un remonte, de 0,4 veces por minuto al principio a 2 de media;
  - la nevada, una vez cada 8–10 minutos;
  - los logros, sobre todo en la primera hora (11);
  - las zonas, una por hora más o menos.

  Así que la Taquilla y comprar tienen que ser lo más corto y suave, con tope por segundo.
- **El aviso de cuello de botella** llega a aparecer 6 veces en un minuto: mejor que no suene.
- **Cómo se monta,** sin librerías nuevas:
  - SoundPool para los efectos y MediaPlayer con Ogg Vorbis para la música, en un bucle hecho para
    empalmar sin corte;
  - una sola capa que decide qué suena y qué vibra;
  - foco de audio, pausa en segundo plano y durante los anuncios.
- **De dónde salen los sonidos:** la propuesta era generarlos con un script del repo (Python,
  numpy y ffmpeg), sin licencias de terceros. En la parada 2 fueron grabaciones CC0, y en la
  parada 3, música compuesta por script con instrumentos alpinos y efectos de esquí (ver debajo).
  - Desde este entorno se puede usar archive.org. opengameart.org pide en su robots.txt que los
    agentes de IA, Claude Code incluido, no entren, y freemusicarchive.org pide cuenta para bajar
    la pieza entera: desde la parada 4 no se usan.
  - Otras webs de sonidos (pixabay.com, por ejemplo) rechazan las descargas automáticas.
  - freesound.org pide cuenta, y sus condiciones prohíben bajar sonidos con robots.
- **Tamaño:** con las paletas del script, la APK crecería ~1,0–1,1 MB con ambiente y
  ~0,8–0,95 MB sin él (el tope es 1,5 MB). Las grabaciones de la parada 2 ocupan algo más: cabe
  una música larga o dos cortas.
- **Parada:** tres paletas para escuchar (caja de música y campanillas; madera y cuerda pulsada;
  teclas cálidas) y una demo de ambiente, todas generadas con el script y medidas con ffmpeg
  (`ebur128`):
  - la música a −23 LUFS;
  - los efectos de −24 a −16 LUFS según lo a menudo que suenan;
  - los picos por debajo de −6 dBTP.
- **Parada 2:** no gustó ninguna, así que ahora son grabaciones de opengameart.org con licencia
  CC0:
  - catorce músicas en dos muestras de 20 s por pista: una tranquila (guitarra, piano de
    invierno, vals, lofi, jazz suave…) y otra animada (bossa nova, banjo, taberna, marcha,
    electrónica…);
  - tres familias de efectos (monedas y cuerda pulsada; interfaz limpia y vibráfono; burbujas y
    steel drum);
  - y 20 s de viento.

  Cada una tiene su página y su licencia en [docs/audio.md](docs/audio.md), sin nombres de autor.
- **Parada 3:** tampoco convencieron; faltaba que sonara a esquí. En las webs abiertas no hay
  música alpina CC0 ni efectos de remontes, así que:
  - **tres músicas compuestas aquí, nota a nota, por script:** una polka con acordeón y tuba, un
    ländler (vals de montaña) con salterio y guitarra, y un pop de invierno con glockenspiel y
    cascabeles. Se renderizan con fluidsynth y un banco de sonidos con licencia MIT;
  - **efectos de esquí:** el «pi-pip» del torno del forfait en la Taquilla, la telecabina pasando
    por una torre al mejorar un remonte, cencerros de carrera en los logros y un cuerno alpino en
    las zonas;
  - **ambiente:** viento, cencerros a lo lejos y gente en la base, de grabaciones CC0 de estaciones
    del Pirineo (archive.org);
  - **una prueba «en juego»** de 45 s, con todo mezclado a su volumen.

  Dos músicas, los efectos y el ambiente ocupan unos 1,2 MB: caben en el tope de 1,5 MB.
- **Parada 4:** la parada 3 no gustó nada; tocaba volver a algo suave como las primeras. La
  búsqueda se detuvo sin usar nada de lo encontrado:
  - freemusicarchive.org solo deja oír 27 s sin cuenta;
  - el robots.txt de opengameart.org pide a Claude Code que no entre.

  Las opciones para seguir (elegir de oído y pasarme los archivos, componer por script con
  instrumentos sampleados, comprar un pack) están en [docs/audio.md](docs/audio.md).

  Después se escucharon ocho referencias de juegos conocidos, solo para orientarse (no se copia
  nada de ellas). Salieron tres direcciones, más pensadas para un juego incremental: piano tranquilo
  de invierno, nieve alegre con algo de jazz y calma de montaña. Hay tres muestras propias,
  compuestas por script, para escuchar: A piano de invierno, B plaza alegre y C cumbre en calma.

  La respuesta: «No tanto piano, más electrónica pop, pero de fondo». Hay otras tres muestras,
  sintetizadas por script con numpy: E1 calma electrónica, E2 pop suave y E3 pop alegre. La melodía
  va unos 5 LU por debajo de la mezcla, con bombo y bajo suaves y poco agudo. Detalles y medidas en
  [docs/audio.md](docs/audio.md), apartado 12.

  De esas gustó la 1, con un cambio: «para un juego, música de fondo; no tan electrónica, déjalo
  en pop». Hay tres versiones pop de la 1, con la misma composición y hechas como bucle de 1:25:
  1a pop acústico, 1b pop con guitarra eléctrica y 1c a medio camino (con los sintetizadores de la
  1 más bajos). Ver [docs/audio.md](docs/audio.md), apartado 13.
- **Parada 5:** gustó el estilo, con otra petición: «piensa en esquí, inspírate». Hay tres piezas
  pop de fondo, cada una pensada en un momento del día en la estación, sin nada alpino de feria:
  - **S1 Telesilla:** la 1 de antes, con cascabeles muy bajos, viento y un giro de esquís al pasar
    de una parte a otra;
  - **S2 Pista azul:** nueva; la melodía baja en cascada en la estrofa y sube despacio en el
    estribillo, con un giro de esquís por compás en las bajadas;
  - **S3 Après-ski:** nueva, con swing, palmas suaves y marimba.

  Los giros de esquís y el viento son ruido filtrado con numpy, y se pueden quitar si se confunden
  con los efectos del juego. Ver [docs/audio.md](docs/audio.md), apartado 14.
- **Parada 6:** eran «demasiado tranquilas»: se pidió más marcha, al estilo de una radio de música
  dance. Hay una versión dance de cada pieza, con sus mismas melodías:
  - **D1 Telesilla:** house melódico, 124 ppm;
  - **D2 Pista azul:** dance de radio, 128 ppm, con subida y parte fuerte;
  - **D3 Après-ski:** disco house, 122 ppm.

  Las tres llevan bombo en cada pulso, también audible en el móvil, y bajo y acordes que respiran
  con el bombo. Ver [docs/audio.md](docs/audio.md), apartado 15.
- **Parada 6b:** gustó la D1, con «menos marcha» y un «bucle algo más plano». Hay dos versiones:
  D1a, un poco menos (118 ppm), y D1b, bastante menos (110 ppm). Ya no hay subidas, redobles,
  golpes ni platos: cada parte solo añade o quita una capa, y la entrada lleva una campana suave.
  Ver [docs/audio.md](docs/audio.md), apartado 16.
- **Parada 6c:** gustó la D1a, pero «algo más grave». Hay dos versiones: D1a-1, con la melodía una
  octava más grave, y D1a-2, con toda la canción una tercera más grave (Do mayor). Ver
  [docs/audio.md](docs/audio.md), apartado 17.
- **Elegida la D1a-2,** en un bucle cuyo final empalma con el principio sin que se note.
- **Fase 1, el motor** (paquete `sound`, todavía sin archivos de sonido):
  - `Sound` decide qué suena y cuándo, con topes para la Taquilla y las compras;
  - `AndroidAudio` toca los efectos con SoundPool y la música con dos MediaPlayer encadenados,
    sin hueco al volver a empezar;
  - `Feedback` une sonido y vibración;
  - todo se pausa en segundo plano, durante los anuncios y si otra app se queda el foco de audio.

  Ver [docs/audio.md](docs/audio.md), apartado 18.
- **Fase 2, los ajustes:** «Música» y «Efectos de sonido» en Ajustes, encendidos por defecto y
  conservados al reiniciar y al cerrar la temporada.
- **Fase 3, los sonidos,** generados por scripts en Python, numpy y ffmpeg (ya no están: los
  sustituyeron los sonidos CC0 de más abajo). Eran obra propia y salían iguales byte a byte:
  - **la música,** la D1a-2 en un bucle de 40 compases (1:21) que empalma sin clic ni hueco, a
    −23 LUFS (592 KB);
  - **19 efectos** en do mayor, con los instrumentos de la música, de −24 LUFS (la Taquilla) a −16
    (zona, temporada, estación y logros), 228 KB en total;
  - el ambiente no va: con la música de fondo apenas se oiría y cansaría más.

  Ver la ficha en [docs/audio.md](docs/audio.md), apartado 18.
- **Fase 4, las comprobaciones:**
  - `python3 tools/sound/cc0.py --check` (antes, los scripts de la fase 3) mide los archivos de la
    app con ffmpeg (sonoridad, picos y el empalme del bucle), en segundos;
  - `AndroidAudioTest` prueba con Robolectric el sonido de verdad con esos archivos: carga,
    prioridades, fundidos, la bajada con los avisos, el relevo de reproductores en el bucle y
    que todo se suelte.
- **Fase 5, la APK:** la optimizada pesa 5,02 MB, 0,82 MB más que antes (el tope era 1,5 MB). Los
  sonidos van dentro sin comprimir, como los leen MediaPlayer y SoundPool.
- **Sonidos CC0:** no gustaron ni la D1a-2 ni los efectos generados. Ahora todo sale de
  grabaciones con licencia CC0 (dominio público), cada una con su ficha (ver
  [docs/audio.md](docs/audio.md), apartado 19):
  - **la música,** un bucle de 80 s (40 compases a 120 ppm) de una canción de dance pop de un sello
    de música CC0. Empalma sin clic y lleva los graves algo rebajados; por el altavoz del móvil
    suena tan fuerte como la de antes (854 KB);
  - **19 efectos** de paquetes CC0 para juegos: fichas en la Taquilla, monedas al comprar y jingles
    de pizzicato, en el tono de la música, en los avisos (202 KB);
  - **más grave:** todo suena 4 semitonos por debajo de los originales (la música, en la♭ mayor y
    con el mismo tempo). Se cambia con `TONO` en el script;
  - `python3 tools/sound/cc0.py` baja los originales de archive.org, comprueba su huella y prepara
    los archivos de la app; con `--check`, los mide. Sustituye a los scripts de la fase 3, que
    siguen en la historia de git.
  - la APK optimizada pesa 5,32 MB, 1,16 MB más que sin sonidos (el tope era 1,5 MB).

## Limitaciones conocidas

- **60 fps sin medir en un móvil real.** Este entorno no tiene emulador ni dispositivo. El render
  está pensado para ello: pool fijo de puntos, nada de objetos nuevos por frame, geometría
  precalculada y recomposición solo cuando cambia el estado. Aun así, conviene comprobarlo con el
  perfilador en un gama media.
- El ritmo se mide con un bot que juega perfecto y toca todas las nubes. Un jugador real irá algo
  más lento; por eso el bot queda en la mitad baja de cada rango.
- En la Gran Estación, con los remontes muy mejorados, casi todos acaban siendo teleféricos y los
  puntos viajan dentro de las cabinas: solo se ven sus cabezas en la ventana. La escala lo tiene
  en cuenta, pero cuando los remontes están muy saturados (el Glaciar de las pruebas) muchos
  puntos esperan en las colas y las pistas se ven con menos gente.
- **La versión de publicación, sin abrir en un móvil.** La primera APK optimizada no abría (ver
  [La versión R8 no abría](#la-versión-r8-no-abría)). La nueva se ha revisado por dentro y
  `checkReleaseR8` vigila ese fallo, pero R8 puede romper otras cosas que solo se ven al usarla.
  Antes de publicar, hay que abrirla y jugar un rato en un móvil, por ejemplo con la prueba interna
  de Play.
- **AdMob y UMP sin probar en un móvil.** Sin emulador ni dispositivo, la integración se ha
  comprobado compilando (también la versión R8) y siguiendo la guía de Google; la lógica de los
  premios se prueba con un `AdService` falso. Conviene probarla en un móvil con la versión de
  depuración (anuncios de prueba) y, para ver el formulario de consentimiento, desde la UE o con la
  geografía de depuración de UMP.
- **Las compras, sin probar con Google Play.** `PlayStore` se ha comprobado compilando (también la
  versión R8) y siguiendo la guía de Google; la lógica se prueba con `FakeStore`. Hay que probarla
  con testers de licencia en una prueba cerrada, con los productos ya creados en Play Console.
- **El aviso de estación a tope, sin probar en un móvil.** La alarma, el aviso y su permiso se
  prueban con Robolectric. Conviene comprobar en un móvil que llega, y el permiso con Android 13 o
  más.
- **El sonido, sin oír en un móvil.** Los archivos se han medido con ffmpeg y el código se prueba
  con Robolectric, donde SoundPool y MediaPlayer no suenan. En un móvil conviene escuchar:
  - el empalme del bucle (a 1:21);
  - el volumen de los efectos frente a la música;
  - que la música se pare con una llamada, con otra app de música y durante un anuncio, y que
    vuelva después.
- **La copia de seguridad, sin probar en un móvil.** `BackupRulesTest` lee las reglas y comprueba
  que solo entra el archivo de la partida. Que Android la guarde y la devuelva se comprueba en un
  móvil con `adb shell bmgr backupnow com.skiapp`, desinstalando e instalando de nuevo.
- Al plegar el panel en una pantalla baja (360 × 640), en las zonas de arriba, los pinos y las
  pinceladas se ven algo más grandes mientras dura la animación (250 ms): la cámara se acerca y la
  montaña sale de un cuadro ampliado. Ver el apartado 16 de [docs/visual3.md](docs/visual3.md).
- El APK de publicación sale sin firmar.
