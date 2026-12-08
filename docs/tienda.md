# Tienda con dinero real (propuesta)

> **Estado: propuesta para elegir.** No hay nada hecho en la app ni creado en Play Console. Los
> precios son orientativos. Las cifras de ritmo (§6) salen de un bot de pruebas y se volverán a
> medir con la tienda de verdad en la fase 4.

## En resumen

- Se venden tres packs de Cristales y «Ingresos ×2 para siempre». Como mucho una vez al día sale una
  oferta: un pack con un 50 % más de Cristales.
- Los Cristales comprados solo sirven para las ventajas. No suben el bonus de ingresos ni cuentan
  para los 90 de la Gran Estación.
- El ×2 es un Turbo que no se acaba, sin anuncios. No se suma al Turbo de los anuncios.
- Quien no paga juega igual que ahora: el balance y su ritmo no cambian.
- Recomendación: **tienda A** (una sección «Comprar» al final de Progreso) y **oferta A** (un aviso
  arriba, como los de zona). Maquetas en §7.
- **Antes de publicar:** con compras dentro de la app, Google Play enseña en la ficha la dirección
  completa de tu perfil de pagos (§8).

## 1. Productos y precios

| Producto | Tipo en Play | ID | Precio orientativo | Da | Cristales por euro |
|---|---|---|---:|---|---:|
| Puñado de Cristales | consumible | `cristales_25` | 0,99 € | 25 Cristales | 25 |
| Saco de Cristales | consumible | `cristales_80` | 2,99 € | 80 Cristales | 27 |
| Cofre de Cristales | consumible | `cristales_200` | 5,99 € | 200 Cristales | 33 |
| Oferta del día (§5) | consumible | `cristales_oferta` | 2,99 € | 120 Cristales (+50 % sobre el Saco) | 40 |
| Ingresos ×2 para siempre | no consumible | `ingresos_x2` | 4,99 € | ×2 a los ingresos y a los toques | — |

Por qué estos tamaños:

- Una temporada da unos 25 Cristales en la primera estación y unos 48 en la Gran Estación. El
  Puñado es una temporada de la primera estación.
- Las 8 ventajas cuestan 415 Cristales, de 5 a 150. El Saco compra de golpe las cuatro primeras
  (65) y el Cofre, las seis primeras (165).
- El gasto tiene techo, porque los Cristales no sirven para nada más. Comprar todas las ventajas
  solo con packs serían 2 Cofres y un Puñado: 12,97 €.
- Cuando ya no quedan ventajas por comprar, los packs y las ofertas desaparecen. No se vende lo
  que ya no sirve.
- Play pone el precio de cada país a partir del de España (en la UE, con IVA). Se puede ajustar a
  mano.

## 2. Los Cristales comprados

- Van a `crystals`, los que se gastan. Nunca a `crystalsEarned`: no dan el +2 % de ingresos ni
  cuentan para los 90 Cristales de la Gran Estación. La tienda lo dice en una línea, bajo los packs.
- Solo sirven para la tienda de ventajas.
- La partida guarda cuántos se han comprado en total, para devolverlos al reiniciar (§4).

## 3. El ×2, el Turbo y la nevada

- El ×2 dobla los ingresos y los toques desde que se compra: jugando y con la app cerrada, en las
  dos estaciones.
- **Recomendado: no se suma al Turbo.** Es un Turbo que no se acaba. Con el ×2, el botón Turbo del
  HUD desaparece y junto a los ingresos sale «×2», como sale «×3» cuando nieva. El Turbo que
  quedara ya no hace falta.
- **Con la nevada:** el ×3 va encima, ×6 mientras nieva. Es lo mismo que hoy dan el Turbo y la
  nevada juntos.
- «Doblar» lo ganado fuera y el +25 % de Cristales siguen igual, con su anuncio.
- **Alternativa: que se sume al Turbo.** Daría ×4 con Turbo y ×12 con Turbo y nevada. Con el bot
  que ve todos los anuncios de Turbo, la partida entera baja a 5 h 49 min (§6), un tercio de la de
  quien no paga. Vende mejor, pero le acorta mucho el juego a quien más lo disfruta. Sin sumarse,
  nadie va más deprisa que el bot del «Turbo siempre activo», que el balance ya da por bueno.

## 4. Cerrar temporada, reiniciar y reinstalar

| | Cerrar temporada o estrenar la Gran Estación | Reiniciar partida | Reinstalar o cambiar de móvil |
|---|---|---|---|
| El ×2 | Se queda | Se queda | Vuelve: la app se lo pregunta a Play al abrirse, y «Restaurar compras» lo vuelve a pedir |
| Cristales comprados | Se quedan, como los ganados | Vuelven todos, también los gastados, porque las ventajas compradas con ellos se pierden | Solo con la copia de seguridad de Android: Play no devuelve los consumibles |
| Compras ya dadas | Se quedan | Se quedan | Con la copia de seguridad |

