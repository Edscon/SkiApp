# Mejora visual 2

**Estado:** fase 0 hecha (diagnóstico). Lo siguiente es la parada para elegir.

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
(`movil_*.png`) y la montaña (`montana_*.png`). Con `-Pscreen` (`ScreenSizeRule`), los tests de
capturas se dibujan a otro tamaño y guardan en `app/screenshots/<tamaño>/`:

```bash
./gradlew :app:testDebugUnitTest -PuiTests --tests 'com.skiapp.ui.PhoneShotsTest'
```

```bash
./gradlew :app:testDebugUnitTest -PuiTests -Pscreen=w360dp-h640dp --tests 'com.skiapp.ui.PhoneShotsTest' --tests 'com.skiapp.ui.GameScreenTest.captura*'
```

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
