# Tienda con dinero real

> **Estado: hecha, en modo de pruebas.** La versión de pruebas compra con una tienda de pruebas que
> no cobra nada y pregunta qué pasa con cada compra (§8). La versión de publicar usa Google Play
> Billing, pero en Play Console todavía no hay ningún producto creado. Hasta que los haya, «Comprar»
> dice que la tienda no está disponible y la oferta no sale. Lo que falta para producción está en §8
> y en [play-store.md](play-store.md).

## En resumen

- Se venden tres packs de Cristales y «Ingresos ×2 para siempre». Como mucho una vez al día sale una
  oferta: un pack con un 50 % más de Cristales.
- Los Cristales comprados solo sirven para las ventajas. No suben el bonus de ingresos ni cuentan
  para los 90 de la Gran Estación.
- **El ×2 se suma al Turbo y a la nevada:** ×4 con Turbo y ×12 con Turbo y nevada. El botón Turbo
  del HUD sigue igual.
- Quien no paga juega igual que antes: el balance y su ritmo no cambian.
- Elegidas la **tienda A** (la sección «Comprar» en Progreso, tras la tienda de ventajas) y la
  **oferta A** (un aviso arriba, como los de zona).
- **Antes de publicar:** con compras dentro de la app, Google Play enseña en la ficha la dirección
  completa de tu perfil de pagos (§8).

## 1. Productos y precios

| Producto | Tipo en Play | ID | Precio en España | Da | Cristales por euro |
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
- Cuando ya no quedan ventajas por comprar, los packs y la oferta desaparecen y «Comprar» lo dice.
  No se vende lo que ya no sirve.
- La app enseña el precio que da Play, con la moneda y el formato de cada país. Play lo calcula a
  partir del de España (en la UE, con IVA) y se puede ajustar a mano.
- Junto a los packs grandes, «+6 % más por euro» y «+32 % más por euro», calculado con los precios
  de Play del país.

## 2. Los Cristales comprados

- Van a `crystals`, los que se gastan. Nunca a `crystalsEarned`: no dan el +2 % de ingresos ni
  cuentan para los 90 Cristales de la Gran Estación. «Comprar» lo dice en una línea, bajo los packs.
- Solo sirven para la tienda de ventajas.
- La partida guarda cuántos se han comprado en total, para devolverlos al reiniciar (§4).

## 3. El ×2, el Turbo y la nevada

- El ×2 dobla los ingresos y los toques desde que se compra: jugando y con la app cerrada, en las
  dos estaciones.
- **Se suma al Turbo y a la nevada.** Es un multiplicador aparte: ×4 con el Turbo de los anuncios,
  ×6 mientras nieva y ×12 con Turbo y nevada. El botón Turbo del HUD sigue igual.
- **Dónde se ve:**
  - en «Comprar», con «✓ Comprado» en lugar del precio;
  - al tocar el dinero del HUD, en una línea «Ingresos ×2 comprado», junto al Turbo y la nevada.

  No lleva insignia fija en el HUD, porque en 360 dp ya va justo.
- «Doblar» lo ganado fuera y el +25 % de Cristales siguen igual, con su anuncio.
- Con el bot que ve todos los anuncios de Turbo, la partida entera baja a 5 h 49 min, un tercio de
  la de quien no paga (§6).

## 4. Cerrar temporada, reiniciar y reinstalar

| | Cerrar temporada o estrenar la Gran Estación | Reiniciar partida | Reinstalar o cambiar de móvil |
|---|---|---|---|
| El ×2 | Se queda | Se queda | Vuelve: la app se lo pregunta a Play al abrirse, y «Restaurar compras» lo vuelve a pedir |
| Cristales comprados | Se quedan, como los ganados | Vuelven todos, también los gastados, porque las ventajas compradas con ellos se pierden | Solo con la copia de seguridad de Android: Play no devuelve los consumibles |
| Compras ya dadas | Se quedan | Se quedan | Con la copia de seguridad |

- El ×2 no se pierde nunca: ni al cerrar temporada, ni al mudarse, ni al reiniciar.
- Si hay algo comprado, el aviso de reiniciar lo dice: «Se conservan los ajustes, el ×2 y los
  Cristales que hayas comprado».
- Sin servidor no se pueden detectar los reembolsos. Si alguien devuelve el ×2, se le queda. Se
  acepta, por ser un juego para un solo jugador.

## 5. Ofertas