- El ×2 no se pierde nunca: ni al cerrar temporada, ni al mudarse, ni al reiniciar.
- El aviso de reiniciar lo dirá: «Se conservan los ajustes, el ×2 y los Cristales que hayas
  comprado».
- Sin servidor no se pueden detectar los reembolsos. Si alguien devuelve el ×2, se le queda. Se
  acepta, por ser un juego para un solo jugador.

## 5. Ofertas

**Qué ofrecen.** «120 Cristales por 2,99 €», un 50 % más que el Saco. Es un producto aparte en Play.
No lleva cuenta atrás ni precio tachado: dice lo que da de más.

**Cuándo sale.** Tiene que cumplirse todo:

1. Han pasado 30 min de juego en total (la estadística «Tiempo de juego»). Nunca antes.
2. Ya se ha abierto la Cumbre alguna vez. Hasta entonces, el jugador no sabe para qué sirven los
   Cristales.
3. Quedan ventajas por comprar.
4. Hoy no ha salido otra. Se guarda el día del calendario del móvil.
5. Es un momento tranquilo: al volver a la app (tras cerrar «Mientras no estabas…») o al empezar
   una temporada. Nunca:
   - con una hoja o un diálogo abiertos;
   - en los 10 s siguientes a una compra;
   - mientras se paga en Play.

**Cómo se ve (opción A).** Un aviso arriba, como los de zona, con «Ver» y ✕, los dos de 48 dp.

- Se va solo a los 10 s.
- No tapa el panel de compras, así que no puede cortar una compra.
- «Ver» abre Progreso en la sección «Comprar». Allí la oferta sigue hasta medianoche.

Cambiar la hora del móvil puede adelantar la oferta siguiente. Se acepta, como con el progreso
offline: es un juego para un solo jugador.

## 6. Ritmo medido con el bot

**Cómo se ha medido.** Con el bot de `PacingFullGameTest`, que juega la partida entera sin parar.
Lo único que cambia es lo que compra en su primer cierre de temporada:

- el ×2, como un Turbo que no se acaba;
- un pack, como Cristales que se suman a los que se gastan;
- el ×2 sumado al Turbo, como un multiplicador aparte, con el bot que ve todos los anuncios de
  Turbo.

Para las sesiones se ha usado el bot de la revisión. Toca 0,5 veces por segundo, coge la mitad de
las nubes, decide cada 20 s y compra la mejora de horas offline antes de irse.

**Partida seguida**

| Bot | Primer cierre | Gran Estación | Sus Picos, en la 1.ª temporada allí | Todo completo |
|---|---:|---:|---:|---:|
| Sin pagar (igual que ahora) | 2 h 50 min | 6 h 39 min | 2 h 20 min | 18 h 8 min |
| Puñado (25) en el primer cierre | 2 h 50 min | 6 h 37 min | 2 h 3 min | 17 h 53 min (−1 %) |
| Saco (80) en el primer cierre | 2 h 50 min | 6 h 5 min | 2 h 0 min | 15 h 59 min (−12 %) |
| Cofre (200) en el primer cierre | 2 h 50 min | 5 h 52 min | 2 h 0 min | 15 h 40 min (−14 %) |
| ×2 en el primer cierre | 2 h 50 min | 4 h 42 min | 1 h 10 min | 10 h 50 min (−40 %) |
| Sin pagar, Turbo siempre (anuncios) | 1 h 37 min | 3 h 29 min | 1 h 11 min | 9 h 37 min (−47 %) |
| ×2 sumado al Turbo siempre (alternativa) | 1 h 37 min | 2 h 34 min | 39 min | 5 h 49 min (−68 %) |

**Por sesiones** (días desde que se empieza hasta tenerlo todo)

| Jugador | Sin pagar | Saco (80) en el primer cierre | ×2 en el primer cierre |
|---|---:|---:|---:|
| 4 × 10 min al día (8, 13, 18 y 22 h) | 13,0 días | 12,0 días | 10,6 días |
| 2 × 5 min al día (8 y 21 h) | 31,0 días | 29,5 días | 26,0 días |

Horas de juego hasta tenerlo todo, en el mismo orden: 8 h 40 min, 8 h y 7 h 10 min con 4 × 10 min;
5 h 10 min, 4 h 55 min y 4 h 20 min con 2 × 5 min.

Qué dicen las cifras:

- **Quien no paga no nota nada.** El bot sin pagar da lo mismo que el test de ritmo de ahora, al
  minuto.
- **Un pack solo adelanta las ventajas.** El Cofre completa la tienda a las 12 h 8 min en vez de a
  las 18 h 8 min. La partida entera solo acaba un 14 % antes, porque el final también pide logros
  (300 Cristales ganados, diez temporadas) que los Cristales comprados no adelantan.
