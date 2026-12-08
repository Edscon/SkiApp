# Mejora visual 2

**Estado:** terminada. Elegido en la parada (apartado 4): pistas B, remontes A, esquiadores B,
montaña B, plaza B y vida A. Hecho en las fases 1 a 4 y repasado en la 5 (apartado 5). Después,
las pistas han vuelto a ser como antes (al final del apartado 5). Las capturas de después están en
`docs/img/visual2/despues/`.

Objetivo: que la estación se vea más bonita y más viva, en las dos estaciones y en todas las zonas
(las pistas, los remontes y teleféricos, los esquiadores, la montaña y el pueblo), sin perder la
estética plana y clara y sin que el juego cambie.

No se cambia sin preguntar:

- Nada de casetas, estaciones con tejado, arcos ni vallas en la cola: cada remonte tiene un
  cuadradito en cada punta.
- La Taquilla y los servicios son rectángulos redondeados con su icono, sin tejado.
- Los esquiadores son puntos.
- La cola es el indicador de saturación: esperan en zigzag y se ponen naranjas a los 8 s y rojos a
  los 14 s.
- La dificultad se lee también sin color, por el símbolo de la señal (● ■ ▲ ◆ ★).

## 1. Capturas de antes

Están en `docs/img/visual2/antes/`, en una carpeta por móvil: `360x640/` (pequeño) y `392x850/`.

- `01_inicio.png` … `12_teleferico_cola.png`: las 12 situaciones de `MountainScreenshotTest`. Solo
  la montaña, del tamaño que tiene en ese móvil entre el HUD y el panel: 360 × 278 dp y
  392 × 425 dp. Van a 2x, así que se pueden ver al 200 %.
- `zoom_12_teleferico_cola.png`: la entrada del teleférico del Valle con su cola, 150 dp de ancho.
- `galeria/`: las 20 capturas de la galería del README, a 1x, con el HUD y el panel.

En el móvil no se dibuja lo seleccionado: abriría su ficha encima de la montaña. El halo se ve en
`MountainScreenshotTest`.

Las saca `PhoneShotsTest`, que dibuja la pantalla entera con la partida quieta y guarda la pantalla
(`movil_*.png`) y la montaña (`montana_*.png`); la galería, `GameScreenTest` y `ShopScreenTest`. Con
`-Pscreen` (`ScreenSizeRule`), los tests de capturas se dibujan a otro tamaño y guardan en
`app/screenshots/<tamaño>/`:

```bash
./gradlew :app:testDebugUnitTest -PuiTests --tests 'com.skiapp.ui.PhoneShotsTest' --tests 'com.skiapp.ui.GameScreenTest' --tests 'com.skiapp.ui.ShopScreenTest'
```

```bash
./gradlew :app:testDebugUnitTest -PuiTests -Pscreen=w360dp-h640dp --tests 'com.skiapp.ui.PhoneShotsTest' --tests 'com.skiapp.ui.GameScreenTest' --tests 'com.skiapp.ui.ShopScreenTest'
```

Las de después (fase 5) están en `docs/img/visual2/despues/`, con los mismos nombres.

## 2. Rendimiento de partida

Medido en la JVM con la estación más grande (la Gran Estación con los Picos, 389 puntos), en el
lienzo de la montaña de un móvil de 392 × 850 (392 × 425 dp, a 2x). Lo mide `RenderCostTest`
(nuevo), que se queda con la mejor de tres rondas de 200 frames:

| Medida | Antes |
|---|---|
| `sim.step`, un paso de los puntos | 24–25 µs (13 µs en `SkierSimTest`, sin Robolectric) |
| `renderer.draw` grabado: lo que hace el hilo principal, lo que mide su traza en el móvil | 316–324 µs |
| `renderer.draw` pintado en la CPU (en el móvil lo pinta la GPU en otro hilo) | 6,1–6,3 ms |
| Bytes creados en cada frame | `sim.step`: 0. `renderer.draw`: unos 290 |
| `prewarm`, al abrir la pantalla | 19 ms |

Los 290 bytes por frame no son del renderer: el `VectorPainter` de Compose crea unos 65 bytes cada
vez que pinta un icono de edificio (se midió aparte, llamada a llamada). El código del renderer no
crea ningún objeto en cada frame.

Si una opción sube el grabado o el pintado más de un 25 % (pasar de unos 400 µs o de 7,8 ms), se
pregunta antes.

## 3. Diagnóstico por área

Mirado a 360 dp (a 1x, como en el móvil) y al 200 %. Los contrastes son entre colores lisos (WCAG).

