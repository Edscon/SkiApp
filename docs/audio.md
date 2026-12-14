# Sonido y música

**Estado:** la música y los efectos son ahora grabaciones con licencia CC0 (apartado 19): un
bucle de 80 s de una canción de dance pop y efectos de fichas, monedas y pizzicato. Sustituyen a
la D1a-2 y a los efectos generados (apartados 17 y 18). Falta escucharlo en un móvil.

Objetivo: efectos para lo que hace el jugador y para los momentos importantes, música tranquila en
bucle y, si encaja, ambiente de montaña. Tiene que acompañar el estilo pintado y cálido de la
estación, no cansar nunca y poder apagarse.

Las reglas:

- La economía no cambia.
- El sonido nunca es la única señal: todo se sigue viendo, y la vibración va por su lado.
- La APK crece como mucho 1,5 MB.
- Solo sonidos generados por un script del repo, o con licencia CC0 o comprada, cada uno con su
  ficha.
- Nada que imite canciones, bandas sonoras ni juegos conocidos.

## 1. Lo que hay ahora

Comprobado en el código (a1308c8):

- **No hay audio.** No hay `res/raw` ni nada que use SoundPool, MediaPlayer o AudioManager.
- **Vibración en dos sitios.** Las dos dependen de `GameState.vibration`, el interruptor
  «Vibración» de Ajustes (`SettingsDialog` en `ui/Dialogs.kt`).
  - Al tocar la Taquilla: `sell()` en `ui/MountainView.kt` (`KEYBOARD_TAP`).
  - `onBought` en `ui/GameScreen.kt` (`CONFIRM`; `VIRTUAL_KEY` antes de Android 11). Lo llaman más
    sitios de lo que dice su nombre:
    - las compras del panel y de las fichas (remonte, pista, servicio y zona);
    - atrapar la nube;
    - el Turbo y doblar lo ganado fuera;
    - las ventajas de Progreso;
    - cerrar la temporada y estrenar estación.
- **Los ajustes se conservan al reiniciar.** `GameEngine.withSettingsOf` (hacia la línea 85) copia
  la vibración y los avisos a la partida nueva. Ahí irán también los ajustes de sonido.
- **Los avisos** (`Notice`, en `ui/GameActions.kt`) los lanza `ui/GameViewModel.kt`:
  ZoneOpened, SeasonStarted, StationOpened, AchievementsEarned, SnowStarted, Offer, Purchased y
  SaveUnreadable.
  - Salen de uno en uno, en cola.
  - El sonido tiene que ir cuando el aviso aparece, no cuando entra en la cola.
- **Otros momentos:**
  - el resumen al volver (`OfflineDialog`);
  - el destello al subir de nivel un remonte o una pista (`render/Flashes.kt`);
  - los hitos «×2 al llegar a N» de Afluencia (`Balance.MILESTONES` en `data/Balance.kt`: 10, 25,
    50 y 100).
- **Anuncios.** `AdService.show(activity, onReward)`. En `ads/AdMobAds.kt` ya se sabe cuándo acaba
  el anuncio (`onAdDismissedFullScreenContent` y `onAdFailedToShowFullScreenContent`). Falta
  saber cuándo empieza (`onAdShowedFullScreenContent`).
- **Tamaño.** La APK optimizada mide 4,16 MB (a1308c8, firmada).
- **Herramientas.** En este entorno hay ffmpeg 6.1 (con libvorbis y libopus) y Python con numpy.
  No hay emulador: aquí no se puede oír la app en un Android.

## 2. Los momentos y cuántas veces pasan

Medido con el bot de ritmo (`PacingBot` del test de ritmo, el de `-Ppacing`) en una partida
entera. El bot:

- toca la Taquilla 2 veces por segundo;
- atrapa cada nube en cuanto sale;
- compra siempre lo que antes se amortiza, de una en una.

La partida entera le dura 18,1 h de juego (la primera temporada, 170 min).

La medida se hizo con un test provisional, que no se ha subido. Miraba la partida segundo a segundo
y contaba los cambios.

- «Segundos con compra» es un mínimo de toques en «Comprar».
- «Unidades» es un máximo: el bot compra paquetes que una persona haría con ×10 o Máx.

Ordenado de lo que más suena a lo que menos (veces por minuto):

| Momento | Dónde está | Primeros 10 min | Media | Pico en 1 min | Sonido propuesto | Duración |
|---|---|---|---|---|---|---|
| Toque en la Taquilla | `sell()` en `ui/MountainView.kt` | 120 | 120 | 120 | Una nota corta y suave; 4 variantes y el tono un poco al azar | 0,1 s (0,4 con la cola) |
| Comprar (Afluencia, Pistas, Servicios, Mejoras, fichas, ventajas) | `onBought` | 3,1 s con compra (4,6 unidades) | 5,3 s (17 unidades) | 36 s (222 unidades) | Dos notas que suben, la misma familia en todas las pestañas, con un matiz por pestaña | 0,3 s (0,8 con la cola) |
| Subir o construir un remonte (con el destello) | `buyLift` + `render/Flashes.kt` | 0,4 | 2,0 niveles (en 1,5 s distintos) | 15 s | «Clonc» suave de mecanismo y arpegio que sube | 0,6 s (1,5 con la cola) |
| Aparece el aviso de cuello de botella | `BottleneckChip` en `ui/GameScreen.kt` | 0,6 | 0,35 (más 0,13 cambios remontes ↔ pistas) | 6 | Mejor ninguno. Si suena: solo al aparecer, uno suave, como mucho uno cada 2 min | 0,3 s |
| Hito ×2 (10, 25, 50, 100 unidades) | `Generators.milestoneMult` (`engine/Economy.kt`) | 0,1 | 0,24 | 4 | Un brillo encima del de comprar | 0,5 s |
| Nevada (nube atrapada) | `catchCloud` → `Notice.SnowStarted` | 0,1 | 0,12 | 1 | Brillos que caen como copos y un soplo de viento | 2 s como mucho |
| Logro | `Notice.AchievementsEarned` | 0,6 (11 en la primera hora) | 0,03 | 2 | Arpegio hasta la octava y un acorde que florece; baja la música | 2 s como mucho |
| Zona nueva | `Notice.ZoneOpened` | — | 0,03 (una por hora, más o menos) | 1 | Cadencia de dos acordes con una frase corta; baja la música | 2 s como mucho |
| Temporada nueva | `Notice.SeasonStarted` | — | una cada 1–3 h | 1 | Como la zona, un poco más grande | 2 s como mucho |
| Estación nueva | `Notice.StationOpened` | — | una en toda la partida (a las 6,6 h) | 1 | La más grande | 2 s como mucho |
| Turbo (tras el anuncio) | `grantTurbo` | — | como mucho una por hora (cada anuncio da 1 h, hasta 4 h) | — | Subida rápida con brillo | 1 s |
| Resumen al volver | `OfflineDialog` | — | una por sesión | — | Acorde suave de bienvenida | 1,5 s |
| Oferta del día | `Notice.Offer` | — | como mucho una al día | — | Campanilla suave, o nada | 1 s |
| Partida ilegible | `Notice.SaveUnreadable` | — | casi nunca | — | Nada | — |

Lo que sale de la tabla:

- **La Taquilla es lo que más suena, con diferencia.** El bot toca 2 veces por segundo, pero una
  persona llega a 6–8 en ráfagas. Tiene que ser lo más corto y suave, y llevar tope:
  - como mucho 8 sonidos por segundo y 3 a la vez;
  - las variantes van rotando;
  - el tono varía un poco con la velocidad de SoundPool, entre 0,5 y 2,0 (aquí, ±3 %).
- **Comprar va justo detrás.** Con ×1 una persona encadena varias compras por segundo.
  - Con el mismo tope, cada compra seguida (menos de 1,5 s después) sube un grado de la escala,
    hasta 4, y después vuelve a empezar.
  - Abrir zona, temporada o estación suena solo con su sonido, no con el de comprar encima.
- **En Remontes cada compra es una mejora**, así que suena «mejorar remonte» en vez de «comprar»,
  a la vez que el destello.
- **El cuello de botella aparece y desaparece mucho** cuando la estación va justa (hasta 6 veces en
  un minuto). Con sonido cansaría: propongo que no suene.
- **Los momentos grandes son raros** (logros, zonas, temporadas): pueden ser más largos y bajar la
  música mientras suenan.

## 3. Cómo se monta

Sin librerías nuevas. Todo lo que hace falta viene con Android desde la API 26 (la mínima de la
app).

- **Una interfaz pequeña, `AudioOut`.** Tiene la versión real y una falsa para los tests, que
  apunta qué ha sonado.
- **Efectos con SoundPool.** Lo que dice su documentación:
  - Descodifica cada sonido a PCM de 16 bits en memoria al cargarlo.
  - Cada sonido tiene como mucho 1 MB descodificado (unos 5,6 s a 44,1 kHz en estéreo; en mono, el
    doble). Si se pasa, lo corta.
  - `maxStreams` es cuántos suenan a la vez. Si se pasa, para el más viejo de menos prioridad.
  - La velocidad va de 0,5 a 2,0. Sirve para variar el tono de la Taquilla sin más archivos.

  Se cargan todos al arrancar, en segundo plano (`load` avisa al acabar). Nada se crea en cada
  toque.
- **Música con MediaPlayer y `setLooping(true)`.** No se descodifica entera: va leyendo del
  archivo.
  - ¿Empalma sin corte? Con Ogg Vorbis debería, porque guarda la longitud exacta y el bucle está
    hecho para dar la vuelta (las colas de las notas y la reverberación del final caen al
    principio). MP3 y AAC meten silencio de relleno y dejarían un hueco.
  - Aquí no lo puedo oír en un móvil, así que se comprueba en la fase 3 con la APK.
  - Si algún móvil dejara un hueco, el plan B son dos MediaPlayer encadenados con
    `setNextMediaPlayer`.
  - Los fundidos, con `VolumeShaper` (desde la API 26).
- **Ambiente (si se elige): bucles cortos en SoundPool,** con `loop = -1`. Doce segundos en mono a
  22 kHz son 530 KB descodificados, por debajo del límite.
- **Una sola capa de respuesta, `Feedback`.** Recibe el momento (`Moment.TAP`, `BUY(pestaña)`,
  `LIFT`, `MILESTONE`, `ACHIEVEMENT`, `ZONE`, `SEASON`, `STATION`, `SNOW`, `TURBO`, `OFFLINE`,
  `OFFER`) y decide:
  - si suena (con «Efectos» encendido, aplicando los topes);
  - si vibra (con «Vibración» encendido, como ahora).

  `sell()` y `onBought` la llaman en vez de `performHapticFeedback`. Los avisos la llaman cuando
  aparecen en pantalla.
- **Ciclo de vida:**
  - En segundo plano no suena nada: se pausa la música y SoundPool hace `autoPause`.
  - Al volver, la música sigue con un fundido.
  - Al cerrar se libera todo.
- **Foco de audio.**
  - La música lo pide con `AudioFocusRequest`.
  - Si lo pierde (una llamada, otra app), se pausa. Si la pérdida es breve, se pausa y sigue
    después. Si basta con bajar el volumen, lo baja.
  - Al abrir, si ya suena música de otra app (`isMusicActive`), la del juego no arranca.
  - Los efectos no piden el foco.
- **Teclas de volumen.** Mueven el volumen multimedia dentro de la app:
  `setVolumeControlStream(STREAM_MUSIC)` en `MainActivity`.
- **Anuncios.**
  - `AdService` avisa cuando el anuncio empieza y cuando acaba (también si falla). Mientras dura,
    música y efectos se pausan.
  - El volumen del anuncio no se toca: silenciarlo puede dejar menos anuncios de vídeo.