- **El ×2 es lo que más cambia el ritmo.** Juega como el Turbo siempre activo, pero desde el primer
  cierre y sin anuncios. Queda por debajo de lo que el balance ya acepta para quien ve todos los
  anuncios.
- **Por sesiones cambia menos.** El ×2 ahorra 2,4 de los 13 días y 5 de los 31; el Saco, 1 y 1,5
  días. Ahí manda el progreso offline, que tiene tope de horas, y hacen falta sesiones para gastar
  y cerrar temporadas.

## 7. Maquetas

Capturas de la app con las piezas nuevas, hechas con el motor y los estilos reales. La segunda
captura de las opciones B y C es la misma opción, un paso después.

**La tienda**

![Tienda: A, sección en Progreso; B, botón en el HUD y hoja propia; C, repartida](img/tienda/tienda.png)

- **A. Sección «Comprar» al final de Progreso (recomendada).** Está junto a la tienda de ventajas,
  donde ya se miran los Cristales, y el HUD no cambia. La oferta lleva a ella.
- **B. Botón en el HUD y hoja «Tienda».** Es la más visible y la más habitual en otros juegos. Añade
  un cuarto botón al HUD, que en 360 dp ya va justo.
- **C. Repartida donde hace falta.** El ×2 va junto al bonus de ingresos y los packs salen cuando
  faltan Cristales para una ventaja. Es muy oportuna, pero la tienda queda en dos sitios.

**La oferta**

![Oferta: A, aviso arriba; B, insignia en Progreso; C, píldora en la montaña](img/tienda/oferta.png)

- **A. Aviso arriba, como los de zona (recomendada).** Se ve sin buscarla, se cierra con un toque
  y no toca el panel de compras.
- **B. Insignia en el botón de Progreso y tarjeta dentro.** No tapa nada, pero solo la ve quien abre
  Progreso. La tarjeta sale igual en la opción A, durante el resto del día.
- **C. Píldora en la montaña.** Ocupa poco, pero hay que tocarla para saber qué es.

## 8. Cómo se haría (fase 4) y qué queda para producción

**En la app**

- Paquete `billing/`, como `ads/`:
  - una interfaz `Store`: productos con el precio de Play, comprar, compras pendientes y
    restaurar;
  - `PlayStore`, con Google Play Billing Library 9.1.0, la estable más reciente (junio de 2026);
  - `FakeStore`, para los tests y para el APK de pruebas. Al comprar, el APK de pruebas pregunta
    qué pasa: correcta, cancelada, pendiente o error.
- Funciones puras en el motor:
  - una compra se da una sola vez: los tokens ya dados se guardan en la partida;
  - una compra pendiente no da nada hasta que se paga.
- El orden al comprar:
  1. Play dice que está pagada.
  2. El motor la da.
  3. La partida se guarda.
  4. Los packs se consumen y el ×2 se confirma («acknowledge»).

  Si la app se cierra en medio, Play vuelve a dar la compra al abrirla y el token evita darla dos
  veces.
- Se restaura al abrir la app y con «Restaurar compras».
- Tests:
  - dar, no repetir, pendientes y restaurar;
  - la interfaz con la tienda falsa;
  - con `-Ppacing`, el bot que paga y el que no.

**Para producción.** Se apunta en `play-store.md` y no se hace hasta que lo digas:

- Crear los cinco productos en Play Console, con estos ID y precios, y el perfil de pagos (la
  cuenta de comerciante).
- **La dirección pública.** Las cuentas con apps de pago o compras dentro de la app tienen que
  enseñar en Google Play la dirección completa de su perfil de pagos. Es una norma de protección
  del consumidor ([ayuda de Play Console](https://support.google.com/googleplay/android-developer/answer/13634081)).
  Con una cuenta personal, esa dirección es la tuya. Según la prensa, desde el 1 de marzo de 2027
  las cuentas personales que se declaren comerciantes enseñarán también un teléfono, y todas las
  cuentas tienen que declarar si lo son antes del 1 de febrero de 2027. Comprobarlo en Play Console
  antes de publicar.
- Probar con testers de licencia en una prueba cerrada.
- El cuestionario de clasificación: la ficha dirá que hay compras dentro del juego. No hay compras
  al azar (cajas de botín).
- Seguridad de los datos: Google Play cobra y la app solo guarda en el móvil el token de cada
  compra.
- La política de privacidad: añadir las compras.

Fuentes: [novedades de Play Billing Library](https://developer.android.com/google/play/billing/release-notes),
la [ayuda de Play Console sobre los datos del desarrollador](https://support.google.com/googleplay/android-developer/answer/13634081),
la de las [cuentas personales](https://support.google.com/googleplay/android-developer/answer/13628312),
[Android Authority](https://androidauthority.com/google-forcing-developers-publish-addresses-online-3739622)
y [PBX Science](https://pbxscience.com/?p=26297), sobre los cambios de 2027.