| Área | Qué se ve | Qué falla o qué falta | Qué propongo | Coste | Riesgo |
|---|---|---|---|---|---|
| **Pistas** | Cintas de color liso (al 88 %) con un borde blanco fino, más estrechas en los extremos. La señal de salida con su símbolo. El snowpark, morado con tres rampas. Las que faltan, en discontinuo. | **En las negras no se ven los esquiadores:** punto azul marino sobre cinta negra, 1,3:1 (en las verdes, 4,9:1; en el snowpark, 3,1:1). Las cintas son tubos de color planos, sin nieve ni volumen: con muchas pistas, a 360 dp, la montaña parece un manojo de cables gruesos. Nada distingue una negra salvo el color. | Cinta más clara (nieve con un tinte de su color) con el borde de su color. O bien el color de ahora con el borde de bajada más oscuro, para dar volumen. Marcas de pisapistas muy tenues a lo largo (con la «Máquina pisapistas»). Baches en las negras. | S (color y borde); M (marcas y baches) | Puntos: ninguno, la geometría no cambia (`SlopeLookTest` sigue igual). Rendimiento: un trazo más por pista. |
| **Remontes y teleféricos** | Cable recto con torres (poste y brazo) y un cuadradito en cada punta. Cinta: banda gris clara con marcas blancas. Telesquí: perchas en T. Telesilla: una barra por silla. Telecabina: cabina blanca con una cabeza por pasajero. Teleférico: doble cable y cabina roja con franja de ventanas. | **La cinta construida se ve menos que un remonte sin construir** (1,5:1 frente a 1,9:1 sobre la nieve): en la primera pantalla, tu único remonte parece un plano. Las sillas de 4 y 6 plazas son barras de unos 14 y 20 dp: a 360 dp el remonte parece una escalera. **El rojo del teleférico es el mismo de las pistas rojas** (#D64545): en el Glaciar y los Picos se funden. Las torres casi no se ven y el cable es una regla. | Cinta con borde oscuro y rodillos. Sillas con asiento y respaldo finos, con forma de silla. Teleférico de otro color o con borde blanco. Cable con una comba leve. Torres algo más marcadas. | S (cinta, sillas y colores); M–L (comba) | Formas y colores: ninguno para los puntos (las sillas siguen en su sitio y `LiftLookTest` mide que no se pisan). La comba sí: los pasajeros van por la recta del cable, y la curva tendría que ir a la simulación y a `DotRules`. |
| **Esquiadores** | Puntos azul marino de 4,5 dp. Bajan por su carril con un vaivén, más deprisa en las negras que en las verdes, y cada uno ±20 %. En la cola, naranjas a los 8 s y rojos a los 14 s. | No se ven en las negras (ver Pistas). Todos iguales: a 360 dp la montaña parece salpicada de pimienta. El vaivén es suave y a ese tamaño no se lee como eses. | Chaquetas de 4 o 5 colores que no se confundan con el naranja ni el rojo de la cola (en la cola, todos pasan al color de la espera). Eses según la dificultad: anchas y lentas en las verdes, cortas en las negras, sin salir de la cinta. Una huella corta que se borra, o una sombra mínima. | S (colores y eses); M (huella) | Eses: bajo si el vaivén no pasa del ancho de la cinta (`DotRules` lo mide). Huella o sombra: un círculo más por punto (hasta 400), a medir. |
| **Montaña y relieve** | Cielo liso, montañas del fondo, montaña blanca con una sombra a un lado, colina delante, lago y glaciar en azul pálido, pinos de tres tamaños. | Todo muy pálido y sin luz: nieve sobre cielo 1,13:1; montañas del fondo sobre cielo, 1,12:1; glaciar sobre nieve, 1,16:1. Las cimas no tienen roca. Al empezar, la montaña casi no se distingue del cielo. | Cielo en degradado y montañas del fondo en dos tonos. Luz de un lado: la ladera en sombra algo más marcada. Crestas y rocas en las cimas (formas fijas en los mapas, lejos de pistas y remontes). Pinos con algo de nieve. El glaciar con su azul. | S (colores y degradado); M (rocas: formas nuevas en los dos mapas y su test) | Puntos: ninguno, es fondo. Las formas nuevas necesitan un test como `PineRules` para no pisar pistas ni remontes. Rendimiento: el degradado se crea una vez. |
| **Pueblo y plaza** | Franja gris clara con el paseo y los caminos que bajan del final de las pistas. Los edificios, rectángulos de su color con el icono; la Taquilla, naranja. | Plana: entre la montaña y la plaza hay una línea gris, y los caminos casi no se ven. **A 360 × 640, el rótulo «Zona media · 100 K €» sale cortado por arriba y el aviso de cuello de botella le tapa la mitad derecha** (a 392 × 850, no). | Un borde de nieve entre la montaña y la plaza, y la plaza de nieve pisada. Una sombra corta bajo cada edificio. El rótulo de la zona, siempre dentro de la montaña y apartado del aviso, como ya hace la leyenda. | S | `BaseLookTest` vigila los márgenes de los edificios: la sombra va dentro de su sitio. El rótulo se toca donde se dibuja (`MountainTouchTest`). |
| **Animación y vida** | Se mueven los puntos, las sillas y las marcas de la cinta; la pista saturada late en rojo, como la cola; la Taquilla rebota con «+5 €»; la llegada a la Gran Estación tiene destello y bajada; hay nevada y nube. | Al comprar un remonte o una pista aparece de golpe, sin nada que lo celebre. Las mejoras que en una estación de verdad se ven (pisapistas, cañones de nieve) no se ven en la montaña. | Un destello sobre lo comprado. La pista nueva se «dibuja» de arriba abajo al abrirla. Cañones de nieve junto a las pistas con la mejora «Cañones de nieve», echando un poco de nieve. | M (destello y dibujo: el renderer tiene que saber cuándo se compró); S–M (cañones) | Puntos: ninguno. El momento de la compra se guarda en el renderer, no en la partida. |
| **Rendimiento** | 0 objetos por frame en el código del renderer. | Los iconos de edificio crean unos 65 bytes cada uno y frame (`VectorPainter` de Compose). | Pintar cada icono una vez en un bitmap y dibujar el bitmap. | S | Ninguno. |

## 4. Parada: opciones por área

Cada opción está hecha con el renderer de verdad, en una copia aparte: el código de las opciones
no está en la rama. Hay una imagen por área en `docs/img/visual2/parada/`. Arriba, la montaña
entera a 360 dp en cada opción, como en un móvil de 360 × 640. Abajo, detalle al doble. Todas son
la misma partida con la misma semilla, así que los puntos están en el mismo sitio en cada columna.
Solo cambian con las eses, que cambian el recorrido.

- [Pistas](img/visual2/parada/pistas.png)
- [Remontes y teleféricos](img/visual2/parada/remontes.png)
- [Esquiadores](img/visual2/parada/esquiadores.png)
- [Montaña y relieve](img/visual2/parada/montana.png)
- [Pueblo y plaza](img/visual2/parada/plaza.png)
- [Animación y vida](img/visual2/parada/vida.png)

### Lo que recomiendo

| Área | Opciones | Recomiendo | Coste | Riesgo |
|---|---|---|---|---|
| **Pistas** | **A · Nieve con borde de color.** La cinta es de nieve con un poco de su color (un 22 %) y un borde de su color por dentro. **B · Color suave con borde.** Lo mismo con más color (un 50 %): las negras quedan gris medio. **C · A + pisapistas y baches.** A con dos líneas finas a lo largo y baches blancos en las negras. | **A.** Los esquiadores se ven en todas las pistas: el punto azul marino pasa de 1,3:1 a 8,5:1 en las negras y de 3,1:1 a 10,3:1 en el snowpark. La montaña deja de parecer un manojo de cables. La dificultad se sigue leyendo por el color del borde y el símbolo de la señal. C, a 360 dp, se ve como ruido y cuesta un 25 % más. | S | Bajo. La forma de la cinta y los carriles no cambian (`SlopeLookTest`). Test nuevo: los puntos y las chaquetas tienen al menos 3:1 sobre cada cinta. |
| **Remontes y teleféricos** | **A · Retoques.** La cinta, gris oscuro con sus marcas: se ve construida. Las sillas, más finas y algo más claras. El teleférico, blanco con una franja roja abajo. Las torres, más marcadas. **B · A + comba del cable.** El cable cuelga un poco entre torres (3 dp como mucho) y las sillas siguen la curva. **C · A + sombra del cable.** Una sombra tenue del cable y de las cabinas sobre la nieve. | **A.** Arregla la cinta (2,9:1 sobre la nieve, antes 1,5:1) y el teleférico ya no se confunde con las pistas rojas. B casi no se nota a 360 dp. C ensucia: deja manchas grises bajo las cabinas. | S | Bajo. Las sillas y cabinas siguen en su sitio (`LiftLookTest`). B tendría riesgo medio: los pasajeros tendrían que ir por la curva, y eso toca la simulación y `DotRules`. |
| **Esquiadores** | **A · Colores y eses.** Chaquetas de cinco colores, ninguno naranja ni rojo. En la cola todos pasan al color de la espera, así que el naranja y el rojo de la cola se siguen leyendo igual. Las eses van según la dificultad: anchas y lentas en las verdes, cortas en las negras, siempre dentro de la cinta. **B · Contorno blanco y eses.** Puntos azul marino con un aro blanco, que se ven sobre cualquier fondo. **C · A + huella.** Una estela corta detrás de cada uno. | **A, con las pistas A.** Si en pistas eliges «ninguna», mejor **B**: sin el aro, en las negras de ahora no se ven. C emborrona las pistas llenas. | S | Medio-bajo. Las eses no pueden salir de la cinta: test nuevo por dificultad, además de `DotRules`. En el prototipo, el azul claro y el verde azulado se quedan en 2,3:1 y 2,6:1 sobre la negra A; en la fase se oscurecen, para que todas las chaquetas tengan al menos 3:1. |
| **Montaña y relieve** | **A · Cielo y contraste.** El cielo pasa de un azul más fuerte arriba a casi blanco abajo, en 14 franjas lisas: parece un degradado y cuesta lo mismo que un color liso. Las montañas del fondo, la ladera en sombra y el glaciar, algo más marcados. **B · A + pinos nevados y fondo.** Además, nieve en la punta de los pinos y una cordillera lejana muy pálida. | **A.** La montaña se separa del cielo (1,4:1 arriba, antes 1,13:1) sin perder el estilo pálido y plano. B es cuestión de gusto: a 360 dp los pinos nevados se ven moteados. Las rocas en las cimas se quitaron: a 360 dp la cima queda arriba, bajo los avisos, y no se ven. | S | Ninguno: es fondo y no toca los puntos. |
| **Pueblo y plaza** | **A · Borde de nieve y rótulo en su sitio.** Un borde blanco con su sombra entre la montaña y la plaza, y el paseo algo más claro. El rótulo de la zona siguiente nunca sale cortado por arriba y baja si el aviso de cuello de botella lo taparía. **B · A + sombra de los edificios.** Una sombra corta bajo la Taquilla y los servicios. | **A.** Lo importante es el rótulo: a 360 × 640 hoy sale cortado y medio tapado. B casi no se ve. | S | Bajo. El rótulo se toca donde se dibuja (`MountainTouchTest`). Test nuevo: el rótulo no pisa el aviso y no sale cortado. |
| **Animación y vida** | **A · Destello al comprar.** Un halo naranja sobre lo comprado, que se apaga en 0,8 s; también al mejorar. **B · Se dibuja al estrenarlo.** La pista nueva se dibuja de arriba abajo en 0,9 s y el cable del remonte nuevo crece desde abajo en 0,6 s. **C · Cañones de nieve.** Con «Cañones de nieve» o «Innivación total», cañones junto a las pistas echando nieve. | **A y B juntas.** A da respuesta a cada compra, que casi siempre es una mejora. B hace que lo nuevo aparezca con gracia. C, si te gusta, como extra: solo se ve muy avanzada la partida. | M | Bajo. El renderer recuerda el nivel de cada cosa y cuándo cambió. Nada se guarda en la partida. Ningún esquiador puede estar en un trozo sin dibujar: llegan arriba subiendo en el remonte, y eso tarda más que la animación. |

### Coste medido

Medido como en el apartado 2, con `RenderCostTest` en la Gran Estación con los Picos (392 × 425 dp).
Cada opción va sola, en rondas alternas, y se queda la mejor de cuatro. En esta máquina la medida
varía un 5–10 % de una ronda a otra. Base de esta tanda: 327 µs grabado y 6,2 ms pintado.

| Opción | Grabado | Pintado en la CPU |
|---|---|---|
| Pistas A | 242 µs (−26 %) | 5,0 ms (−20 %) |
| Pistas B | 261 µs (−20 %) | 5,4 ms (−14 %) |
| Pistas C | 405 µs (+24 %) | 7,8 ms (+25 %) |
| Remontes A | 366 µs (+12 %) | 6,2 ms (0 %) |
| Remontes B | 397 µs (+21 %) | 7,0 ms (+12 %); además, `sim.step` +2 µs |
| Remontes C | 361 µs (+10 %) | 6,8 ms (+9 %) |
| Esquiadores A | 344 µs (+5 %) | 6,3 ms (+1 %) |
| Esquiadores B | 380 µs (+16 %) | 6,9 ms (+11 %) |
| Esquiadores C | 387 µs (+18 %) | 7,0 ms (+13 %) |
| Montaña A | 324 µs (−1 %) | 5,9 ms (−5 %) |
| Montaña B | 395 µs (+21 %) | 7,0 ms (+12 %) |
| Plaza A | 325 µs (−1 %) | 6,2 ms (0 %) |
| Plaza B | 341 µs (+4 %) | 6,3 ms (+2 %) |
| Vida C | 356 µs (+9 %) | 6,5 ms (+4 %) |
| **Todo lo recomendado junto** | **292 µs (−11 %)** | **5,3 ms (−15 %)** |

Las animaciones de vida A y B solo dibujan algo durante el segundo que sigue a una compra; el
resto del tiempo no cuestan nada.

Lo recomendado sale más barato que ahora por las pistas. Hoy cada cinta se rehace en cada frame,
y su borde blanco es un trazo. En la opción A, las tres cintas de cada pista (el borde blanco, la
de su color y la de dentro) se guardan hechas y solo se rehacen si se mueve la cámara o cambia la
pista. Las tres son rellenos, que pintar cuesta menos que un trazo. Ninguna opción crea objetos en
cada frame.

Al probar las opciones salió algo que hay que vigilar. En la JVM de los tests, un método de más de
8000 bytes de bytecode no se compila: va interpretado. El `draw()` del renderer ocupa hoy 6070
bytes. Con las opciones metidas dentro llegó a 8236, y el frame pasó de unos 310 a unos 460 µs sin
dibujar nada nuevo. Por eso, en las fases, lo nuevo va en funciones aparte (las pistas, los
puntos…) y `draw()` no crece.

### Lo elegido

| Área | Opción |
|---|---|
| Pistas | **B** · Color suave con borde (después de la fase 5, vuelven a ser como antes) |
| Remontes y teleféricos | **A** · Retoques |
| Esquiadores | **B** · Contorno blanco y eses |
| Montaña y relieve | **B** · Cielo y contraste, pinos nevados y cordillera lejana |
| Pueblo y plaza | **B** · Borde de nieve, rótulo en su sitio y sombra de los edificios |
| Animación y vida | **A** · Destello al comprar |

Van en las fases 1 a 4, una o varias áreas por fase, y la 5 repasa el conjunto (apartado 5).

## 5. Fases

Cada fase lleva sus tests, su medida contra la versión de antes de empezar (`d548839`, en rondas
alternas con `RenderCostTest`, la mejor de varias rondas) y una hoja de capturas de antes y después
a 360 dp en `docs/img/visual2/fases/`. En las hojas, las capturas de antes salen de esa misma
versión.

### Fase 1 · Pistas (B)

![Pistas: antes y después](img/visual2/fases/1_pistas.png)

Qué cambia:

- Cada pista construida es una cinta con tres capas: un borde de su color por dentro (1,7 dp), el
  interior de nieve con la mitad de su color (`Palette.slopeInside`, mezcla en Oklab) y el borde
  blanco fino por fuera, como antes. Las negras quedan gris medio con su borde negro.
- Los esquiadores se ven en todas: el punto azul marino tiene 3,9:1 sobre el interior de la negra,
  6,5:1 sobre el snowpark y más de 7:1 sobre las demás. Antes, sobre la negra, 1,3:1.
- La dificultad se sigue leyendo por el color del borde y por el símbolo de la señal.
- Las tres cintas de cada pista se guardan hechas y solo se rehacen si cambia la estación, la
  cámara (al abrir una zona o al girar el móvil) o el nivel de la pista. Antes la cinta se rehacía
  en cada frame y su borde blanco era un trazo; ahora son tres rellenos, que se pintan antes.
- Las pistas se dibujan en su propia función (`drawSlopes`). `draw()` baja de 6070 a 5472 bytes de
  bytecode, lejos del límite de 8000 a partir del cual la JVM no lo compila.
- De paso, un arreglo: `serviceCenter` devolvía un `Offset?`, que es un objeto, y se pedía en cada
  frame por cada servicio. La JVM se lo ahorraba solo a veces: al sacar las pistas de `draw()`
  dejó de hacerlo y el frame pasó de 289 a 430 bytes. Ahora devuelve `Offset.Unspecified` cuando el
  servicio no tiene sitio, y el frame crea entre 204 y 237 bytes: los de los iconos, que crea
  Compose.

Tests:

- Nuevo en `SlopeLookTest`: los puntos tienen al menos 3:1 sobre el interior de cada pista, el borde
  se distingue del interior (al menos 1,5:1) y deja al menos 3 dp de interior en el centro de la
  pista más estrecha.
- `BuildingPlacementTest` comprueba además que cada servicio tiene sitio.
- Siguen en verde `SlopeLookTest`, `LiftLookTest`, `BaseLookTest`, `SkierSimTest` (con `DotRules`),
  los de las capturas y `MountainTouchTest`: 313 tests, ninguno falla.

Rendimiento (Gran Estación con los Picos, 392 × 425 dp):

| Medida | Antes (`d548839`) | Fase 1 |
|---|---|---|
| `renderer.draw` grabado | 296 µs | 237 µs (−20 %) |
| `renderer.draw` pintado en la CPU | 5,94 ms | 4,96 ms (−17 %) |
| Bytes creados en cada frame | 259–298 | 204–237 |

Es la mejor de nueve rondas de antes y de seis de la fase, en tres tandas. En esta máquina una tanda
entera puede salir un 10–20 % más lenta que otra; dentro de cada tanda, la fase 1 siempre fue más
barata: entre un 4 y un 32 % grabado y entre un 7 y un 27 % pintado.

Al abrir una zona, mientras se mueve la cámara, las cintas se rehacen en cada frame: tres por pista
en vez de una, durante 1,6 s.

### Fase 2 · Remontes y teleféricos (A)

![Remontes: antes y después](img/visual2/fases/2_remontes.png)

En la hoja, «después» lleva también las pistas de la fase 1.

Qué cambia:

- La cinta transportadora es gris medio (`Palette.Conveyor`) y algo más ancha (5,5 dp), con sus
  marcas blancas. Sobre la nieve pasa de 1,5:1 a 2,9:1: ya se ve construida.
- Las sillas de los telesillas son más finas (percha de 0,9 dp, asiento de 1,3 dp) y más claras que
  el cable (`Palette.Chair`). A 360 dp, las de 4 y 6 plazas ya no parecen una escalera, y los
  pasajeros se distinguen del asiento (3,3:1).
- Las cabinas del teleférico son blancas, con una franja roja abajo y las ventanas azul claro: ya no
  se confunden con las pistas rojas.
- Las torres son del color del cable y algo más gruesas (poste de 1,7 dp, brazo de 1,5 dp).
- Nada cambia de sitio: las sillas, las cabinas y las torres van donde iban.

Tests:

- Nuevo en `LiftLookTest`: la cinta se ve sobre la nieve y sobre la plaza (al menos 2,5:1), y sus
  marcas sobre ella; las sillas se ven sobre la nieve (al menos 3:1) y los pasajeros sobre la silla
  (al menos 3:1).
- El contraste lo calcula `contrast()` (`Contrast.kt`), que comparten los tests de render.
- 314 tests, ninguno falla.

Rendimiento (como en la fase 1):

| Medida | Antes (`d548839`) | Fase 2 |
|---|---|---|
| `renderer.draw` grabado | 357 µs | 242 µs (−32 %) |
| `renderer.draw` pintado en la CPU | 6,57 ms | 5,17 ms (−21 %) |
| Bytes creados en cada frame | 289–292 | 204–237 |

La mejor de tres rondas alternas. En proporción a la base, igual que la fase 1 al grabar y algo más
al pintar (de un 73 a un 79 % de lo de antes): la franja roja es un rectángulo más por cabina del
teleférico. Todo junto sigue por debajo de antes.

### Fase 3 · Esquiadores (B)

![Esquiadores: antes y después](img/visual2/fases/3_esquiadores.png)

En la hoja, «después» lleva también las fases 1 y 2.

Qué cambia:

- Cada esquiador lleva un aro blanco fino (0,8 dp) alrededor del punto. Se distingue sobre
  cualquier fondo: el borde de las pistas negras, las sillas, el cable y la gente de la plaza.
  Cada punto se dibuja con su aro encima del anterior, así que dos puntos juntos no se funden en una
  mancha.
- En la cola, el naranja de los 8 s y el rojo de los 14 s llevan el mismo aro y se leen igual.
- Las eses van según la dificultad: anchas y lentas en las verdes (una ese entera cada 30 dp de
  bajada, hasta el 60 % del medio ancho), más cerradas en las azules (24 dp) y en las rojas (18 dp),
  y cortas en las negras (13 dp, el 45 %). El snowpark, entre la azul y la roja. Antes, todos hacían
  de 3 a 6 vaivenes por pista, fuese larga o corta.
- Cada uno lleva su propio ritmo (un 15 % arriba o abajo del de su pista), para que no bajen al
  paso. Su carril y sus eses juntos nunca pasan del 90 % del medio ancho, como antes: no se salen
  de la cinta.

Tests:

- Nuevo en `SkierSimTest`: el carril y las eses juntos nunca pasan del 90 % del medio ancho, en
  ninguna dificultad y con cualquier carril, fase y ritmo; y de verde a negra las eses son más
  cortas y nunca más anchas.
- `DotRules` sigue pasando: ningún punto se sale de su pista ni va más deprisa de lo que puede,
  tampoco de lado en las negras.
- 315 tests, ninguno falla. Las capturas no cambian al dibujar los puntos normales con sus propias
  pinturas (abajo): son iguales píxel a píxel.

Rendimiento, la mejor de tres rondas alternas de las tres versiones:

| Medida | Antes (`d548839`) | Fase 2 | Fase 3 |
|---|---|---|---|
| `renderer.draw` grabado | 310 µs | 252 µs | 262 µs (−15 %) |
| `renderer.draw` pintado en la CPU | 6,27 ms | 5,15 ms | 5,78 ms (−8 %) |
| Bytes creados en cada frame | 289–295 | 206–242 | 204–237 |

Los porcentajes son respecto a antes. El aro es un círculo blanco más por punto (389 en esta
partida). Respecto a la fase 2, la fase 3 cuesta un 4–8 % más al grabar y un 12–17 % más al pintar,
según la tanda: 4 rondas contra la fase 2 sola dieron 252 → 271 µs y 5,07 → 5,90 ms.

Con una sola pintura para todo, el aro blanco y el punto azul marino se turnan, y cada cambio de
color es una llamada más al lienzo: así, el aro costaba un 25 % más al grabar. Los puntos normales
(azul marino y sin fundido) se dibujan ahora con dos pinturas ya preparadas, una para el aro y otra
para el punto. El dibujo es el mismo con la mitad de llamadas. Los de la cola en naranja o rojo y
los que aparecen o se van siguen con la de siempre.

### Fase 4 · Montaña (B), plaza (B) y vida (A)

![Montaña, plaza y vida: antes y después](img/visual2/fases/4_montana_plaza_vida.png)

En la hoja, «después» lleva también las fases 1 a 3. La captura 11 se hace ahora a los 0,4 s de la
mejora del remonte (antes, a 1 s), para que se vea el destello a medias.

Qué cambia en la montaña (B):

- El cielo pasa de un azul más fuerte arriba a casi blanco abajo, en 14 franjas lisas, en las tres
  cuartas partes de arriba del lienzo. Parece un degradado y cuesta casi lo mismo que un color
  liso. La nieve se separa del cielo: 1,40:1 arriba (antes, 1,13:1 sobre el cielo liso).
- Detrás de las montañas del fondo, una cordillera lejana muy pálida. Las montañas del fondo, la
  ladera en sombra y el glaciar, algo más marcados.
- Los pinos llevan nieve: un triángulo blanco en la punta y otro bajo el piso de arriba, siempre
  dentro de la copa.
- Los pinos (troncos, copas y nieve) y la cordillera se guardan hechos y solo se rehacen si se
  mueve la cámara o cambia la estación. Antes se rehacía cada pino en cada frame, y cada tronco era
  una llamada más al lienzo.
- Arriba, el cielo de la montaña es algo más azul que la barra de arriba de la pantalla: se nota
  dónde empieza la montaña.

Qué cambia en la plaza (B):

- Un borde de nieve blanco entre la montaña y la plaza, que queda más baja, con su sombra. El paseo
  y los caminos que bajan a él, algo más marcados.
- Una sombra corta bajo la Taquilla y cada servicio.
- El cartel de la zona siguiente nunca sale cortado por arriba, y baja si pisaría el aviso de
  cuello de botella o la leyenda de los puntos. A 360 × 640 salía cortado y medio tapado por el
  aviso. Se toca donde se dibuja.

Qué cambia en la vida (A):

- Al comprar o mejorar un remonte o una pista, un halo naranja se abre sobre él y se apaga en
  0,8 s: a lo largo del cable, con un aro que se abre en la punta de arriba, o alrededor de la
  pista. Lo que ya había al abrir el juego o al cambiar de estación no destella, ni lo que baja de
  nivel al empezar una temporada. Nada se guarda en la partida.

Tests:

- Nuevo, `SceneryLookTest`: la nieve se separa del cielo (al menos 1,35:1), las franjas van de la
  más azul a la más clara, lo lejano es más pálido, la nieve de los pinos queda dentro de la copa, y
  el borde de nieve y el paseo se ven en la plaza.
- Nuevo, `ZoneLabelTest` (con `-PuiTests`): en las situaciones de las capturas, en el lienzo de la
  montaña de un móvil pequeño y de uno grande (360 × 278 y 392 × 425 dp), sin aviso y con uno normal
  o muy ancho, el cartel no sale cortado ni pisa el aviso ni la leyenda. Con el cartel de antes,
  falla.
- Nuevo, `FlashesTest`: comprar o mejorar destella 0,8 s y se apaga; lo que ya había, bajar de
  nivel o cambiar de estación no destellan.
- `MountainTouchTest`, `BaseLookTest` (con las reglas de los pinos) y `DotRules` siguen pasando.
- En Robolectric, la montaña solo se dibuja al capturarla. Los tests de capturas la dibujan ahora
  una vez antes de un cambio de partida y otra justo después, como el móvil, que la dibuja en cada
  frame: así el renderer ve la compra.
- 322 tests, ninguno falla.

Rendimiento, la mejor de tres rondas alternas de las tres versiones:

| Medida | Antes (`d548839`) | Fase 3 | Fase 4 |
|---|---|---|---|
| `renderer.draw` grabado | 300 µs | 266 µs | 256 µs (−15 %) |
| `renderer.draw` pintado en la CPU | 5,92 ms | 5,66 ms | 6,25 ms (+5 %) |
| Bytes creados en cada frame | 289–298 | 206–239 | 204–237 |

Los porcentajes son respecto a antes. Respecto a la fase 3, grabar cuesta un 4 % menos: guardar
hechos los pinos (antes, cada tronco era una llamada más al lienzo) compensa las franjas del cielo,
la cordillera y la nieve. Pintar cuesta un 10 % más, y un 5 % más que antes: el cielo, la cordillera
y la nieve son más píxeles que pintar (en el móvil los pinta la GPU, en otro hilo). El destello solo
dibuja algo en los 0,8 s que siguen a una compra; esta medida no lo incluye. `draw()` pasa de 5219 a
3276 bytes de bytecode: el cartel y la leyenda van ahora en sus propias funciones.

### Fase 5 · Repaso final

Las capturas de después están en `docs/img/visual2/despues/`, con los mismos nombres y tamaños que
las de antes (apartado 1). En el README, una tabla de antes y después a 360 × 640.

Qué se ha repasado:

- Las 12 situaciones en un móvil de 360 × 640, a 1x (su tamaño de verdad) y al 200 %, y la galería,
  también con la letra al 200 %. Todo se lee y nada se pisa: los esquiadores se ven en todas las
  pistas, el cartel de la zona y la leyenda no tocan el aviso, y el destello se ve.
- Arriba, el cielo de la montaña es algo más azul que la barra de arriba de la pantalla, y se nota
  dónde empieza la montaña. Se queda así: es la franja más azul del cielo, la que separa las
  cimas, que quedan arriba, del cielo (al menos 1,35:1). Si fuese del color de la barra, la nieve de
  las cimas volvería a fundirse con el cielo, como antes.
- No cambia el código, así que no hay tests nuevos: 322 tests, ninguno falla.

Capturas:

- Las de antes se han vuelto a sacar de la versión de antes (`d548839`) y salen iguales, píxel a
  píxel, a las de la fase 0. Las dos tandas se guardan igual: 256 colores con MEDIANCUT y unas
  vueltas de k-means, sin tramado. En la fase 0 se usó FASTOCTREE, que con el cielo nuevo junta
  las franjas de tres en tres.
- La galería del README (`docs/img/`) se ha rehecho con las capturas de ahora: 16 de sus 20
  imágenes. Las otras 4 (los tres pop-ups del HUD y «Comprar») casi no enseñan la montaña y no
  cambian.

Rendimiento, la mejor de 4 rondas alternas, en la misma tanda:

| Medida | Antes (`d548839`) | Ahora |
|---|---|---|
| `sim.step`, un paso de los puntos | 24 µs | 24 µs |
| `renderer.draw` grabado | 324 µs | 268 µs (−17 %) |
| `renderer.draw` pintado en la CPU | 6,29 ms | 6,12 ms (−3 %) |
| Bytes creados en cada frame | 289–293 | 204–237 |

Es el mismo código que en la fase 4, medido en otra tanda. Esta salió algo más lenta en las dos
versiones (en esta máquina una tanda puede ir un 10–20 % más lenta que otra) y en las dos
primeras rondas la medida bailó más. Juntando las dos tandas, ahora se graba entre un 15 y un 17 %
más barato que antes, y se pinta entre un 3 % más barato y un 5 % más caro.

Cada fase, respecto a antes en su propia tanda:

| Fase | Grabado | Pintado en la CPU |
|---|---|---|
| 1 · Pistas | −20 % | −17 % |
| 2 · Remontes | −32 % | −21 % |
| 3 · Esquiadores | −15 % | −8 % |
| 4 · Montaña, plaza y vida | −15 % | +5 % |

Ninguna se acerca al +25 % a partir del cual había que preguntar. El código del renderer sigue sin
crear objetos en cada frame: los bytes que quedan son de los iconos de los edificios, que crea
Compose. `draw()` ocupa 3276 bytes de bytecode, lejos del límite de 8000.

Lo que queda fuera:

- Medirlo en un móvil de verdad: en la JVM, pintar es lo más caro, y en el móvil lo hace la GPU,
  en otro hilo. Cómo hacerlo, en el apartado «Rendimiento» del README.
- Lo que no se eligió en la parada: las chaquetas de colores (esquiadores A), la comba del cable
  (remontes B), lo nuevo que se dibuja al estrenarlo (vida B) y los cañones de nieve (vida C).

### Después de la fase 5 · Las pistas, como antes

A petición, después de la fase 5, las pistas vuelven a ser como antes de la fase 1. Lo demás
(remontes, esquiadores, montaña, plaza y destello) se queda.

Qué cambia:

- Cada pista construida es otra vez una cinta de su color al 88 % (`SLOPE_ALPHA`) con un borde
  blanco de 1 dp a cada lado del contorno. El interior teñido y el borde de color de la fase 1 ya
  no están (`Palette.slopeInside` y `SLOPE_EDGE_DP`, fuera).
- Los esquiadores se siguen viendo en todas: en la negra, el punto azul marino solo tiene 1,25:1,
  pero su aro blanco (fase 3) tiene 11,4:1. En la verde se ve el punto (4,9:1).
- Las cintas se siguen guardando hechas (`ensureRibbons`). Antes de la fase 1, el borde blanco era
  un trazo de 2 dp sobre un contorno que se rehacía en cada frame. Ahora es un relleno ya hecho: lo
  que queda entre la cinta 1 dp más ancha y la 1 dp más estrecha (relleno par-impar). Se ve igual
  que en `d548839`: en las capturas, entre el 79 y el 97 % de los píxeles de cada cinta salen
  idénticos, y el resto queda bajo los esquiadores (ahora con aro) y los remontes, que sí cambiaron.

Tests:

- En `SlopeLookTest`, el test de la fase 1 (los puntos sobre el interior teñido) deja paso a otro:
  en cada pista, el punto o su aro tienen al menos 3:1 sobre la cinta, y el aro tiene grosor.
- 322 tests, ninguno falla.

Rendimiento, la mejor de 4 rondas alternas:

| Medida | Antes (`d548839`) | Ahora |
|---|---|---|
| `renderer.draw` grabado | 308 µs | 231 µs (−25 %) |
| `renderer.draw` pintado en la CPU | 5,97 ms | 5,99 ms (igual) |
| Bytes creados en cada frame | 290–300 | 204–237 |

Ronda a ronda, grabar sale entre un 20 y un 30 % más barato que antes, y pintar, entre un 5 %
más barato y un 3 % más caro. Con las pistas de la fase 1 (apartado anterior, en otra tanda: −17 %
y −3 %), grabar costaba algo más: eran tres rellenos por pista y ahora son dos.

Las capturas de después (`docs/img/visual2/despues/`) y la galería del README están rehechas con
las pistas de antes. La hoja de la fase 1 (`docs/img/visual2/fases/1_pistas.png`) se queda como
estaba: es lo que se hizo en esa fase.