- **Ajustes.** «Efectos» y «Música» van en `GameState`, encendidos por defecto, así que las
  partidas guardadas sin ellos se leen bien. Se conservan al reiniciar, como la vibración.

## 4. De dónde salen los sonidos

| | A favor | En contra |
|---|---|---|
| **a) Generados por un script del repo** (Python + numpy + ffmpeg) | Todos de la misma familia. Se pueden repetir y retocar (tono, largo, volumen) y volver a generar. Sin licencias de terceros. Es como están hechas las demos de la parada. | El timbre es sintético. Campanas, marimba, cuerda pulsada y piano eléctrico salen bien; la voz de la gente y el viento, menos naturales. Lleva tiempo de diseño. |
| **b) Bancos CC0** | Grabaciones reales: viento, gente, el traqueteo de un remonte de verdad. | Calidad y volumen desiguales. Hay que comprobar la licencia de cada archivo y guardar su ficha. Es difícil que suenen a una misma familia. Desde aquí se descarga poco (ver debajo). |
| **c) Comprados o encargados** | Acabado profesional. | Cuesta dinero (packs sin royalties o un encargo a un diseñador de sonido) y tiempo. La licencia tiene que permitir el uso en una app de pago y retocar los sonidos, y hay que guardarla. |

Lo que se puede descargar desde este entorno (petición automática, sin cuenta):

- **archive.org** responde y su robots.txt (el archivo donde una web dice qué robots pueden entrar)
  lo permite. Tiene grabaciones CC0, cada una con su licencia en la página.
- **opengameart.org** responde, pero su robots.txt pide a los agentes de IA, Claude Code incluido,
  que no entren en ninguna página. No lo miré hasta la parada 4: las paradas 2 y 3 usaron archivos
  bajados de allí. Desde entonces no se usa (ver el apartado 10).
- **freesound.org** responde, pero para bajar los archivos originales hace falta cuenta y clave de
  la API. Además, sus condiciones prohíben bajar sonidos con robots, así que desde aquí no se usa.
- **freemusicarchive.org** responde y tiene un filtro de dominio público. Pero sin cuenta solo deja
  oír unos 27 s de cada pieza, y para bajarla entera hay que iniciar sesión. Además, su robots.txt
  cierra la puerta a varios asistentes de IA. Desde aquí no se usa.
- Una web conocida de packs CC0 para juegos contesta 403 a las descargas automáticas desde aquí.
  Muchos de sus packs de sonido también están en opengameart.org, con la misma licencia.
- **pixabay.com** también contesta 403 (lo bloquea su cortafuegos). Además, su licencia no es CC0.

**Propuesta: a)** para los efectos y la música. **b)** solo si quieres un ambiente con gente y
viento grabados de verdad (de opengameart.org, con la ficha de cada archivo).

Esto cambió en la parada 2: no gustó ninguna paleta del script, así que ahora las opciones son
grabaciones CC0, la opción b) (ver el apartado 8).

Y otra vez en la parada 3: tenía que sonar a esquí. La música vuelve a ser a), compuesta por script
con instrumentos alpinos, y los efectos mezclan a) y b) (ver el apartado 9).

En la parada 4 la búsqueda de b) se detuvo: las dos webs con más música CC0 no se pueden usar desde
aquí (ver el apartado 10).

## 5. Presupuesto y formatos

**Formato: Ogg Vorbis.**

- La tabla oficial de formatos de Android da Vorbis en `.ogg` sin versión mínima. Sirve en todos
  los móviles de la app (API 26).
- Opus suele dar la misma calidad con menos bits. La tabla da su descodificador desde Android 5.0
  y lista `.ogg`, pero no lo puedo probar aquí en un Android 8 o 9. Lo dejaría solo para si el
  presupuesto aprieta, y comprobándolo antes en un móvil.
- Nada de MP3 ni AAC para los bucles, por el hueco.

**Calidad de cada parte:**

- Efectos: mono, 44,1 kHz.
- Música: estéreo, 44,1 kHz.
- Ambiente: mono, 22 kHz (el viento y la gente no necesitan más).

Tamaños medidos con las demos:

| Pieza | Medido | En la app |
|---|---|---|
| Efectos (mono, calidad 3) | Los 9 de una paleta: 84–95 KB | Unos 20 (con las variantes y los matices por pestaña): ~200 KB |
| Música (estéreo) | Calidad 0: 300–370 KB por minuto. Calidad 1: 370–450 | Un bucle de 2 min en calidad 0: 0,6–0,75 MB |
| Ambiente (mono, 22 kHz, calidad 0) | 12 s: 48 KB | Viento, gente y nevada: ~150 KB |
| **Total** | | **~1,0–1,1 MB** (sin ambiente, ~0,8–0,95 MB) |

- Dos bucles de música (uno por estación) solo caben si son más cortos, de unos 75–90 s cada uno.
- **Memoria.** Los efectos descodificados ocupan 874 KB para los 9 de las demos, y unos 2 MB para
  los 20 de la app. La música no se descodifica entera. El ambiente, si va, suma ~1,6 MB.

## 6. Mezcla

Medida con ffmpeg (`ebur128`, con pico verdadero). En los efectos cortos se mide el máximo
momentáneo (ventana de 400 ms). La cifra integrada no sirve para un sonido de una décima de
segundo.

Los objetivos:

- **Picos:** como mucho −1 dBTP en todo.
- **Música:** −23 LUFS integrados, unos 7 dB por debajo de los efectos grandes.
- **Efectos grandes** (logro, zona, temporada y estación): −16 LUFS.
- **Mejorar remonte y nevada:** −18.
- **Comprar:** −20.
- **Taquilla:** −24. Es lo que más suena, así que es lo más suave.
- **Al sonar un efecto largo,** la música baja 6 dB.

Lo medido en las demos, igual en las tres paletas:

- todo está en su objetivo (±0,1 dB), medido antes de codificar;
- los picos de los efectos van de −14,8 a −6,6 dBTP;
- los de la música, de −11,2 a −9,9 dBTP.

## 7. Parada: tres paletas para escuchar

Las tres tienen los mismos gestos (las mismas notas suben y bajan en el mismo momento). Cambian el
timbre y la tonalidad. La música está escrita para esto: melodía y acordes propios, sin parecerse a
nada conocido. Todo está generado con el script (opción a).

- **A, caja de música y campanillas.**
  - Fa mayor, 3/4 a 90 pulsos, bucle de 24 s.
  - Caja de música, celesta, campanillas, un colchón suave y bajo.
  - Dulce, de nieve y de noche.
- **B, madera y cuerda pulsada.**
  - Sol mayor, 4/4 a 82 pulsos, bucle de 23,4 s.
  - Marimba con redobles, guitarra de nailon punteada, bajo y escobillas.
  - Cálida, de refugio.
- **C, teclas cálidas.**
  - Re mayor, 4/4 a 72 pulsos, bucle de 26,7 s.
  - Piano eléctrico suave, colchón, bajo y campanilla.
  - La más tranquila.

Cada demo dura algo más de un minuto, siempre en el mismo orden. Los minutos de cada parte:

| Parte | A | B | C |
|---|---|---|---|
| Música (el bucle entero y 6 s más, para oír el empalme) | 0:00 (empalma a 0:24) | 0:00 (a 0:23) | 0:00 (a 0:26) |
| Taquilla: las 4 variantes, y luego toques rápidos | 0:31 | 0:30 | 0:33 |
| Comprar | 0:35 | 0:34 | 0:38 |
| Mejorar remonte | 0:37 | 0:36 | 0:40 |
| Logro | 0:40 | 0:39 | 0:42 |
| Zona nueva | 0:43 | 0:42 | 0:45 |
| Nevada | 0:46 | 0:46 | 0:49 |
| En juego: música con toques, una compra, un remonte y un logro (la música baja mientras suena) | 0:50 | 0:49 | 0:52 |

Además, una demo de **ambiente** de 24 s. Al principio suenan el viento, el remonte a lo lejos,
esquís que pasan y el rumor de la gente, que va creciendo. A los 12 s cambia al ambiente de
nevada: más apagado, con un siseo suave. Todo es sintético; la gente es lo menos natural, y con
grabaciones CC0 sonaría mejor.

Las preguntas:

1. ¿Qué paleta: A, B o C?
2. ¿La música empieza encendida o apagada?
3. ¿Quieres ambiente?
4. ¿Ajustes lleva solo interruptores, o también volumen?

Lo que yo haría:

- **Música encendida.** Es suave y no arranca si ya suena otra app.
- **Ambiente sí, pero bajo el interruptor de «Música».** Así son dos interruptores y no tres.
- **Solo interruptores.** El volumen ya lo llevan las teclas del móvil.

## 8. Parada 2: música y efectos grabados (CC0)

No gustó ninguna de las tres paletas del script. Así que ahora las opciones son grabaciones de
verdad, de opengameart.org, con licencia CC0 (dominio público), y en estilos más variados.

**Cómo las he elegido:**

- En opengameart.org, solo CC0: unas 700 páginas de música y 300 de efectos, buscando palabras como
  invierno, nieve, tranquila, alegre, acústica, jazz, folk o country.
- No las puedo escuchar aquí. Las he elegido por su página (licencia, descripción, etiquetas y
  favoritos) y por medidas con ffmpeg (volumen, tempo, graves y agudos).
- Descartadas:
  - las que se etiquetan o se describen con un juego conocido, o como su clon;
  - las versiones de canciones conocidas (villancicos, piezas clásicas);
  - las montadas con bucles de una librería comercial, cuya licencia no es CC0;
  - las que solo son CC-BY (obligan a dar créditos) y los archivos enormes.
- Si alguna te suena a algo conocido (un villancico, por ejemplo), se descarta.

**Tres archivos para escuchar:**

1. `musica_tranquila.ogg` (2:28): siete trozos de 20 s, con 1,2 s de silencio entre ellos.
2. `musica_animada.ogg` (2:28): otros siete.
3. `efectos_y_viento.ogg` (1:18): tres familias de efectos y, al final, 20 s de viento.

La música va a −18 LUFS para compararla bien (en el juego iría a −23). Los efectos van a su volumen
del juego (apartado 6) y el viento, a −28 LUFS. Los picos se quedan en −1,4 dBTP o menos.

Música tranquila:

| | Minuto | Estilo | Pista | ¿Bucle? | Dura |
|---|---|---|---|---|---|
| T1 | 0:00 | Guitarra española (nailon) sola, lenta | [Etirwer](https://opengameart.org/content/etirwer) | Sí | 2:10 |
| T2 | 0:21 | Piano, piano de juguete, maderas y cascabel | [Wintery loop](https://opengameart.org/content/wintery-loop) | Sí | 0:44 |
| T3 | 0:42 | Vals de piano | [Snowfall](https://opengameart.org/content/snowfall) | Sí | 0:50 |
| T4 | 1:04 | Campanas y cuerdas | [Winter Wind](https://opengameart.org/content/winter-wind) | Sí | 1:22 |
| T5 | 1:25 | Arpa y flautas de pueblo | [Town Theme RPG](https://opengameart.org/content/town-theme-rpg) | No dice | 1:37 |
| T6 | 1:46 | Piano lofi con batería suave | [Chill lofi inspired](https://opengameart.org/content/chill-lofi-inspired) | Hay [versión en bucle](https://opengameart.org/content/chill-lofi-inspired-loop-edit) | 2:05 |
| T7 | 2:07 | Jazz suave de cafetería | [Coffee House Bump](https://opengameart.org/content/coffee-house-bump) | Sí | 2:36 |

Música animada:

| | Minuto | Estilo | Pista | ¿Bucle? | Dura |
|---|---|---|---|---|---|
| A1 | 0:00 | Bossa nova de ascensor, sonido retro | [Bossa Nova](https://opengameart.org/content/bossa-nova) | Sí | 1:00 |
| A2 | 0:21 | Banjo country | [Gone Fishin'](https://opengameart.org/content/gone-fishin) | Sí | 1:48 |
| A3 | 0:42 | Taberna medieval | [Medieval: The Old Tower Inn](https://opengameart.org/content/medieval-the-old-tower-inn) | Sí | 0:50 |
| A4 | 1:04 | Marcha alegre con trombón, de dibujos | [Children's March Theme](https://opengameart.org/content/childrens-march-theme) | Sí | 1:04 |
| A5 | 1:25 | Sintetizadores navideños, rápida | [Happy synths loop with slight christmas feeling](https://opengameart.org/content/happy-synths-loop-with-slight-christmas-feeling) | Sí | 1:24 |
| A6 | 1:46 | Jazz con piano y violín | [Red Heels (piano ver)](https://opengameart.org/content/red-heels-piano-ver) | Sí | 1:27 |
| A7 | 2:07 | Electrónica alegre | [Summers](https://opengameart.org/content/summers) | No dice | 2:55 |

- «No dice» quiere decir que su página no promete que empalme; el bucle lo haría el script, con un
  fundido cruzado.
- Gone Fishin' se ofrece con tres licencias; se usaría la CC0.
- Town Theme RPG y Bossa Nova son de las más descargadas: suenan en muchos juegos pequeños.
- T4, T5, A1, A2 y A7 solo están en MP3. Al pasarlas a Ogg se pierde algo de calidad, aunque en el
  altavoz de un móvil apenas se nota.

Efectos (los minutos son de `efectos_y_viento.ogg`):

| Momento | E1: monedas y cuerda pulsada | E2: interfaz limpia y vibráfono | E3: burbujas y steel drum |
|---|---|---|---|
| Taquilla (8 toques, 2 por segundo) | 0:00 fichas de casino | 0:19 gotas | 0:39 burbujas |
| Comprar (3 seguidas, cada una más aguda) | 0:05 monedas en la mano | 0:24 confirmación | 0:44 pellizco de cuerda |
| Mejorar remonte | 0:08 pestillo de metal y pizzicato | 0:26 botón y confirmación | 0:46 subida de sintetizador |
| Logro | 0:10 pizzicato que sube | 0:28 arpegio de vibráfono | 0:48 steel drum que sube |
| Zona nueva (2 s como mucho) | 0:11 jingle de pizzicato | 0:31 jingle de vibráfono | 0:50 jingle de steel drum |
| Nevada | 0:14 hechizo de hielo | 0:34 destello mágico | 0:53 otro destello mágico |

El viento empieza en el 0:58.

De dónde sale cada uno (todos CC0):

- **E1:** [54 Casino sound effects](https://opengameart.org/content/54-casino-sound-effects-cards-dice-chips),
  [50 RPG sound effects](https://opengameart.org/content/50-rpg-sound-effects),
  [85 Short music jingles](https://opengameart.org/content/85-short-music-jingles),
  [Win Jingle](https://opengameart.org/content/win-jingle) y
  [Freeze Spell](https://opengameart.org/content/freeze-spell-0).
- **E2:** [Interface Sounds](https://opengameart.org/content/interface-sounds),
  [Bell Arpeggio 24](https://opengameart.org/content/bell-arpeggio-24),
  [Win Jingle](https://opengameart.org/content/win-jingle) y
  [Magic Spell SFX](https://opengameart.org/content/magic-spell-sfx).
- **E3:** [3 Pop Sounds](https://opengameart.org/content/3-pop-sounds),
  [Interface Sounds](https://opengameart.org/content/interface-sounds),
  [Level up, power up, Coin get (13 Sounds)](https://opengameart.org/content/level-up-power-up-coin-get-13-sounds),
  [85 Short music jingles](https://opengameart.org/content/85-short-music-jingles),
  [Win Jingle](https://opengameart.org/content/win-jingle) y
  [Magic Spell SFX](https://opengameart.org/content/magic-spell-sfx).
- **Viento:** [wind1](https://opengameart.org/content/wind1).

**Qué se les ha hecho:** quitar el silencio del principio, cortar a 2 s con fundido los que eran
más largos, e igualar el volumen. Las familias se pueden mezclar (por ejemplo, la Taquilla de E2
con los jingles de E1).

**Tamaño,** medido pasando cada pista entera a Ogg en calidad 0 (estéreo):

- Ocupan de 280 a 470 KB por minuto, algo más que las sintéticas.
- Las cortas (T2, T3, A1, A3 y A4) se quedan en 0,27–0,47 MB.
- Las más largas llegan a 1,1 MB (T7) y 1,2 MB (A7).
- Con los efectos (~0,2 MB) todas caben en el tope de 1,5 MB, salvo A7 con ambiente: habría que
  acortarla.
- Dos músicas, una por estación, solo si son de las cortas.

**Ficha.** Cuando un archivo entre en la app, aquí irán su título, su página, la licencia, la
fecha de descarga y su SHA-256. Además, se le cambia el nombre para que no lleve el de nadie.

Las preguntas:

1. ¿Qué música te gusta? Una, o dos (por ejemplo, una para la primera estación y otra para la Gran
   Estación). Si no te gusta ninguna, dime qué falla (lenta, triste, sintética…) y busco por ahí.
2. ¿Qué familia de efectos: E1, E2 o E3? Se pueden mezclar.
3. Siguen abiertas las de antes: si la música empieza encendida, si quieres ambiente y si Ajustes
   lleva solo interruptores. Si no dices nada, haré lo que propuse en el apartado 7.

## 9. Parada 3: sonidos de estación de esquí

La parada 2 tampoco convenció: faltaba que sonara a esquí. Esta vez todo gira alrededor de la
estación: música alpina y efectos de remontes, forfaits y cencerros.

**Qué hay en las webs abiertas:**

- **opengameart.org (solo CC0):** he buscado más de 30 palabras de esquí y montaña (esquí, telesilla,
  telecabina, cencerro, alpino, polka, acordeón, yodel, trineo, chalet…). No sale ninguna música
  alpina, ni un solo efecto de esquí o de remonte. Lo más cercano: un drum and bass «para
  snowboard», pisadas en la nieve y viento.
- **freemusicarchive.org,** con el filtro de dominio público: nada de acordeón, alpino ni esquí.
  Con «polka» sale una sola pista, de 4,5 minutos y etiquetada también como vanguardia.
- **freesound.org** sí tiene grabaciones de remontes y de esquís, pero desde aquí no se puede usar
  (apartado 4).
- **archive.org** sí tiene grabaciones CC0 de estaciones del Pirineo: la telecabina de La Molina,
  trineos en Lles y cencerros en un valle.

**Así que:**

- **La música está compuesta aquí, nota a nota, en un script.** Son tres piezas originales con
  instrumentos alpinos, renderizadas con fluidsynth y el banco de sonidos MuseScore_General
  (licencia MIT). Es la opción a) del apartado 4.
  - Si entra en el juego, se suben el script y las partituras.
  - Se puede retocar (tempo, instrumentos, largo) y volver a generar.
- **Los efectos mezclan tres cosas:**
  - frases cortas con los mismos instrumentos;
  - el pitido del torno del forfait, hecho con numpy;
  - trozos de las grabaciones CC0.

**Tres archivos para escuchar:**

1. `parada3_musica.ogg` (3:24): las tres piezas enteras, a −18 LUFS para compararlas bien.
2. `parada3_efectos.ogg` (1:06): cada efecto a su volumen del juego (apartado 6) y, al final,
   25 s de ambiente.
3. `parada3_en_juego.ogg` (0:45): cómo sonaría jugando.
   - La polka va a −23 LUFS, su volumen en el juego, y debajo el ambiente.
   - Encima: toques en la Taquilla, compras, un remonte, un logro, una nevada y una zona.
   - Con el logro y la zona, la música baja 6 dB.

Los picos se quedan en −2,4 dBTP o menos.

Música (minutos de `parada3_musica.ogg`):

| | Minuto | Estilo | Instrumentos | Tempo | Dura |
|---|---|---|---|---|---|
| M1 | 0:00 | Polka alpina, animada | Acordeón musette, tuba, clarinete, glockenspiel, escobillas y cascabeles | 108, en 2/4 | 1:02 |
| M2 | 1:04 | Ländler (vals de montaña), tranquilo | Salterio, guitarra, arpa, contrabajo y acordeón suave | 88, en 3/4 | 1:16 |
| M3 | 2:21 | Pop de invierno, ligero | Glockenspiel, pizzicato, bajo, cascabeles, acordeón y flauta | 112, en 4/4 | 1:01 |

- Cada una tiene su escena:
  - **M1:** un día de sol con la estación llena;
  - **M2:** la cabaña con la chimenea;
  - **M3:** un estilo de juego de móvil más actual.
- Para el juego irían en bucle: se quita el final y la última frase empalma con la primera.
- Las melodías son nuevas, escritas aquí, y no copian ninguna canción. Si alguna te recuerda a algo
  conocido, se cambia.

Efectos (minutos de `parada3_efectos.ogg`):

| Minuto | Momento | Cómo suena | De dónde sale |
|---|---|---|---|
| 0:01 | Taquilla (8 toques, 2 por segundo) | «Pi-pip» del torno del forfait: dos notas cortas, 4 variantes | Script (numpy) |
| 0:05 | Taquilla en ráfaga (6 por segundo) | Igual, más rápido | Script (numpy) |
| 0:08 | Comprar (3 seguidas, cada una más aguda) | Glockenspiel que sube y cascabeles | Script |
| 0:11 | Compra con hito ×2 | La de comprar con un brillo encima | Script |
| 0:13 | Mejorar remonte | La telecabina pasando por una torre: «ta-dum, ta-dum» | Telecabina La Molina |
| 0:15 | Mejorar remonte (otra variante) | Otra torre, más corta | Telecabina La Molina |
| 0:17 | Logro | Glockenspiel, acordeón y cencerros de carrera | Script |
| 0:20 | Zona nueva | Llamada de cuerno alpino con eco de valle | Script |
| 0:24 | Temporada nueva | Escala de acordeón, tuba, cencerros y cascabeles | Script |
| 0:26 | Estación nueva | Cuerno alpino, acordeón, tuba y cencerros | Script |
| 0:30 | Nevada | Soplo de viento y copos de celesta | Script y wind1 |
| 0:33 | Turbo | Un trineo que pasa rozando la nieve, y un brillo | Trineo En Lles y script |
| 0:35 | Resumen al volver | Acorde suave de acordeón y cajita de música | Script |
| 0:38 | Oferta del día | Cajita de música | Script |
| 0:41 | Ambiente (25 s) | Viento, cencerros a lo lejos, gente en la base y la telecabina | Las cuatro grabaciones |

«Script» quiere decir compuesto aquí y renderizado con fluidsynth, salvo donde pone numpy. Cada
efecto respeta su duración del apartado 2 (los grandes, 2 s como mucho).

El ambiente lleva el viento a −32 LUFS, los cencerros a −34 y la gente a −37. Es muy bajito, para
que no canse.

Grabaciones usadas (todas CC0):

- [Telecabina La Molina](https://archive.org/details/telecabinalamolina) (archive.org): grabada
  dentro de la telecabina de esa estación. Se oye el roce al pasar por las torres y, al final, el
  mecanismo de la estación.
- [Trineo En Lles](https://archive.org/details/trineoenlles) (archive.org): trineos de plástico
  bajando por una pista de la estación de Lles, y la gente abajo.
- [Vacas Valle De Ollo](https://archive.org/details/vacasvalledeollo) (archive.org): cencerros en
  un valle.
- [wind1](https://opengameart.org/content/wind1) (opengameart.org): el viento de la parada 2.

**Tamaño,** medido pasando cada archivo a Ogg como iría en el juego:

- Las piezas: 420–464 KB cada una en estéreo (unos 410 KB por minuto) y 320–355 KB en mono.
- Los 16 efectos (mono, calidad 3): 189 KB.
- 30 s de ambiente (mono, 22 kHz, calidad 0): 107 KB.
- Dos piezas en estéreo, los efectos y el ambiente suman unos 1,2 MB: caben en el tope de 1,5 MB.
  Las tres caben si van en mono (unos 1,3 MB).

**Ficha.** Cuando un archivo entre en la app, aquí irán:

- de las grabaciones: su título, su página, la licencia, la fecha de descarga y su SHA-256;
- de lo hecho por script: el script, las partituras y el banco de sonidos con su licencia (MIT).

Las preguntas:

1. ¿Te gusta alguna música: M1, M2 o M3? Pueden ser dos, por ejemplo M2 de fondo y M1 para la Gran
   Estación. Si no, dime qué falla (más lenta, otros instrumentos, más o menos alpina): al ser de
   script, cambiarla es rápido.
2. ¿Y los efectos? Sobre todo los tres que más suenan: el «pi-pip» del forfait en la Taquilla, el
   glockenspiel con cascabeles al comprar y la telecabina al mejorar un remonte.
3. ¿Quieres el ambiente?
4. Si quieres grabaciones de freesound.org (hay muchas de remontes y de esquís), tendrías que
   bajarlas tú con tu cuenta y pasármelas. También se puede comprar un pack de efectos de esquí.
   Con lo de ahora no hace falta.
5. Siguen abiertas las de antes: si la música empieza encendida y si Ajustes lleva solo
   interruptores. Si no dices nada, haré lo que propuse en el apartado 7.

## 10. Parada 4: búsqueda detenida

La parada 3 no gustó nada. La petición era volver a algo más parecido a las primeras propuestas:
música suave y acogedora (piano, guitarra, caja de música, campanillas) y efectos con instrumentos,
nada alpino.

**Lo que se hizo:**

- En freemusicarchive.org, con el filtro de dominio público, unas 1300 piezas encontradas con unas
  60 búsquedas (caja de música, ukelele, piano, café, pueblo, invierno, nana…). Filtradas por
  género (fuera rock, metal, ruido, experimental, chiptune…) y por duración (40 s a 4,5 min)
  quedan 323. Solo se miraron sus datos (título, género y duración), sin bajar el audio.
- En opengameart.org empezó otra búsqueda de música y efectos suaves.

**Por qué se detuvo:**

- **freemusicarchive.org:** sin cuenta, la escucha es un fragmento de unos 27 s, y la descarga
  entera lleva a iniciar sesión. Su robots.txt cierra la puerta a varios asistentes de IA. Se bajó
  un fragmento de prueba para ver qué daba y se borró sin usarlo.
- **opengameart.org:** su robots.txt pide a unos 200 agentes de IA, Claude Code incluido, que no
  entren en ninguna página (`Disallow: /`). La búsqueda se paró en cuanto se vio, y lo que había
  bajado se borró sin usarlo.
- Las reglas dicen que, si algo no se puede hacer desde aquí, como descargar sonidos, se para y se
  avisa.

**Lo de las paradas anteriores:**

- Las grabaciones de la parada 2 y el viento de la parada 3 salieron de opengameart.org, antes de
  ver su robots.txt. Su licencia (CC0) deja usarlas igual. Aun así, si alguna entra en el juego,
  lo limpio es que la baje una persona desde su página (los enlaces están en el apartado 8) y así
  la ficha lleva su fecha de descarga y su SHA-256.
- Las grabaciones de archive.org de la parada 3 no tienen ese problema: su robots.txt lo permite.

**Cómo se puede seguir:**

1. **Elegir de oído en la web y pasarme los archivos.** freemusicarchive.org (con el filtro de
   dominio público y una cuenta gratis) y opengameart.org (solo CC0) dejan escuchar cada pieza en
   el navegador. Se eligen 1–3 piezas, se bajan y se me pasan. Aquí se cortan, se hace el bucle, se
   ajusta el volumen y se escribe su ficha.
2. **Componer por script con instrumentos sampleados.** Piano, guitarra, caja de música, celesta y
   marimba del banco MIT de la parada 3, pero con piezas suaves y nada alpinas. No hace falta
   bajar nada.
3. **Comprar un pack** de música o efectos con licencia para apps de pago (sin royalties y que deje
   retocarlos). Hay que guardar la licencia.
4. **Buscar en archive.org,** que sí lo permite. Tiene poca música hecha para juegos.

Los efectos pueden ir por el 2 aunque la música vaya por el 1 o el 3: son notas sueltas, así que con
instrumentos sampleados suenan a instrumento de verdad.

## 11. Parada 4: tres muestras propias

Se siguió por la opción 2: componer por script. Antes, para acertar con el gusto, se escucharon en
YouTube ocho referencias de juegos conocidos. Solo sirvieron para orientarse: aquí no se nombran y
no se copia nada de ellas (ni melodías, ni acordes, ni arreglos).

Se eligieron tres direcciones:

- piano tranquilo de invierno;
- nieve alegre y juguetona, con algo de jazz;
- calma de montaña, con fondos largos.

Con un cambio: que suene más a juego incremental. Aquí eso quiere decir:

- pulso constante de principio a fin (arpegio, swing u ostinato), sin subidones ni silencios largos;
- poca diferencia entre lo suave y lo fuerte (LRA de 3 a 5 LU);
- melodías sencillas que vuelven y cambian poco a poco, con capas que se van sumando;
- sitio para los efectos: sin agudos fuertes ni percusión marcada;
- que pueda sonar en bucle mucho rato sin cansar.

**Las muestras,** cada una a −18 LUFS para escuchar (en el juego irían a −23):

| | Archivo | Qué suena | Tonalidad y tempo | Dura |
|---|---|---|---|---|
| A | `parada4_A_piano_de_invierno.ogg` | Piano con arpegio constante, colchón cálido y celesta en la última vuelta | Re mayor, 88 ppm | 1:19 |
| B | `parada4_B_plaza_alegre.ogg` | Vibráfono, piano, contrabajo y escobillas con swing. Glockenspiel y cascabeles suaves se suman desde la parte central | Fa mayor, 112 ppm | 1:01 |
| C | `parada4_C_cumbre_en_calma.ogg` | Arpa en ostinato, colchones largos, piano grave y caja de música. Melodía de piano en la segunda vuelta | La mayor, 80 ppm | 1:03 |

A y B tienen estrofa (8 compases), parte central (8) y la estrofa otra vez con una capa más. C tiene
dos vueltas de 8 compases, con la melodía en la segunda. Las tres acaban con un final corto para
escucharlas; en el juego irían en bucle, sin final.

**Cómo están hechas:**

- melodías, acordes y arreglos escritos a mano en un script, nota a nota;
- tocadas con fluidsynth y el banco de sonidos MuseScore_General (licencia MIT), con pequeñas
  variaciones de tiempo y de fuerza para que no suenen a máquina, y pedal en el piano;
- reverb por convolución (1,3 s en B, 2,2 s en A y 3,4 s en C) y una ecualización suave.

**Comprobado:**

- ninguna nota larga en tiempo fuerte cae fuera del acorde, salvo las tensiones habituales
  (novenas y sextas);
- la melodía queda unos 4–5 dB por encima del acompañamiento;
- con ffmpeg (`ebur128`): las tres a −18,0 LUFS, picos de −3,1 a −1,9 dBTP y LRA de 3,2 a 5,3 LU.

**Tamaño en el juego** (Ogg, calidad 0):

| | Estéreo | Mono |
|---|---|---|
| A | 319 KB/min | 212 KB/min |
| B | 409 KB/min | 320 KB/min |
| C | 357 KB/min | 267 KB/min |

Con los efectos (unos 190 KB), caben dos piezas de 2 minutos si una va en mono, o dos de 1:30 en
estéreo.

Las preguntas:

1. ¿Cuál te gusta: A, B o C? Pueden ser dos, por ejemplo una tranquila para el juego normal y B para
   la Gran Estación.
2. ¿Qué cambiarías? El tempo, los instrumentos, más o menos alegre: al ser de script, cambiarlo es
   rápido.
3. Con la música elegida, los efectos se harán con los mismos instrumentos, para que suenen a la
   misma familia.

## 12. Parada 4b: pop electrónico de fondo

Después de escuchar A, B y C, la respuesta fue: «No tanto piano, más electrónica pop, pero de
fondo». Hay otras tres muestras, ahora con sintetizadores, ordenadas de más tranquila a más alegre.
Siguen los criterios de juego incremental del apartado 11.

**Las muestras,** cada una a −18 LUFS para escuchar:

| | Archivo | Qué suena | Tonalidad y tempo | Dura |
|---|---|---|---|---|
| E1 | `parada4b_E1_calma_electronica.ogg` | Colchón que respira, arpegio de pluck con eco, bajo grave, batería a medio tiempo y una campana suave | Mi mayor, 90 ppm | 1:17 |
| E2 | `parada4b_E2_pop_suave.ogg` | Bombo en cada pulso, acordes cortos a contratiempo, bajo en corcheas y un mazo sintético. El bajo y los acordes se apartan un poco con cada bombo | Sol mayor, 102 ppm | 1:08 |
| E3 | `parada4b_E3_pop_alegre.ogg` | Arpegio, bajo en octavas, palmas y charles, un gancho de pluck y una segunda melodía suave | La mayor, 112 ppm | 1:03 |

Las tres tienen la misma forma:

1. entrada corta, con pocas capas;
2. estrofa de 8 compases;
3. parte central de 8 compases;
4. la estrofa otra vez, con una capa más;
5. un final corto, solo para escucharlas.

En el juego irían en bucle, sin final.

**«De fondo»** quiere decir aquí:

- La melodía queda unos 5 LU por debajo de la mezcla entera. En A, B y C iba al nivel de la mezcla.
- El bombo y el bajo son suaves.
- Colchones, acordes y arpegios bajan un poco con cada bombo (compresión lateral). Eso marca el
  pulso sin golpear.
- Las palmas van de −10 a −13 LU, y los charles y el shaker de −15 a −20 LU. Hay poco agudo, para
  dejar sitio a los efectos.

**Cómo están hechas:** todo sale de un script con numpy, sin muestras de nadie.

- Los instrumentos:
  - osciladores de tabla sin aliasing y un poco desafinados (colchón, pluck, bajo, voz suave);
  - campana y mazo por FM;
  - batería generada: un bombo de seno que baja de tono, y palmas y charles de ruido filtrado.
- Melodías y acordes escritos a mano, con pequeñas variaciones de tiempo y de fuerza.
- Reverb por convolución (de 1,6 a 2,8 s), eco ping-pong y compresión lateral.
- Si una entra en el juego, se suben el script y las partituras.

**Comprobado:**

- Ninguna nota larga en tiempo fuerte cae fuera del acorde, salvo las tensiones habituales.
- Volumen de cada parte respecto a la mezcla, en LU:

  | | Melodía | Colchón | Acordes o arpegio | Bajo | Bombo | Palmas | Charles y shaker |
  |---|---|---|---|---|---|---|---|
  | E1 | −5,5 | −8,6 | −6,3 | −6,1 | −8,0 | −12,9 | −17,4 y −18,3 |
  | E2 | −4,5 | −8,2 | −6,3 | −7,0 | −6,8 | −10,2 | −15,0 y −18,7 |
  | E3 | −5,7 | −9,9 | −7,9 | −6,6 | −7,6 | −11,8 | −16,9 y −19,8 |

- Con ffmpeg (`ebur128`): las tres a −18,0 LUFS, picos de −4,8 a −3,9 dBTP y LRA de 2,9 a 3,2 LU.
  Es decir, el volumen casi no cambia de principio a fin.
- En el altavoz de un móvil (simulado con un paso alto fuerte en 400 Hz), el bajo y el bombo casi
  no se oyen, como pasa con cualquier música. El pulso lo siguen marcando los acordes cortos, el
  arpegio y las palmas.

**Tamaño en el juego** (Ogg, calidad 0):

| | Estéreo | Mono |
|---|---|---|
| E1 | 403 KB/min | 307 KB/min |
| E2 | 430 KB/min | 341 KB/min |
| E3 | 442 KB/min | 343 KB/min |

Pesan algo más que A, B y C, porque el ruido de los charles se comprime peor. Con los efectos (unos
190 KB) caben dos piezas de 1:30 en estéreo, o una de 2 minutos en estéreo y otra de 1:30 en mono.

Las preguntas:

1. ¿Cuál te gusta: E1, E2 o E3? También se pueden mezclar cosas de varias, por ejemplo el ritmo de
   E2 con el gancho de E3.
2. ¿Está bien de fondo, o la melodía tiene que oírse más (o menos)?
3. Con la música elegida, los efectos se harán con los mismos sintetizadores, para que suenen a la
   misma familia.

## 13. Parada 4c: versiones pop de la 1

De las tres muestras electrónicas gustó la 1 (E1), con un cambio: «para un juego, música de fondo;
no tan electrónica, déjalo en pop». Hay tres versiones de la 1. La composición es la misma (Mi
mayor, 90 ppm, los mismos acordes y melodías), pero con instrumentos de pop.

**Hechas como bucle de juego.** Cada versión es un bucle de 32 compases (1:25):

| Parte | Compases | Qué pasa |
|---|---|---|
| A1 | 8 | Sin melodía: solo el acompañamiento, más ligero |
| B1 | 8 | Entra la melodía |
| A2 | 8 | La otra melodía |
| B2 | 8 | La melodía y una capa más |

Después vuelve a A1. El archivo para escuchar añade los dos primeros compases de la vuelta
siguiente, con un fundido, para oír cómo empalma. En el juego el bucle se cortaría al final de B2, y
la cola de la reverb pasaría al principio para que no se note el corte.

| | Archivo | Qué suena |
|---|---|---|
| 1a | `parada4c_1a_pop_acustico.ogg` | Guitarra acústica de dedos, bajo eléctrico, escobillas y shaker, cuerdas suaves y la melodía en vibráfono. En B2, un glockenspiel muy suave dobla la melodía |
| 1b | `parada4c_1b_pop_guitarra_electrica.ogg` | Guitarra eléctrica limpia con eco (el mismo arpegio de la 1), piano eléctrico, bajo y batería suave a medio tiempo. La melodía va en piano eléctrico con glockenspiel, y en B2 entran cuerdas |
| 1c | `parada4c_1c_a_medio_camino.ogg` | La más parecida a la 1: su colchón, su arpegio y su campana, más bajos, con bajo eléctrico, batería, guitarra acústica rasgueada y vibráfono junto a la campana |

**Cómo están hechas:**

- La composición es la de la 1, nota a nota. Lo nuevo son las partes de acompañamiento, escritas
  en el script: guitarra en posturas reales de primera posición, bajo con notas de paso y batería.
- Los instrumentos de pop (guitarras, bajo, batería, piano eléctrico, cuerdas, vibráfono y
  glockenspiel) se tocan con fluidsynth y el banco MuseScore_General (licencia MIT). En la 1c, lo
  que viene de la 1 son los mismos sintetizadores de numpy.
- Pequeñas variaciones de tiempo y de fuerza, para que no suene a máquina.
- Reverb por convolución (de 1,8 a 2,4 s). Solo llevan eco la guitarra eléctrica de la 1b y el
  arpegio de la 1c.

**Comprobado:**

- Ninguna nota larga en tiempo fuerte cae fuera del acorde, salvo las tensiones habituales.
- Volumen de cada parte respecto a la mezcla, en LU:

  | | Melodía | Acompañamiento | Bajo | Batería | Fondo |
  |---|---|---|---|---|---|
  | 1a | vibráfono −5,9 | guitarra −5,4 | −5,9 | −8,4 | cuerdas −11,4 |
  | 1b | piano eléctrico −6,4 y glockenspiel −10,9 | guitarra −6,4 y piano eléctrico −8,4 | −5,9 | −7,9 | cuerdas −11,9 (solo en B2) |
  | 1c | campana −8,5 y vibráfono −9,0 | arpegio −8,0 y guitarra −8,5 | −6,0 | −8,0 | colchón −10,0 |

- Con ffmpeg (`ebur128`): −18,0 LUFS (la 1a, −18,1), picos de −3,2 a −1,7 dBTP y LRA de 3,0 a
  4,0 LU.
- Agudo (3–8 kHz respecto a 300–3000 Hz): de −18 a −15 dB, como en la 1 (−16). Queda sitio para
  los efectos.
- En el altavoz de un móvil (simulado con un paso alto fuerte en 400 Hz):
  - el bajo eléctrico se oye algo, de −12 a −15 LU (el bajo sintético de la 1 se quedaba en −20);
  - la melodía queda, como mucho, unos 3 dB por encima del acompañamiento.

**Tamaño en el juego** (el bucle de 1:25, Ogg calidad 0):

| | Estéreo | Mono |
|---|---|---|
| 1a | 614 KB | 478 KB |
| 1b | 575 KB | 444 KB |
| 1c | 584 KB | 454 KB |

Con los efectos (unos 190 KB) caben dos bucles en estéreo, por ejemplo uno para el juego normal y
otro para la Gran Estación: unos 1,4 MB de los 1,5 MB.

Las preguntas:

1. ¿Cuál te gusta: 1a, 1b o 1c?
2. ¿Algo que cambiar? Por ejemplo, el instrumento de la melodía (vibráfono, piano eléctrico o la
   campana), más o menos batería, o el tempo.
3. ¿Una sola música para todo el juego, o una segunda versión de la 1 para la Gran Estación?

## 14. Parada 5: piezas de esquí

De las versiones de la 1 gustó el estilo, con otra petición: «piensa en esquí, inspírate». Hay
tres piezas en el mismo estilo (pop, de fondo y en bucle), cada una pensada en un momento del día
en la estación. No llevan nada alpino de feria (ni acordeón, ni polca o vals, ni cencerros o cuerno
alpino): eso ya no gustó en la parada 3.

| | Archivo | Momento | Qué suena |
|---|---|---|---|
| S1 | `parada5_S1_telesilla.ogg` | Subir en el telesilla | La 1 de antes (Mi mayor, 90 ppm, los mismos acordes y melodías). Guitarra acústica de dedos, bajo eléctrico, escobillas con cascabeles, cuerdas suaves y la melodía en vibráfono, con una celesta que la dobla y deja un eco largo, como en la montaña. Debajo, un viento muy bajo, y un giro de esquís al pasar de una parte a otra |
| S2 | `parada5_S2_pista_azul.ogg` | Bajar una pista azul | Nueva, en La mayor y a 110 ppm. En la estrofa, la melodía baja en cascada (la bajada); en el estribillo sube despacio, en notas largas (el telesilla de vuelta arriba). Guitarra eléctrica con eco, acústica rasgueada en el estribillo, bajo en corcheas, piano eléctrico, vibráfono (con glockenspiel en la segunda vuelta) y batería pop con cascabeles. En las partes A, un giro de esquís por compás, alternando izquierda y derecha, como las curvas de una bajada |
| S3 | `parada5_S3_apres_ski.ogg` | Al acabar el día | Nueva, en Sol mayor y a 100 ppm, con swing. Guitarra acústica rasgueada, piano eléctrico, bajo saltarín, palmas suaves con cascabeles y la melodía en marimba; en la última parte la dobla un pizzicato de cuerdas, una octava más abajo |

**Hechas como bucle de juego**, igual que las versiones de la 1:

| | Partes | Bucle |
|---|---|---|
| S1 | A1 (sin melodía), B1, A2 y B2, de 8 compases | 32 compases, 1:25 |
| S2 | A0 (sin melodía), A1, B1, A2 y B2, de 8 compases | 40 compases, 1:27 |
| S3 | A0 (sin melodía), A1, B1 y A2, de 8 compases | 32 compases, 1:17 |

El archivo para escuchar añade los dos primeros compases de la vuelta siguiente, con un fundido,
para oír cómo empalma.

**Lo que suena a esquí:**

- **Giros de esquís:** un «fsss» de nieve que sube y baja de tono y pasa de un lado a otro, como un
  esquí al girar. Es ruido filtrado, generado con numpy.
- **Cascabeles** muy bajos en la batería: invierno y nieve, sin sonar a fiesta alpina.
- **Viento** muy bajo en la Telesilla, también de numpy.
- **La forma de la melodía** en la Pista azul: baja en la estrofa y sube despacio en el
  estribillo.
- **El eco de montaña** de la celesta en la Telesilla, y el swing y las palmas del après-ski.

Los giros y el viento son parte de la música, no efectos del juego. Si en el juego se confunden
con los efectos (por ejemplo, con el sonido de un esquiador), se pueden quitar de la música sin
tocar lo demás. Lo mismo con los cascabeles.

**Cómo están hechas:**

- Melodías, acordes y partes de acompañamiento escritos en el script, nota a nota; no copian nada.
  La Telesilla usa la composición de la 1.
- Los instrumentos se tocan con fluidsynth y el banco MuseScore_General (licencia MIT). Los giros y
  el viento salen de numpy.
- Pequeñas variaciones de tiempo y de fuerza, para que no suene a máquina. En la Après-ski, las
  corcheas van largas y cortas (swing).
- Reverb por convolución (de 1,6 a 2,2 s). El eco se oye sobre todo en la celesta de la Telesilla
  y en la guitarra eléctrica de la Pista azul.

**Comprobado:**

- Ninguna nota larga en tiempo fuerte cae fuera del acorde, salvo las tensiones habituales.
- Volumen de cada parte respecto a la mezcla, en LU:

  | | Melodía | Acompañamiento | Bajo | Batería | Fondo | Esquí |
  |---|---|---|---|---|---|---|
  | S1 | vibráfono −6,6 y celesta −9,6 | guitarra −5,1 | −5,6 | −8,6 | cuerdas −11,1 | giros −15,6 y viento −22,6 |
  | S2 | vibráfono −7,1 y glockenspiel −10,6 | guitarra eléctrica −7,6, acústica −8,6 y piano eléctrico −10,6 | −5,6 | −7,6 | cuerdas −12,1 (solo en B2) | giros −18,1 |
  | S3 | marimba −6,0 y pizzicato −10,5 | guitarra −5,5 y piano eléctrico −8,0 | −5,0 | −7,5 | — | cascabeles, dentro de la batería |

  Los giros suenan poco rato, así que su volumen se mide solo mientras suenan.
- Con ffmpeg (`ebur128`): −18,0 LUFS (la S3, −18,1), picos de −3,6 a −2,3 dBTP y LRA de 2,4 a
  4,9 LU.
- Agudo (3–8 kHz respecto a 300–3000 Hz): Telesilla −16,1 dB, Pista azul −14,6 y Après-ski −18,5,
  como las versiones de la 1 (de −18 a −15). Queda sitio para los efectos. Los cascabeles van bajos: de
  8 a 16 kHz, entre −22 y −29 dB.
- En el altavoz de un móvil (simulado con un paso alto fuerte en 400 Hz):
  - el bajo eléctrico se oye algo, de −13 a −16 LU;
  - en la Telesilla y la Après-ski, la melodía queda menos de 2 dB por encima del acompañamiento;
  - en la Pista azul queda unos 3 dB por debajo de la guitarra eléctrica, que lleva el arpegio.

**Tamaño en el juego** (solo el bucle, Ogg calidad 0):

| | Estéreo | Mono |
|---|---|---|
| S1 | 565 KB | 436 KB |
| S2 | 595 KB | 469 KB |
| S3 | 510 KB | 405 KB |

Con los efectos (unos 190 KB) caben dos piezas en estéreo, por ejemplo una para el juego normal y
otra para la Gran Estación: de 1,2 a 1,3 MB de los 1,5 MB.

Las preguntas:

1. ¿Cuál te gusta: S1 Telesilla, S2 Pista azul o S3 Après-ski? Pueden ser dos: una para el juego
   normal y otra para la Gran Estación.
2. ¿Dejo los giros de esquís y el viento dentro de la música, o los quito para que no se confundan
   con los efectos del juego?
3. ¿Y los cascabeles: así, más bajos o fuera?

## 15. Parada 6: versión dance

Las piezas de esquí eran «demasiado tranquilas»: se pidió más marcha, al estilo de una radio de
música dance. Hay una versión dance de cada una. Mantienen sus acordes y sus melodías, pero a
tempo de baile y con bombo en cada pulso. El bajo y los acordes bajan un momento con cada bombo y
vuelven a subir: es el «bombeo» típico del dance. Antes de cada parte fuerte hay una subida.

| | Archivo | Estilo | Qué suena |
|---|---|---|---|
| D1 | `parada6_D1_telesilla_house.ogg` | House melódico, 124 ppm | Las melodías de la 1. Bajo a contratiempo, colchón de supersierra (varias sierras desafinadas), pluck en semicorcheas y la campana de la 1. En la parte fuerte, acordes cortos a contratiempo y la melodía troceada en ritmo 3-3-2 |
| D2 | `parada6_D2_pista_azul_dance.ogg` | Dance de radio, 128 ppm | La estrofa que baja en cascada es el gancho de la parte fuerte, y el estribillo que sube despacio es la subida (8 compases, con redoble y el último sin bombo). Giros de esquís en cada compás de la entrada; en la parte fuerte, acordes en 3-3-2 y el bajo rodando en semicorcheas |
| D3 | `parada6_D3_apres_ski_disco.ogg` | Disco house, 122 ppm | Bajo en octavas, guitarra funky en semicorcheas, palmas, pandereta, cuerdas en los estribillos y la melodía de la Après-ski en pluck con la marimba. Las semicorcheas van un poco arrastradas |

**Hechas como bucle de juego:** 40 compases cada una (de 1:15 a 1:19).

| | Partes |
|---|---|
| D1 | Entrada (sin melodía), B1, A1 con la subida, y dos partes fuertes (B2 y A2) |
| D2 | Entrada (sin melodía), A1, B1 (la subida), y dos partes fuertes (A2 y B2) |
| D3 | Entrada (sin melodía), A1, B1 con una subida corta, A2 y B2 con todo |

Al final de cada vuelta, una bajada de ruido lleva otra vez a la entrada, que empieza con un plato.
El archivo para escuchar añade los dos primeros compases de la vuelta siguiente, con un fundido.

**Lo que suena a esquí:** el «fsss» de nieve que acaba justo en la parte fuerte (un esquí que
frena en seco), los giros de esquís de la entrada de la Pista azul y los cascabeles. Se pueden
quitar si se confunden con los efectos del juego.

**Cómo están hechas:**

- Melodías y acordes de las paradas 4b y 5, escritos en el script; no copian nada. La melodía
  troceada repite las mismas notas en el ritmo 3-3-2. Si un golpe cae en otro acorde y la nota no
  es de ese acorde, se salta.
- Con numpy: bombo, palmas, caja, charles, platos, subidas, el golpe grave, la supersierra, el
  bajo, los pluck y la campana. Con fluidsynth y el banco MuseScore_General (licencia MIT):
  cascabeles, pandereta, guitarra, cuerdas y marimba.
- El bombo lleva un golpe seco y un clic además del grave. Sin eso, en el altavoz de un móvil no
  se oía (de −26 a −30 LU respecto a la mezcla); ahora se queda en −15 a −19 LU.
- Reverb por convolución de 1,5 a 1,6 s y eco de corchea con puntillo.

**Comprobado:**

- Ninguna nota larga en tiempo fuerte cae fuera del acorde, tampoco en la melodía troceada.
- Volumen de cada parte respecto a la mezcla, en LU:

  | | Bombo | Bajo | Melodía | Acordes | Palmas | Charles | Cascabeles |
  |---|---|---|---|---|---|---|---|
  | D1 | −5,6 | −7,1 | −6,6 y −10,6 | −9,1 (cortos) y −11,1 (colchón) | −12,1 | −16,1 | −20,1 |
  | D2 | −5,6 | −6,6 | −6,1 y −10,6 | −8,6 (cortos) y −11,1 (colchón) | −11,6 | −16,1 | −20,1 |
  | D3 | −6,0 | −6,0 | −6,5 y marimba −10,0 | −10,5, guitarra −11,5 y cuerdas −11,5 | −11,5 | −16,5 | −20,0 |

- Con ffmpeg (`ebur128`): −18,0 LUFS (la D1, −18,1), picos de −5,1 a −4,0 dBTP y LRA de 3,0 a
  3,8 LU. La entrada va unos 3 LU por debajo de la parte fuerte.
- Grave (40–100 Hz respecto a 300–3000 Hz): de +1,1 a +2,4 dB, unos 6 dB más que las piezas
  tranquilas (−4,7).
- Agudo (3–8 kHz): de −14,9 a −13,8 dB, algo más brillante que las piezas tranquilas (de −18,5 a
  −14,6) pero sin pasar de −13,5. Sigue quedando sitio para los efectos.
- En el altavoz de un móvil (simulado con un paso alto fuerte en 400 Hz):
  - el bombo se queda en −15 a −19 LU y el bajo en −13 a −16 LU;
  - la melodía queda, como mucho, unos 3 dB por encima del acompañamiento.
- En mono (el altavoz de muchos móviles) pierde 0,4–0,5 dB: no se anula nada.

**Tamaño en el juego** (solo el bucle, Ogg calidad 0):

| | Estéreo | Mono |
|---|---|---|
| D1 | 598 KB | 474 KB |
| D2 | 597 KB | 472 KB |
| D3 | 603 KB | 484 KB |

Con los efectos (unos 190 KB) caben dos en estéreo: unos 1,4 MB de los 1,5 MB.

**Para no cansar.** Con tanta marcha, un bucle cansa antes. En el juego la música irá a −23 LUFS
y tendrá su ajuste de volumen. Si aun así cansa, se puede alternar con una pieza tranquila, por
ejemplo una de cada estilo.

Las preguntas:

1. ¿Cuál te gusta: D1 house melódico, D2 dance de radio o D3 disco house?
2. ¿Así de marcha, más o algo menos?
3. ¿Dejo la subida y la parte fuerte en cada vuelta, o mejor un bucle más plano, sin subida?

## 16. Parada 6b: la D1 con menos marcha

De las versiones dance gustó la D1 (Telesilla en house), con dos cambios: «menos marcha» y un
«bucle algo más plano». Como «menos» puede ser mucho o poco, hay dos versiones:

| | Archivo | Tempo | Qué suena |
|---|---|---|---|
| D1a | `parada6b_D1a_un_poco_menos.ogg` | 118 ppm | Bombo más suave, palmas suaves, charles abierto a contratiempo, bajo a contratiempo, colchón, pluck en corcheas y la melodía de la 1 en pluck y campana. En la segunda mitad entran unos acordes cortos muy suaves, un shaker y el pluck en semicorcheas |
| D1b | `parada6b_D1b_bastante_menos.ogg` | 110 ppm | Bombo redondo, chasquidos de dedos en vez de palmas, charles cerrado y shaker, pluck en corcheas y la misma melodía. Las semicorcheas van un poco arrastradas |

**Lo que se ha quitado de la D1:** la subida de ruido, el redoble, el compás sin bombo, el golpe
grave, los platos, la bajada del final y la melodía troceada en supersierra. El bajo y el colchón
siguen respirando con el bombo, pero menos.

**Un bucle más plano:**

- Cada parte solo añade o quita una capa. Entre partes suena un giro de esquís suave, cada vez de
  un lado.
- La entrada ya no se queda vacía: la campana y el pluck (más bajo) tocan solo la primera nota de
  cada compás de la melodía, como una campana lejana del telesilla.
- 40 compases: 1:21 la D1a y 1:27 la D1b.

**Comprobado:**

- Ninguna nota larga en tiempo fuerte cae fuera del acorde, tampoco en la campana de la entrada.
- Con ffmpeg (`ebur128`): −18,0 LUFS, picos de −5,2 y −3,3 dBTP, LRA de 2,7 y 2,9 LU (la D1 tenía
  3,7).
- Por partes: las que llevan melodía quedan a menos de 0,6 LU entre sí; la entrada, de 1,5 a 1,9 LU
  por debajo. En la D1, la entrada quedaba 3,5 LU por debajo de la parte fuerte.
- Volumen de cada parte respecto a la mezcla, en LU:

  | | Bombo | Bajo | Melodía | Colchón | Palmas o chasquidos | Charles | Cascabeles |
  |---|---|---|---|---|---|---|---|
  | D1a | −6,6 | −7,6 | pluck −7,9 y campana −10,1 | −10,1 | −14,6 | −18,1 | −21,1 |
  | D1b | −6,9 | −7,9 | pluck −7,7 y campana −9,4 | −9,4 | −14,9 | −18,9 | −20,9 |

- Agudo (3–8 kHz respecto a 300–3000 Hz): −16,1 y −15,3 dB, menos brillante que la D1 (−14,9).
  Grave (40–100 Hz): +0,9 y −0,1 dB (la D1, +2,0).
- En el altavoz de un móvil (simulado con un paso alto fuerte en 400 Hz):
  - el bombo se oye, de −16,7 a −18,3 LU, y el bajo, de −15,9 a −16,3 LU;
  - la melodía queda unos 3,5 dB por encima del acompañamiento.

**Tamaño en el juego** (solo el bucle, Ogg calidad 0):

| | Estéreo | Mono |
|---|---|---|
| D1a | 587 KB | 467 KB |
| D1b | 609 KB | 477 KB |

Con los efectos (unos 190 KB), una de las dos en estéreo ocupa unos 0,8 MB de los 1,5 MB.

Las preguntas:

1. ¿Cuál te gusta: D1a (un poco menos) o D1b (bastante menos)?
2. ¿Los giros de esquís entre partes y los cascabeles se quedan, o fuera?

## 17. Parada 6c: la D1a más grave

Gustó la D1a, pero se pidieron «notas algo más graves»: sonaba demasiado aguda. Lo más agudo era
la campana de la melodía, que iba una octava por encima del pluck (hasta Mi6, 1319 Hz) y tiene un
ataque brillante. Hay dos versiones. Todo lo demás es igual que en la D1a: 118 ppm, la misma
batería, el mismo bucle y los mismos volúmenes.

| | Archivo | Qué cambia |
|---|---|---|
| D1a-1 | `parada6c_D1a1_melodia_mas_grave.ogg` | La melodía, una octava más grave: la campana toca a la altura del pluck, y la nota más alta pasa de Mi6 a Mi5 (de 1319 a 659 Hz). El arpegio también va algo más grave. Sigue en Mi mayor |
| D1a-2 | `parada6c_D1a2_toda_mas_grave.ogg` | Toda la canción, una tercera mayor más grave: Do mayor en vez de Mi mayor. Bajan la melodía, la campana, el colchón, los acordes y el arpegio. El bajo se queda donde estaba, que ya iba grave |

**Comprobado:**

- Ninguna nota larga en tiempo fuerte cae fuera del acorde.
- Agudo (3–8 kHz respecto a 300–3000 Hz): la D1a tenía −16,1 dB. La D1a-1 baja a −19,0 dB, el
  cambio más claro; la D1a-2, a −16,8 dB.
- Con ffmpeg (`ebur128`): −18,0 LUFS, picos de −5,4 y −4,8 dBTP, y LRA de 2,6 y 2,4 LU. Las
  partes con melodía quedan a menos de 0,8 LU entre sí, y la entrada, unos 2 LU por debajo.
- En el altavoz de un móvil (simulado), el bombo queda entre −16,5 y −16,1 LU, y la melodía unos
  4 dB por encima del acompañamiento.

**Tamaño en el juego** (solo el bucle, Ogg calidad 0): 588 y 587 KB en estéreo, 471 y 472 KB en
mono, como la D1a.

Las preguntas:

1. ¿Cuál te gusta: D1a-1 (la melodía más grave) o D1a-2 (toda la canción más grave)?
2. ¿Así de grave, o todavía más?

**Elegida: la D1a-2**, en un bucle cuyo final empalme con el principio sin que se note.

## 18. En la app

### Fase 1: el motor

Lo del apartado 3, ya en el código (paquete `sound`). Todavía no hay archivos de sonido: la app
sigue en silencio hasta la fase 3.

- **`Moment`**: lo que pasa en el juego y puede sonar o vibrar. Los de la jugada (la Taquilla,
  comprar en cada pestaña, mejorar un remonte, el premio de un anuncio) suenan al hacerla; los
  avisos y el resumen al volver, cuando salen en pantalla. `OPEN` (abrir zona, cerrar temporada,
  estrenar estación, atrapar la nube) solo vibra: suena su aviso, sin el de comprar encima.
- **`Sound`** decide qué suena y cuándo, sin Android (se prueba en la JVM):
  - Efectos solo con «Efectos» encendido, la app delante y sin anuncio.
  - Taquilla y compras con tope: 8 por segundo y 3 a la vez como mucho.
  - Las compras seguidas (menos de 1,5 s) suben por la escala: do, re, mi y sol.
  - Los avisos grandes bajan la música 6 dB mientras suenan, y no se repiten si el mismo vuelve a
    salir antes de 3 s.
  - La música, con el foco de audio. Si otra app se lo queda, se para hasta la próxima vuelta a la
    app; si lo pierde un momento (una llamada), sigue al recuperarlo. Si al volver ya suena música
    de otra app, la del juego no arranca.
- **`AndroidAudio`**, lo que suena de verdad:
  - Efectos con SoundPool, cargados al abrir la pantalla; como mucho 8 a la vez.
  - Música con dos MediaPlayer encadenados (`setNextMediaPlayer`): cuando uno acaba, el otro
    empieza en el mismo instante. Es el plan B del apartado 3 puesto ya de entrada: con
    `setLooping` el reproductor vuelve a buscar el principio al acabar, y en algunos móviles eso
    deja un hueco.
  - Fundido de entrada de 1,2 s y de salida de 0,4 s, y la bajada de 6 dB (`MusicLevel`).
- **`Feedback`** (en la pantalla): cada momento pasa por aquí. Suena con `Sound` y vibra como
  antes, con «Vibración».
- **Ciclo de vida.** `MainActivity` crea el sonido al abrirse y lo suelta al cerrarse. En segundo
  plano se pausa todo. Las teclas de volumen mueven el multimedia.
- **Anuncios.** `AdService.showing` dice cuándo hay uno en pantalla (de
  `onAdShowedFullScreenContent` a que se cierra o falla). Mientras tanto, música y efectos se
  pausan. El volumen del anuncio no se toca.
- **La oferta** que llega con un diálogo abierto ya no asoma un instante: ni se ve ni suena.

Tests: `SoundTest` y `MusicLevelTest` (JVM), y en `GameScreenTest`, que la Taquilla, las compras,
el remonte, los hitos, los avisos y el resumen al volver suenan con lo suyo (con una salida de
sonido falsa, `FakeAudio`).

### Fase 2: los ajustes

- «Música» y «Efectos de sonido» en Ajustes, encima de «Vibración al tocar». Solo interruptores:
  el volumen va con las teclas del móvil (apartado 7).
- Encendidos por defecto. Las partidas guardadas sin estos campos los traen encendidos.
- Se guardan al momento y se conservan al reiniciar y al cerrar la temporada, como la vibración
  (`GameEngine.withSettingsOf`).
- `GameRoute` se los pasa a `Sound` al leer la partida y cada vez que cambian. Hasta entonces no
  suena nada, así que una partida con la música apagada no la oye ni un instante.

Tests: `SaveCodecTest`, `GameEngineTest`, `SeasonTest` y `GameViewModelTest` (se guardan y se
conservan), `GameScreenTest` (los interruptores) y `GameRouteTest` (llegan al sonido).

### Fase 3: los sonidos

*Ya no están en la app: el apartado 19 los cambia por grabaciones CC0 y quita estos tres scripts.
Siguen en la historia de git (commit 083d4c9), por si se quiere volver a ellos.*

Todos salían de los scripts de `tools/sound`, con Python 3, numpy y ffmpeg (Vorbis):

- `synth.py`: los instrumentos y las herramientas (filtros, reverb, mezcla, medidas y archivos).
- `music.py`: la música.
- `effects.py`: los efectos.

Desde la raíz del repo:

```bash
python3 tools/sound/music.py
```

```bash
python3 tools/sound/effects.py
```

La música tarda 2–3 minutos y los efectos, unos 15 segundos. Con las mismas semillas sale el
mismo archivo, byte a byte.

**Ficha.** Obra propia del proyecto: cada onda se calcula en el script, nota a nota (osciladores,
ruido filtrado y una reverb también calculada). No hay grabaciones, muestras ni bancos de sonidos
de nadie, ni se imita ninguna canción. Los cascabeles, que en las paradas salían de un banco de
sonidos, ahora también se calculan con numpy; miden casi igual (1–2 dB por banda). Se usan como
el resto del código de la app, sin atribuciones.

**La música:** `music_loop.ogg`, la D1a-2 de la parada 6c.

- House suave, 118 ppm, en do mayor. Son 40 compases: A0 (la entrada), B1, A1, B2 y A2. Dura
  1:21,36, que son 3 587 797 muestras, justas.
- **El empalme.** Lo que suena pasado el final (las colas de las notas, la reverb y el eco) se
  suma al principio, y al revés: la vuelta suena igual que una música que no para. Se ha
  comprobado así:
  - Dos vueltas calculadas seguidas, sin dar la vuelta, coinciden con el bucle (la diferencia
    queda 180 dB por debajo).
  - En el empalme no hay clic: el salto entre muestras, el cambio de espectro y los agudos
    quedan como en los otros 39 inicios de compás.
  - Al dar la vuelta, la música baja 2 LU: de A2, la parte más llena, a A0, la más tranquila,
    como en la versión elegida. Entre las dos suena el giro de esquís, como en los demás
    cambios de parte.
- **Volumen:** −23,1 LUFS, con el pico a −10 dBTP y un rango de 2,2 LU (casi plano).
- **Tamaño:** estéreo, Vorbis calidad 0, 592 KB.
- **Comprobación:** `python3 tools/sound/music.py --check` mide la longitud, el empalme y los
  niveles. Con `--listen archivo.ogg`, escribe tres vueltas seguidas para escuchar el empalme.

**Los efectos:** 19 archivos `sfx_*.ogg` en mono, en do mayor como la música y con sus
instrumentos (pluck, campana FM y colchón de supersierras).

- Se mide el máximo momentáneo (400 ms), porque son cortos, con el pico por debajo de −1,5 dBTP.
- Se les quitan los graves que el altavoz del móvil no da (por debajo de 120 Hz). Así lo que se
  mide es lo que se oye.
- La cola se corta cuando queda 45 dB por debajo de lo más fuerte. Los grandes acaban antes de
  que la música vuelva a subir del todo.

| Archivo | Cuándo suena | Qué es | Sonoridad | Dura | Tamaño |
|---|---|---|---|---|---|
| `sfx_tap_1…4` | La Taquilla | Mazo de madera, do y sol alternos, casi sin sala | −24 | 0,30–0,34 s | 5 KB cada uno |
| `sfx_buy_flow` | Comprar en Afluencia | Pluck y campana: do y sol, una quinta que sube | −20 | 1,04 s | 10 KB |
| `sfx_buy_slopes` | Comprar en Pistas | Campana y un roce de esquís | −20 | 1,28 s | 11 KB |
| `sfx_buy_services` | Comprar en Servicios | Mazo de madera, más cálido | −20 | 0,98 s | 7 KB |
| `sfx_buy_upgrades` | Comprar en Mejoras | Pluck cuadrado, más de máquina | −20 | 0,96 s | 9 KB |
| `sfx_buy_perk` | Una ventaja con Cristales | Las dos notas en cristal, una octava más arriba | −20 | 1,54 s | 10 KB |
| `sfx_lift` | Mejorar un remonte | El «clonc» del mecanismo y un arpegio que sube | −18 | 1,26 s | 12 KB |
| `sfx_milestone` | Un hito (×2) | Cuatro campanitas rápidas: do, mi, sol y do | −21 | 1,00 s | 9 KB |
| `sfx_reward` | El premio de un anuncio | Una subida que acaba en brillo | −18 | 1,68 s | 14 KB |
| `sfx_offer` | La oferta del día | Dos campanitas | −20 | 1,20 s | 9 KB |
| `sfx_snow` | Empieza una nevada | Copos que caen (campanas que bajan) y un soplo de viento | −18 | 2,24 s | 18 KB |
| `sfx_achievement` | Un logro | Arpegio y un acorde que florece | −16 | 2,34 s | 20 KB |
| `sfx_zone` | Zona nueva | Dos acordes (fa y do) y una frase corta | −16 | 2,52 s | 21 KB |
| `sfx_season` | Temporada nueva | Re menor, sol y do, y un golpe al llegar | −16 | 2,40 s | 22 KB |
| `sfx_station` | Estación nueva | Una subida, el acorde entero y una cascada | −16 | 2,40 s | 20 KB |
| `sfx_offline` | El resumen al volver | Un acorde suave de bienvenida | −18 | 1,88 s | 16 KB |

La sonoridad va en LUFS (máximo momentáneo). Los efectos suman 228 KB; con la música, 819 KB.

**El código.** `SoundFiles` nombra cada archivo (`R.raw.*`), y así la versión optimizada no los
quita. `SoundFilesTest` comprueba:

- que cada efecto tenga su archivo, con su nombre, y que no sobre ninguno;
- que los efectos sean mono;
- que los grandes duren lo que baja la música y acaben antes de que vuelva del todo;
- que los toques de la Taquilla acaben en 400 ms;
- que la música sea estéreo y dure 40 compases justos, a la muestra;
- que todo quepa en 1,5 MB.

**No va el ambiente** (viento y gente de la estación). Con la música dance de fondo apenas se
oiría, y sería una capa más que cansa. Si se quiere, iría bajo el interruptor de «Música»
(apartado 7).

### Fase 4: las comprobaciones

*Con los sonidos CC0, la comprobación es `python3 tools/sound/cc0.py --check` (apartado 19).*

Dos órdenes miden los archivos de la app con `ebur128` de ffmpeg, sin generarlos ni cambiarlos.
Tardan unos segundos y salen con error si algo falla:

```bash
python3 tools/sound/effects.py --check
```

```bash
python3 tools/sound/music.py --check-file
```

- **Efectos:** cada uno a medio LU de su sonoridad, con el pico por debajo de −1 dBTP. Los 19,
  bien (la tabla de la fase 3).
- **Música:**
  - 3 587 797 muestras, las justas;
  - −23,1 LUFS, con el pico a −10,0 dBTP y un rango de 2,2 LU;
  - el empalme, comparado con los otros 39 inicios de compás (en todos entra el bombo): el salto
    entre muestras queda en el percentil 72 y el cambio de espectro en 10 ms, en el 39. En
    agudos, 1,1 dB sobre la mediana: no hay clic.

**`AndroidAudioTest`** (Robolectric, con los archivos de la app; SoundPool y MediaPlayer son de
mentira, pero se ve qué se les pide):

- Un efecto no suena hasta que está cargado. Después suena una vez, con su prioridad y la
  velocidad en ×2 como mucho. Tras soltarlo, no suena nada.
- La música pide el foco, entra con un fundido y deja el segundo reproductor preparado detrás.
  Un aviso grande la baja a la mitad (6 dB) y luego vuelve. Al apagarla sale con un fundido y se
  pausa.
- Al acabar una vuelta, el segundo pasa a ser el que suena y se prepara un tercero.
- Al soltarlo se liberan los reproductores y el foco.

Lo que no se puede comprobar aquí es cómo suena en un móvil de verdad: no hay emulador ni
dispositivo. Hay que escucharlo en uno, sobre todo el empalme (a 1:21) y el volumen de los
efectos frente a la música.

### Fase 5: la APK

- La APK optimizada (R8) pesa 5,02 MB: 0,82 MB más que la anterior (4,16 MB). El tope era 1,5 MB.
- Lleva los 20 archivos de sonido sin comprimir, que es como MediaPlayer y SoundPool los leen
  del APK. R8 acorta el nombre de cada archivo, pero el recurso conserva el suyo
  (`raw/music_loop`, `raw/sfx_tap_1`…) y ninguno se queda fuera al recortar.
- Para probarla en un móvil va firmada con la clave de depuración. La de publicación sigue
  saliendo sin firmar.

## 19. Sonidos CC0

No gustaron ni la D1a-2 ni los efectos generados. Ahora todo sale de grabaciones con licencia
CC0 1.0 (dominio público): se pueden usar, cambiar y vender sin pedir permiso ni dar créditos.

### De dónde salen

La ficha de cada original (dirección, página de la licencia y huella sha256) está en
`tools/sound/sources.json`.

- **La música:** una canción de dance pop de un sello de música CC0. La página del álbum enlaza
  la licencia CC0 1.0: <https://loyaltyfreakmusic.com/music/positive-attitude/>. Se baja de su
  copia en archive.org, que también la marca CC0 y publica la huella del archivo (coincide).
- **Los efectos:** tres paquetes de sonidos para juegos de un mismo autor, en una copia de
  archive.org (<https://archive.org/details/KenneyGameAssets>): jingles cortos, sonidos de rol
  (monedas y metal) y juegos de mesa (fichas). El `license.txt` de los tres dice CC0. Otros
  paquetes de la misma copia (casino, interfaz y digital) traen un texto que deja usarlos sin
  créditos, pero no dice CC0: se han dejado fuera.
- Descartados: OpenGameArt y Free Music Archive piden a los asistentes de IA que no entren
  (apartado 10); Freesound no deja bajar con programas; y dos bancos más rechazan las descargas
  desde aquí.

### La música

**Cómo se eligió.** En el sello se miraron 12 álbumes (132 canciones) con licencia CC0, con
medidas de ffmpeg: tempo, tono, brillo, graves, volumen y cuánto varía. Se buscaba lo que salió
de las paradas: dance pop de fondo, tipo radio, con poca marcha, un bucle plano y graves. Se
descartaron las versiones de canciones conocidas y los remixes de otros autores.

La elegida es **«Street of love»**, del álbum *POSITIVE ATTITUDE !*: 120 ppm justos, do mayor, con
muchos graves y un volumen que casi no se mueve (rango de 1,2 LU en toda la canción).

**El bucle:**

- 40 compases a 120 ppm desde el 1:01,53 de la canción: 80 s, que son 3 528 000 muestras
  justas. Se buscó, entre todos los pares de compases, el inicio y el final cuyos alrededores más
  se parecen (ritmo, bandas de frecuencia y acordes).
- El último tiempo (0,5 s) se funde con el tiempo de antes del inicio. Al dar la vuelta, la
  canción sigue como seguía.
- Comprobado como el de antes, con los otros 39 inicios de compás: el salto entre muestras queda
  en el percentil 85 y el cambio de espectro en 10 ms, en el 28. En agudos, 0,7 dB sobre la
  mediana: no hay clic. Los 2 s de antes y de después del empalme miden lo mismo (−21,5 LUFS).

**Volumen.** La canción tiene muchos graves: de 40 a 200 Hz, 4 a 7 dB por encima de los medios.

- Se rebajan 4 dB por debajo de 150 Hz, para que de fondo no retumbe con auriculares.
- Por el altavoz de un móvil (de 400 Hz a 9 kHz) suena a −27 LUFS, casi como la música de antes
  (−26,4). Así los efectos quedan igual de claros sobre ella.
- Con auriculares mide −20,6 LUFS (antes, −23,1). El pico, −8,8 dBTP; el rango, 1,5 LU.
- Estéreo, Vorbis calidad 3: 920 KB.

### Los efectos

19 archivos `sfx_*.ogg` en mono, con los mismos nombres que antes.

| Archivo | Cuándo suena | Qué es | Sonoridad | Dura | Tamaño |
|---|---|---|---|---|---|
| `sfx_tap_1…4` | La Taquilla | Fichas que chocan: tres grabaciones y la primera, 2 semitonos más grave | −26 | 0,14–0,16 s | 6 KB cada uno |
| `sfx_buy_flow` | Comprar en Afluencia | Unas monedas | −20 | 0,30 s | 10 KB |
| `sfx_buy_slopes` | Comprar en Pistas | Un puñado de monedas | −20 | 0,44 s | 11 KB |
| `sfx_buy_services` | Comprar en Servicios | Las monedas de Afluencia, 3 semitonos más graves | −20 | 0,36 s | 10 KB |
| `sfx_buy_upgrades` | Comprar en Mejoras | Un clic de metal | −20 | 0,38 s | 9 KB |
| `sfx_buy_perk` | Una ventaja con Cristales | Pizzicato: sol y do | −20 | 0,58 s | 9 KB |
| `sfx_lift` | Mejorar un remonte | Un pestillo de metal y pizzicato que sube: do, re, mi y fa | −18 | 0,98 s | 13 KB |
| `sfx_milestone` | Un hito (×2) | Pizzicato: do y re | −21 | 0,62 s | 9 KB |
| `sfx_reward` | El premio de un anuncio | Pizzicato: la escala de tonos enteros que sube (suena a magia) | −18 | 0,94 s | 13 KB |
| `sfx_offer` | La oferta del día | Pizzicato: re y do | −20 | 0,62 s | 9 KB |
| `sfx_snow` | Empieza una nevada | Pizzicato: la escala de tonos enteros que baja, como los copos | −18 | 0,98 s | 13 KB |
| `sfx_achievement` | Un logro | Pizzicato: do, sol y do grave (un final) | −16 | 0,54 s | 8 KB |
| `sfx_zone` | Zona nueva | Pizzicato: do, re, mi, fa, sol y do | −16 | 1,10 s | 14 KB |
| `sfx_season` | Temporada nueva | Pizzicato: do, re, sol, fa, fa, sol y do | −16 | 1,28 s | 15 KB |
| `sfx_station` | Estación nueva | La escala que sube y el final de do, sol y do grave | −16 | 1,24 s | 16 KB |
| `sfx_offline` | El resumen al volver | Pizzicato: fa, mi, re y do, que se posa | −18 | 0,88 s | 11 KB |

La sonoridad va en LUFS (máximo momentáneo). Los efectos suman 192 KB.

- **En el tono de la música.** Los jingles se pasan a do mayor, como un disco a otra velocidad.
  Los que iban en mi♭ bajan 3 semitonos (duran un 19 % más) y los que iban en re, 2 (un 12 %).
- **Como antes:** sin graves por debajo de 120 Hz, la cola cortada cuando queda 45 dB por debajo
  y cada uno a su sonoridad, con el pico por debajo de −1,5 dBTP.
- **La Taquilla va 2 dB más baja** que el toque de antes. Un golpe de 5 ms se oye más de lo que
  mide la ventana de 400 ms. Para llegar a −26 sin pasarse de pico, el limitador le recorta la
  punta (1–2 dB en 5 ms).
- **Vorbis calidad 6.** Con menos, un golpe tan corto sale hasta 1 dB más alto o más bajo según
  cómo caiga.
- **Los avisos grandes duran menos** que antes: de 0,5 a 1,3 s, en vez de 2–2,5. La música baja
  lo que dura cada uno (`Sfx.duckMillis`) y ha vuelto del todo cuando acaba la cola.

### El script

`tools/sound/cc0.py` (Python 3, numpy y ffmpeg) sustituye a `synth.py`, `music.py` y
`effects.py`. Desde la raíz del repo:

```bash
python3 tools/sound/cc0.py
```

- Baja los originales de archive.org (unos 7 MB, a `~/.cache/skiapp-sound`) y comprueba su
  huella. Si un original cambiara, se para sin escribir nada.
- Escribe los 20 archivos de `res/raw` en menos de un minuto. Los mismos originales dan los
  mismos archivos, byte a byte.
- Con `--listen archivo.ogg`, tres vueltas del bucle seguidas para escuchar el empalme. Con
  `--wav carpeta`, un WAV de cada sonido.

```bash
python3 tools/sound/cc0.py --check
```

- Mide los archivos de la app sin tocarlos y sale con error si algo falla. Los 19 efectos, a
  medio LU de su sonoridad y con el pico por debajo de −1 dBTP. La música: la longitud, el
  volumen por el móvil, el pico y el empalme. Todo bien.

**Para cambiar de canción o de efecto:** se añade el original a `sources.json` (dirección, huella
y licencia) y se cambia `MUSIC` (canción, tempo, inicio y compases) o `EFFECTS` en `cc0.py`.

**Tests.** `SoundFilesTest` espera el bucle de 80 s (40 compases a 120 ppm) y las nuevas
duraciones de los avisos; `AndroidAudioTest`, una música de 80 s.

**Tamaño:** los 20 archivos ocupan 1,14 MB (antes, 0,82 MB). La APK optimizada pesa 5,32 MB:
1,16 MB más que sin sonidos (4,16 MB). El tope era 1,5 MB. Los sonidos siguen dentro sin
comprimir y con su nombre de recurso.