**Qué ofrecen.** «120 Cristales por 2,99 €», un 50 % más que el Saco. Es un producto aparte en Play.
No lleva cuenta atrás ni precio tachado: dice lo que da de más.

**Cuándo sale.** Tiene que cumplirse todo:

1. Han pasado 30 min de juego en total (la estadística «Tiempo de juego»). Nunca antes.
2. Ya se ha abierto la Cumbre alguna vez (su logro). Hasta entonces, el jugador no sabe para qué
   sirven los Cristales.
3. Quedan ventajas por comprar.
4. Hoy no ha salido otra. Se guarda el día del calendario del móvil.
5. Play ha dado su precio. Sin conexión no sale.
6. Es un momento tranquilo: al volver a la app (tras cerrar «Mientras no estabas…», si sale) o al
   empezar una temporada. Nunca:
   - con una hoja o un diálogo abiertos: si llega su momento con uno abierto, el aviso se salta,
     pero la oferta queda en «Comprar»;
   - en los 10 s siguientes a una compra, del juego o con dinero real;
   - mientras se paga en Play.

**Cómo se ve.** Un aviso arriba, como los de zona, con «Ver» y ✕, los dos de 48 dp.

- Se va solo a los 10 s.
- No tapa el panel de compras, así que no puede cortar una compra.
- «Ver» abre Progreso ya en la sección «Comprar». Allí la oferta sigue hasta medianoche.

Cambiar la hora del móvil puede adelantar la oferta siguiente. Se acepta, como con el progreso
offline: es un juego para un solo jugador.

## 6. Ritmo medido con el bot

**Cómo se mide.** Con el bot de `PacingFullGameTest`, que juega la partida entera sin parar. Lo
único que cambia es lo que compra en su primer cierre de temporada, con las mismas funciones del
motor que usa la app. El test `el que paga va mas rapido sin saltarse el juego` (con `-Ppacing`)
juega las filas marcadas con ✓; las otras dos se han medido con el mismo bot. El test comprueba que:

- todos llegan a todo, también a las diez temporadas del logro;
- el ×2 acaba entre un 30 % y un 50 % antes que sin pagar, y nunca antes que con el Turbo siempre
  activo;
- el Saco acaba como mucho un 20 % antes;
- el ×2 con Turbo llega antes que nadie.

**Partida seguida**

| Bot | Primer cierre | Gran Estación | Sus Picos, en la 1.ª temporada allí | Todo completo |
|---|---:|---:|---:|---:|
| ✓ Sin pagar (igual que antes) | 2 h 50 min | 6 h 39 min | 2 h 20 min | 18 h 8 min |
| Puñado (25) en el primer cierre | 2 h 50 min | 6 h 37 min | 2 h 3 min | 17 h 53 min (−1 %) |
| ✓ Saco (80) en el primer cierre | 2 h 50 min | 6 h 5 min | 2 h 0 min | 15 h 59 min (−12 %) |
| Cofre (200) en el primer cierre | 2 h 50 min | 5 h 52 min | 2 h 0 min | 15 h 40 min (−14 %) |
| ✓ ×2 en el primer cierre | 2 h 50 min | 4 h 42 min | 1 h 10 min | 10 h 50 min (−40 %) |
| ✓ Sin pagar, Turbo siempre (anuncios) | 1 h 37 min | 3 h 29 min | 1 h 11 min | 9 h 37 min (−47 %) |
| ✓ ×2 y Turbo siempre | 1 h 37 min | 2 h 34 min | 39 min | 5 h 49 min (−68 %) |

**Por sesiones** (días desde que se empieza hasta tenerlo todo), con el bot por sesiones de
[balance.md](balance.md), sin anuncios:

| Jugador | Sin pagar | Saco (80) en el primer cierre | ×2 en el primer cierre |
|---|---:|---:|---:|
| 4 × 10 min al día (8, 13, 18 y 22 h) | 11,0 días | 11,0 días | 9,0 días (−18 %) |
| 2 × 5 min al día (8 y 21 h) | 27,5 días | 27,0 días (−2 %) | 23,5 días (−15 %) |

Horas de juego hasta tenerlo todo, en el mismo orden: 7 h 20 min, 7 h 20 min y 6 h con 4 × 10 min;
4 h 35 min, 4 h 30 min y 3 h 55 min con 2 × 5 min.

Qué dicen las cifras:

- **Quien no paga no nota nada.** El bot sin pagar da lo mismo que antes de la tienda, al minuto.
- **Un pack solo adelanta las ventajas.** El Cofre completa la tienda de ventajas a las 12 h 8 min
  en vez de a las 18 h 8 min. La partida entera solo acaba un 14 % antes, porque el final también
  pide logros (300 Cristales ganados, diez temporadas) que los Cristales comprados no adelantan.
- **El ×2 es lo que más cambia el ritmo.** Juega como el Turbo siempre activo, pero desde el primer
  cierre y sin anuncios.
- **El ×2 con el Turbo es lo más rápido:** 5 h 49 min, un tercio de la partida de quien no paga.
  Es lo que se ha elegido: quien paga y además ve los anuncios nota las dos cosas.
- **Por sesiones cambia menos.** El ×2 ahorra 2 de los 11 días y 4 de los 27,5; el Saco, nada con
  4 × 10 min y medio día con 2 × 5 min. Ahí manda el progreso offline, que tiene tope de horas, y
  hacen falta sesiones para gastar y cerrar temporadas.

## 7. Cómo se ve

**«Comprar», abierta desde el «Ver» de la oferta.** La oferta de hoy va arriba; después, el ×2, los
packs con su línea sobre los Cristales comprados y «Restaurar compras». Bajo los botones sale una
línea con lo que ha pasado con la última compra: «¡Gracias! Has recibido: +80 Cristales.», «El
pago está pendiente…», «No se ha podido completar la compra…». El lector de pantalla la lee en
cuanto aparece, y cada botón dice qué compra y por cuánto («Comprar 80 Cristales por 2,99 €»).

![«Comprar» en Progreso, con la oferta de hoy arriba](img/tienda/comprar.png)

**El aviso de la oferta**, como los de zona, con «Ver» y ✕:

![El aviso de la oferta sobre la montaña](img/tienda/aviso_oferta.png)

**La versión de pruebas** pregunta qué pasa con cada compra. No se cobra nada:

![La ventana de la tienda de pruebas: se paga bien, queda pendiente, da error o se cancela](img/tienda/compra_prueba.png)

Las maquetas de las tres opciones que se compararon antes de elegir siguen en
[img/tienda/tienda.png](img/tienda/tienda.png) y [img/tienda/oferta.png](img/tienda/oferta.png).

## 8. Cómo está hecho y qué queda para producción

**En la app**

- Paquete `billing/`, como `ads/`:
  - `Store`, la interfaz: los productos con el precio de Play, comprar, las compras sin consumir,
    consumir y confirmar;
  - `PlayStore`, con Google Play Billing Library 9.1.0 (`billing-ktx`), la estable más reciente
    (junio de 2026). Es la única dependencia nueva;
  - `FakeStore`, para los tests y para la versión de pruebas. En la versión de pruebas pregunta
    qué pasa con cada compra (se paga bien, queda pendiente, da error o se cancela). Una compra
    pendiente se paga la próxima vez que la app pregunta a la tienda: al volver a la app o con
    «Restaurar compras».
- Funciones puras en el motor (`engine/Shop.kt`):
  - una compra se da una sola vez: los tokens ya dados se guardan en la partida;
  - una compra pendiente no da nada hasta que se paga;
  - un producto que esta versión no conoce no se toca;
  - el ×2 no se pierde: si Play dice que es suyo, lo es.
- El orden al comprar:
  1. Play dice que está pagada.
  2. El motor la da.
  3. La partida se guarda en el momento, sin esperar al guardado de cada 10 s.
  4. Los packs se consumen y el ×2 se confirma («acknowledge»).

  Si no se puede guardar, no se consume nada. Si la app se cierra en medio, Play vuelve a dar la
  compra al abrirla y el token evita darla dos veces.
- Se pregunta a Play por lo comprado al volver a la app y con «Restaurar compras». Lo que llega al
  volver a la app, o un pago pendiente que se completa, sale en un aviso: «Ha llegado tu compra:
  +80 Cristales».
- Tests:
  - `ShopTest`: dar, no repetir, pendientes, restaurar, el ×2 con Turbo y nevada (también con la
    app cerrada), reiniciar y las reglas de la oferta;
  - `GameViewModelTest`: el ×2 al abrir, pendiente y luego pagado, no consumir sin guardar,
    restaurar y sin conexión, y la oferta una vez al día;
  - `ShopScreenTest` (con `-PuiTests`): la interfaz con la tienda de pruebas;
  - `PacingFullGameTest` (con `-Ppacing`): el bot que paga y el que no (§6).

**Para producción.** Los pasos están en [play-store.md](play-store.md) y no se hacen hasta que lo
digas:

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
