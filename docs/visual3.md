# Mejora visual 3: estilo pintado

**Estado:** elegida la dirección A, llevada más lejos que el color (apartado 6). Hechas la fase 1
(la paleta pintada y sus tests), la fase 2 (el cielo, la luz y las montañas, con el fondo guardado
en cuadros: apartado 8), la fase 3 (los pinos, la plaza, los edificios y los remontes: apartado 9),
la fase 4 (las pistas, la nevada, la nube y el «+5 €»: apartado 10), la fase 5 (la interfaz:
apartado 11) y la fase 6 (el repaso final: apartado 12). La mejora visual 3 está acabada. Después,
la leyenda de los puntos ya no tapa insignias (apartado 13), los textos de la montaña tienen el
mismo tope de letra que el HUD (apartado 14), y ni el aviso de cuello de botella ni el cartel de la
zona tapan insignias (apartado 15).

Objetivo: que la estación parezca una ilustración pintada, con luz cálida, sombras frías,
degradados suaves, brillos y una paleta corta y armónica. Tiene que verse así en las dos estaciones
y en todas las zonas, y el juego no cambia.

Ya decidido (no se cambia sin preguntar):

- Se cambia cómo se pinta, no qué se dibuja ni dónde.
- Cada remonte tiene un cuadradito en cada punta, sin casetas.
- La Taquilla y los servicios son rectángulos redondeados con su icono.
- Los esquiadores son puntos con un aro blanco.
- La cola va en zigzag y se pone naranja a los 8 s y roja a los 14 s.
- Las pistas son cintas de su color con el borde blanco, como ahora.
- La dificultad se lee por el color y por el símbolo (● ■ ▲ ◆ ★).

Los rasgos del estilo, descritos (es un estilo propio, sin copiar a nadie):

- **Luz de un lado, a una hora fija.**
  - Lo iluminado es cálido: crema, melocotón, dorado.
  - La sombra es fría: lavanda, azul violeta.
  - No hay gris neutro.
- **Las sombras cambian de tono**, no solo se oscurecen.
- **Degradados suaves** en las superficies grandes. Los bordes se pierden donde dos tonos se
  parecen y se marcan donde importa.
- **Luz de borde** en las crestas y un resplandor suave del sol.
- **Perspectiva aérea:** lo lejano, más azul y más claro.
- **Paleta corta.** Lo importante va más saturado: los esquiadores, las colas, las pistas y la
  Taquilla.
- **Textura de pincel** muy suave, si sale barata.

## 1. Capturas de antes

Están en `docs/img/visual3/antes/`, en una carpeta por móvil: `360x640/` (pequeño) y `392x850/`.
Son las mismas, píxel a píxel, que las de después de la mejora visual 2: es el aspecto de ahora.

- `01_inicio.png` … `12_teleferico_cola.png`: las 12 situaciones de `MountainScreenshotTest`. Solo
  la montaña, del tamaño que tiene en ese móvil entre el HUD y el panel: 360 × 278 dp y
  392 × 425 dp. Van a 2x, así que se pueden ver al 200 %.
- `zoom_12_teleferico_cola.png`: la entrada del teleférico del Valle con su cola, 150 dp de ancho.
- `galeria/`: las 20 capturas de la galería del README, a 1x, con el HUD y el panel.

Las sacan `PhoneShotsTest` (la montaña y la pantalla entera), `GameScreenTest` y `ShopScreenTest`
(la galería). Con `-Pscreen=w360dp-h640dp`, a 360 × 640:

```bash
./gradlew :app:testDebugUnitTest -PuiTests --tests 'com.skiapp.ui.PhoneShotsTest' --tests 'com.skiapp.ui.GameScreenTest' --tests 'com.skiapp.ui.ShopScreenTest'
```

```bash
./gradlew :app:testDebugUnitTest -PuiTests -Pscreen=w360dp-h640dp --tests 'com.skiapp.ui.PhoneShotsTest' --tests 'com.skiapp.ui.GameScreenTest' --tests 'com.skiapp.ui.ShopScreenTest'
```

Las de después irán a `docs/img/visual3/despues/`, con los mismos nombres.

## 2. Rendimiento de partida

Medido con `RenderCostTest`, como en la mejora visual 2: en la JVM, con la estación más grande (la
Gran Estación con los Picos, 389 puntos), en el lienzo de la montaña de un móvil de 392 × 850
(392 × 425 dp, a 2x). Es la mejor de cuatro tandas de 200 frames. En esta máquina la medida varía un
5–15 % de una tanda a otra.

| Medida | Ahora |
|---|---|
| `sim.step`, un paso de los puntos | 18 µs |
| `renderer.draw` grabado: lo que hace el hilo principal, lo que mide su traza en el móvil | 175 µs |
| `renderer.draw` pintado en la CPU (en el móvil lo pinta la GPU en otro hilo) | 4,95 ms |
| Bytes creados en cada frame | `sim.step`: 0. `renderer.draw`: unos 200–240, de los iconos de los edificios (los crea el `VectorPainter` de Compose) |

En las dos tandas de la parada (apartado 5), la misma rama dio 208 µs y 5,31 ms, y 235 µs y
5,67 ms: por eso cada opción se compara con la rama medida en su misma tanda, en rondas alternas.

Si una dirección sube el grabado o el pintado más de un 25 %, se pregunta antes.

### Qué capas son fijas y cuáles cambian en cada frame

Por orden de dibujo. «Fija» quiere decir que solo cambia si cambia la cámara (al abrir una zona o
girar la pantalla), el tamaño o la estación: se puede pintar una vez en un bitmap y dibujar el
bitmap en cada frame.

| Capa | Cuándo cambia | ¿En un bitmap? |
|---|---|---|
| Cielo (14 franjas) | Al cambiar el tamaño | Sí |
| Cordillera lejana | Con la cámara (su trazado ya se guarda) | Sí |
| Montañas del fondo | Con la cámara | Sí |
| Montaña, su sombra, el glaciar y el lago | Con la cámara | Sí |
| Pinos de la montaña | Con la cámara (sus trazados ya se guardan) | Sí |
| Velo de las zonas cerradas | Al abrir una zona; en la llegada a una estación, en cada frame (la cámara se mueve) | Sí, con la cámara quieta |
| Colina de delante y sus pinos | Con la cámara | Sí |
| Plaza, borde de nieve y paseo | Al cambiar el tamaño | Sí |
| Caminos del final de las pistas al paseo | Al comprar una pista que acaba abajo | Mejor en directo: son líneas |
| Cintas de las pistas | Sus trazados se guardan y se rehacen al comprar o mejorar; el halo de la saturada y el de la compra laten en cada frame | No: van entre capas que se mueven |
| Cables y torres | Al comprar | No: van debajo de las sillas |
| Sillas y cabinas | En cada frame | No |
| Señales de salida e insignias «+k» | Al comprar | No: van encima de las cabinas |
| Edificios | Al comprar; la Taquilla rebota al tocarla | No |
| Esquiadores (hasta 400 puntos) | En cada frame | No |
| Rótulo de la zona y leyenda | Al cambiar el dinero o la escala | No |
| Destellos, «+5 €» y llegada | En cada frame mientras duran | No |

Fuera de la montaña, la nevada (un velo y 70 copos) se dibuja en cada frame mientras nieva. La nube
se mueve, pero su dibujo no cambia.

Medido aparte, con la copia de la parada parando después de la plaza: las capas fijas cuestan
26 µs de los 212 µs grabados (12 %) y 0,9 ms de los 5,3 ms pintados (17 %). Hoy son baratas porque
son colores lisos. Con degradados, pintadas en cada frame en la CPU, pasan a 17,7 ms (apartado 5).

## 3. Paleta: la de ahora y la de cada dirección

[docs/img/visual3/paleta.png](img/visual3/paleta.png): cada tono por su uso, el de ahora y el de
las tres direcciones del apartado 5, con su contraste donde importa (WCAG, entre colores lisos).
Cuánto se parecen dos colores se mide con ΔE en Oklab: con 0,09 o menos, a 360 dp se confunden.

Lo que dice la hoja de hoy:

- **No hay luz.** Del cielo a la plaza, todos los tonos son el mismo azul grisáceo claro, con muy
  poco color (tono 250° en Oklab), y la nieve es blanco puro. Nada es cálido y nada es frío: la
  ladera en sombra es un gris algo más oscuro.
- **El fondo se separa poco.** La nieve sobre el cielo de arriba, 1,40:1. La sombra sobre la nieve,
  1,45:1. Las montañas del fondo sobre el cielo, 1,22:1.
- **El naranja de la cola es el de la Taquilla** y el del destello de compra (ΔE 0). **Su rojo es
  casi el de las pistas rojas y el de la franja del teleférico** (ΔE 0,03).
- **El icono blanco de la Taquilla tiene 2,4:1**, y un icono pide 3:1.
- El texto de la interfaz cumple AA: la tinta, 14,3:1, y el secundario, 6,0:1, sobre las tarjetas;
  la tinta sobre el botón naranja, 6,0:1.

En las tres direcciones:

- Lo que está al sol es cálido (crema o melocotón) y la sombra es fría (lavanda o azul violeta).
- La montaña se separa más del cielo: 1,70:1 en A, 1,91:1 en B y 1,53:1 en C.
- Sobre cada pista, el punto o su aro tienen al menos 4,1:1 en A y B y 3,7:1 en C (hoy, 3,8:1).
- La Taquilla es dorada y lleva el icono oscuro, a 7,8:1 o más.
- Lo más parecido al naranja de la cola es la Taquilla dorada, a ΔE 0,10 en A y B y 0,13 en C. Lo
  más parecido a su rojo es la pista roja, ahora carmesí: a ΔE 0,11 en A, 0,10 en B y 0,094 en C,
  justo por encima del límite.
- El texto de la interfaz sigue en AA: la tinta, 13,5:1 o más, y el secundario, 5,5:1 o más.

## 4. Diagnóstico por área

Mirado a 360 dp (a 1x, como en el móvil) y al 200 %. Coste: S, pequeño (colores y poco código); M,
mediano (algo nuevo que dibujar o guardar); L, grande.

| Área | Qué se ve hoy | Propuesta | Coste | Riesgo |
|---|---|---|---|---|
| **Cielo y luz** | 14 franjas lisas, de azul claro arriba a casi blanco abajo. No hay sol ni hora: la luz no viene de ningún sitio, salvo por la sombra de la ladera derecha y la de los edificios (abajo a la derecha). | Un degradado de verdad, con tres tonos: arriba, en medio y en el horizonte. Un resplandor suave del sol arriba a la izquierda, de donde ya viene la luz. A una hora fija: un ciclo lento de día cambiaría todos los colores y obligaría a repintar el fondo a menudo. | S | Bajo. En la CPU los degradados son caros: el fondo se pinta una vez en un bitmap (apartado 5). |
| **Montañas y nieve** | Nieve blanca pura. La sombra es gris azulada (1,45:1 sobre la nieve). Las montañas del fondo y la cordillera lejana, del mismo gris azulado y casi del color del cielo (1,22:1). Todo tiene el mismo tono frío y claro: no hay luz cálida ni sombra fría, solo gris. | La cara al sol, crema, más melocotón arriba, como el sol de la tarde en las cimas. La cara en sombra, lavanda. Las montañas del fondo, más azules arriba y más claras abajo, con bruma. Una luz de borde dorada en la cresta y una textura de pincel muy suave. | M | Bajo: es fondo y no toca los puntos. La cresta y la textura son lo único que se dibuja de más, y van en el bitmap. |
| **Pistas** | Cinta de su color al 88 % con el borde blanco. El rojo de las pistas rojas (#D64545) es casi el de la cola a los 14 s (#E53935): ΔE 0,03, se confunden. | Las mismas cintas y el mismo borde. Los colores, algo armonizados con la luz: la negra, azul noche en vez de negro neutro; la roja, carmesí, para que no se confunda con la cola. | S | Bajo. `SlopeLookTest` sigue: el punto o su aro, al menos 3:1 sobre cada cinta, ahora sobre la nieve crema y sobre la lavanda. |
| **Remontes y cables** | Cable gris pizarra, sillas y cinta transportadora grises. Cabinas blancas con la ventana azul pálida. El teleférico, blanco con la franja roja de las pistas rojas. | El cable, de un morado muy oscuro, con un brillo fino del lado de la luz. Las ventanas, amarillas y cálidas. La franja del teleférico, verde azulado, sin rojo. | S | Bajo: ninguna forma cambia de sitio (`LiftLookTest`). El brillo es una línea más por remonte. |
| **Pinos y decorado** | Pinos verdes lisos, con nieve blanca en la punta. Lago y glaciar azul pálido. | Pinos verde azulado a dos tonos: la mitad izquierda al sol y la derecha en sombra. Nieve crema. Lago y glaciar de un azul algo más violeta. | S | Ninguno: la forma y el sitio no cambian (`PineRules`). |
| **Plaza y edificios** | Plaza gris muy clara, paseo gris azulado. Edificios gris pizarra con el icono blanco (5,4:1). La Taquilla es del mismo naranja que la cola a los 8 s, y su icono blanco se queda en 2,4:1: por debajo del 3:1 que pide un icono. | Plaza de nieve pisada cálida y paseo rosado. Edificios de madera cálida, con el borde de arriba al sol y la sombra que proyectan lavanda en vez de gris. La Taquilla, dorada y con el icono oscuro (8,2:1), así el naranja queda solo para la cola. | S | Bajo. La Taquilla cambia de color, y el texto del principio dice «la taquilla naranja»: pasaría a «dorada». |
| **Esquiadores y colas** | Puntos azul marino con el aro blanco. La cola, naranja a los 8 s y roja a los 14 s. Ese naranja también es el de la Taquilla, el destello de compra y el anillo del primer toque. Ese rojo es casi el de las pistas rojas y la franja del teleférico. | Puntos azul noche con el aro blanco cálido. La cola, con su naranja y su rojo de siempre, que ya no usa nada más en la montaña: los destellos de compra pasan a dorado. | S | Bajo. Test nuevo: ningún color de la montaña a menos de ΔE 0,09 del naranja y del rojo de la cola. |
| **Nevada y nube** | Velo gris (la tinta al 9 %) y copos blancos con el borde gris. Nube blanca con el borde y la sombra grises. | Velo azul violeta. Copos con un halo lavanda suave: los mismos dos círculos de ahora. Nube crema con la panza lavanda y el borde dorado, como iluminada por el sol. | S | Ninguno. |
| **Interfaz** | Fondo azul muy pálido, tarjetas blancas, grises azulados y botones naranja con el texto en tinta (6,0:1). | Solo si la incluyes: fondo y tarjetas en blanco cálido, los grises mezclados con el tono de la paleta, y el naranja de los botones algo más suave, con el texto en tinta (6,0:1). | S–M: unas 15 tarjetas y hojas tienen el blanco puesto a mano | Bajo. Tests de contraste del texto (AA). |

## 5. Parada: tres direcciones

Cada dirección está hecha con el renderer de verdad, en una copia aparte: su código no está en la
rama. Las tres cambian solo cómo se pinta. Las formas, los sitios, los puntos y la cola son los de
ahora. Hay una imagen por dirección en `docs/img/visual3/parada/`:

- Arriba, la pantalla entera a 360 × 640, antes y después, en la primera partida y en la Gran
  Estación con los Picos.
- En medio, dos detalles al doble: la cresta con el cielo, y la plaza con la cola y la Taquilla.
- Abajo, su paleta.

Las direcciones:

- [A · Tarde dorada](img/visual3/parada/A_tarde_dorada.png): sol bajo a la izquierda, luz dorada y
  melocotón, sombras lavanda y cielo de azul a albaricoque.
- [B · Mañana fría](img/visual3/parada/B_manana_fria.png): luz limón pálida, sombras azul violeta y
  cielo azul limpio. Es la más cercana a lo de ahora.
- [C · Pastel](img/visual3/parada/C_pastel.png): luz rosada y melocotón, sombras lila, todo suave y
  claro.

Lo que tienen las tres (cambia la paleta, no la manera de pintar):

- **Cielo:** un degradado de tres tonos con el resplandor del sol arriba a la izquierda.
- **Montaña:**
  - la cara al sol, en un degradado cálido, y la cara en sombra, en uno frío;
  - las montañas del fondo, con bruma abajo;
  - en la cresta, una luz de borde: un halo suave y una línea fina.
- **Textura de pincel** muy suave sobre la montaña. Es un bitmap de 128 × 128 que hace el propio
  código con una semilla fija: siempre sale igual y no usa imágenes de fuera.
- **Lo demás:**
  - pinos a dos tonos;
  - edificios con el borde de arriba al sol y su sombra fría;
  - cables con un brillo y ventanas cálidas.
- **La cola, sola con su naranja y su rojo.** La Taquilla pasa a dorada, con el icono oscuro. La
  pista roja, a carmesí. La franja del teleférico, a verde azulado. Los destellos de compra, a
  dorado.
- **La nevada y la nube**, con los tonos de cada dirección.
- **La interfaz** (solo si la incluyes): el fondo y las tarjetas en blanco cálido, los grises de
  la paleta y el naranja de los botones algo más suave.
- **El fondo fijo se pinta una vez en un bitmap.** En cada frame solo se dibuja el bitmap (ver
  «Coste medido»).

### Lo que recomiendo

| Dirección | Cómo se ve | Coste | Riesgo |
|---|---|---|---|
| **A · Tarde dorada** | La más pintada: la luz cálida y la sombra fría se ven a la primera. La montaña se separa del cielo (1,70:1; hoy, 1,40:1) y la sombra, de la nieve (1,82:1; hoy, 1,45:1). | M | Medio-bajo. Todo es más cálido, así que hay que vigilar que la cola siga destacando: lo más parecido a su naranja, la Taquilla dorada, queda a ΔE 0,10. |
| **B · Mañana fría** | La más limpia y la más cercana a lo de ahora. Es la que más separa la montaña del cielo (1,91:1) y la sombra de la nieve (1,86:1). Pero la luz cálida casi no se nota: parece menos pintada. | M | Bajo. |
| **C · Pastel** | La más suave. El fondo tiene poco contraste: la montaña sobre el cielo, 1,53:1, y la sombra sobre la nieve, 1,49:1. A 360 dp se ve algo lavado y los pinos se ven poco (2,6:1 sobre la nieve). | M | Medio. Es la que más se aleja de lo de ahora, y la que tiene el fondo más plano. Su pista roja queda justo por encima del límite con el rojo de la cola (ΔE 0,094). |

**Recomiendo A, con la textura de pincel y con la interfaz.** Es la que mejor cumple el objetivo:
luz cálida, sombras frías y brillos. Las tres siguen las mismas reglas para los colores de señal
(puntos, colas, pistas y Taquilla) y pintan de la misma manera, así que el coste y el riesgo técnico
son iguales. Sin la interfaz, el HUD y el panel azulados quedan fríos al lado de la montaña cálida.
Con el fondo en un bitmap y la cámara quieta, A cuesta un 21 % menos que ahora.

### Coste medido

Con `RenderCostTest`, como en el apartado 2. Cada variante se mide en rondas alternas con la rama,
y se compara con la rama de su misma tanda: de una tanda a otra, la medida varía un 5–15 %. Es lo
mejor de tres rondas.

**Con la cámara quieta, que es casi siempre.** El fondo fijo (cielo, montañas, pinos, colina y
plaza) se pinta una vez en un bitmap, y en cada frame solo se dibuja el bitmap:

| | Grabado | Pintado |
|---|---|---|
| La rama, ahora | 235 µs | 5,67 ms |
| A · Tarde dorada | 178 µs (−24 %) | 4,50 ms (−21 %) |
| A, sin el brillo de los cables | 199 µs (−15 %) | 4,43 ms (−22 %) |
| B · Mañana fría | 202 µs (−14 %) | 4,91 ms (−13 %) |
| C · Pastel | 183 µs (−22 %) | 4,48 ms (−21 %) |

- Las tres cuestan menos que ahora. El bitmap sustituye a las capas del fondo, que hoy se pintan una
  a una en cada frame: son el 17 % del pintado y el 12 % del grabado. En el grabado, el resto de la
  diferencia es ruido de la medida.
- La textura de pincel y la luz de la cresta van dentro del bitmap: en cada frame no cuestan nada.
- El brillo de los cables se dibuja en cada frame. Es una línea fina por remonte y no se nota en la
  medida.
- En cada frame no se crea nada nuevo: los bytes son los de ahora, los de los iconos de los
  edificios.

**Al rehacer el bitmap.** Pasa al empezar, cuando la cámara acaba de moverse (al abrir una zona o al
llegar a una estación) y si cambia el tamaño de la pantalla. Ese frame cuesta 18,5 ms grabado y
23,2 ms pintado. Es un frame suelto cada vez.

**Mientras la cámara se mueve** (1,6 s al abrir una zona y 2,6 s al llegar a una estación), el fondo
cambia en cada frame y se pinta en directo, con los degradados. Medido en la primera tanda, en la
que la rama dio 208 µs y 5,31 ms:

| En directo | Grabado | Pintado |
|---|---|---|
| A · Tarde dorada | 229 µs (+10 %) | 21,4 ms (+302 %) |
| A, sin la textura | 242 µs (+16 %) | 19,2 ms (+262 %) |
| B · Mañana fría | 240 µs (+15 %) | 22,3 ms (+320 %) |
| C · Pastel | 192 µs (−8 %) | 21,5 ms (+304 %) |

El pintado es 4 veces el de ahora: pasa del 25 %, así que lo pregunto (punto 5 de «Lo que falta
decidir»). Casi todo es el fondo fijo: pintado así, cuesta 17,7 ms, frente a 0,9 ms ahora.

Ojo: esto es la CPU de la JVM. En el móvil, lo que se dibuja en cada frame lo pinta la GPU, y eso
aquí no se puede medir. El bitmap, en cambio, se pinta en la CPU y en el hilo principal: en un móvil
lento, ese frame suelto puede tardar más que aquí.

### Lo que falta decidir

1. **La dirección:** A, B o C. Vale mezclar, por ejemplo el cielo de B con la montaña de A, o pedir
   retoques.
2. **La interfaz:** si se incluye (fase 5).
3. **La Taquilla:** dorada con el icono oscuro, como en las tres direcciones, o naranja como ahora.
   - Dorada: el naranja solo lo usa la cola y el icono pasa de 2,4:1 a 7,8:1 o más. El texto del
     principio («Toca la taquilla naranja…») pasaría a decir «dorada».
   - Naranja: hay que aceptar que la Taquilla sea la excepción a «el naranja de la cola no se usa
     para nada más».
4. **La textura de pincel:** sí o no. Va en el bitmap, así que no cuesta en cada frame.
5. **Los segundos en que se mueve la cámara**, que en esta medida pasan del 25 %:
   - **En directo, con los degradados** (lo que recomiendo). Son unos segundos al abrir cada zona y
     al llegar a cada estación, y en el móvil los pinta la GPU.
   - **Con colores lisos mientras se mueve**, al coste de ahora. La luz aparecería de golpe al
     parar: se vería un salto al final de cada movimiento.

### Cómo seguiría

- **Fase 1:** `Palette.kt` con los tonos elegidos y los tests de contraste:
  - el punto o su aro sobre cada pista;
  - el texto AA;
  - nada a menos de ΔE 0,09 del naranja y del rojo de la cola;
  - el icono de la Taquilla y de los servicios.
- **Fase 2:** cielo, luz y montañas, con el fondo fijo en un bitmap. Se rehace al cambiar la
  cámara, el tamaño, la estación o la zona. Mientras la cámara se mueve, se pinta en directo o con
  colores lisos, según el punto 5.
- **Fase 3:** nieve, pinos, plaza, edificios y remontes.
- **Fase 4:** pistas, esquiadores, colas, nevada y nube.
- **Fase 5:** la interfaz, si la incluyes.
- **Fase 6:**
  - repaso a 360 dp;
  - capturas de después en `docs/img/visual3/despues/`;
  - el apartado «Mejora visual 3» del README, con la tabla de antes y después.

## 6. Lo elegido

Tras la parada: el estilo importa mucho y no basta con cambiar los colores, así que se cambia
también la manera de pintar. Hay permiso para tocarlo todo. Se sigue la dirección A (Tarde dorada),
llevada más lejos:

- **La luz:** el borde coral entre la luz y la sombra, la luz de borde dorada en la cresta, un
  resplandor suave (el sol, la cresta, las ventanas, la Taquilla) y destellos en la nieve.
- **Los bordes:** suaves en lo lejano y marcados donde se juega (pistas, puntos, colas, edificios).
- **El pincel:** pinceladas suaves que siguen la ladera, con cambios de tono (cálidas al sol,
  frías en sombra), en lugar de una textura de ruido.
- **Las formas:** más volumen en lo pequeño (pinos a dos tonos, edificios con su lado en sombra y
  nieve encima, cabinas con brillo) sin mover nada de sitio.
- **La interfaz**, incluida (fase 5).
- **La Taquilla, dorada** con el icono en tinta, y el texto del principio dirá «dorada».
- **La textura de pincel**, sí.
- **Mientras se mueve la cámara**, en directo (lo recomendado en la parada). En la fase 2 se
  cambió por dos cuadros fundidos, que se ven igual y cuestan mucho menos (apartado 8).

Lo que no cambia: el juego y la economía, los sitios de todo, las reglas de lectura (los puntos se
ven en cada pista, la cola tiene su naranja y su rojo, la dificultad va por color y símbolo, el
texto en AA y los toques de 48 dp) y el coste, que no sube más de un 25 % con la cámara quieta. No
se usa el nombre de ningún artista ni se copia ninguna obra: el estilo se describe por sus rasgos.

## 7. Fase 1: la paleta pintada

`render/Palette.kt` tiene ahora los tonos de la dirección A, cada uno por su uso, y los que usarán
las fases siguientes: el borde coral, los destellos, la nieve en sombra de los pinos, el lado en
sombra de los edificios, la nevada y la nube. La montaña ya los usa, en colores lisos; los
degradados, la luz y el pincel llegan en las fases 2 a 4. La interfaz sigue igual hasta la fase 5.

Cambian también algunas señales:

- **La Taquilla**, dorada con el icono en tinta (8,2:1; antes, blanco sobre naranja, 2,4:1).
- **En la montaña, el dorado es lo que se toca:** el anillo del primer toque alrededor de la
  Taquilla y el cartel de una zona que ya se puede pagar (antes, naranja).
- **Los destellos de compra**, dorados.
- **La cola**, con su naranja y su rojo de siempre, que ya no usa nada más. La única excepción es
  el halo de una pista saturada, que late en el rojo de la cola porque también es un atasco.
- **Las sillas de los telesillas**, algo más claras (#7D7398): así sus pasajeros siguen a 3,4:1.

Tests:

- **`PaletteTest`** (nuevo):
  - ningún color de la montaña está a ΔE 0,09 o menos del naranja o del rojo de la cola;
  - lo que da el sol es cálido (tono de 20° a 100° en Oklab) y lo que queda en sombra, frío (de 250°
    a 320°);
  - ningún gris neutro: las sombras, los cables y el texto tienen croma ≥ 0,03;
  - las cinco dificultades, a ΔE > 0,12 entre ellas;
  - los iconos y el texto de la montaña, a 3:1 y 4,5:1.
- **`SlopeLookTest`:** el punto o su aro, a 3:1 o más sobre cada cinta, ahora sobre seis fondos:
  las cimas, la nieve al sol, su pie, la sombra, el pie de la sombra y la plaza.
- **`SceneryLookTest`** y **`LiftLookTest`**, con los tonos nuevos.

Pasan todos los tests (JVM y `-PuiTests`). Solo cambian colores, así que el coste no cambia: se
mide a partir de la fase 2.

## 8. Fase 2: el cielo, la luz y las montañas

El fondo está ahora en `render/Backdrop.kt`, y las pinceladas, en `render/Brushwork.kt`.
`MountainRenderer` solo le pide que se dibuje.

Lo que se ve:

- **El cielo**, en degradado de azul arriba a albaricoque abajo (8 paradas en Oklab). Lleva el
  resplandor del sol arriba a la izquierda, unas pinceladas de nube, rayos muy suaves y motas de luz.
- **Lo lejano**: la cordillera y las montañas del fondo, más azules y más claras, con el borde
  deshecho.
- **La montaña**:
  - la nieve al sol, en degradado, melocotón en las cimas;
  - la sombra lavanda, más cálida abajo por la luz que rebota;
  - una textura de pincel muy suave, hecha con código y siempre la misma;
  - el borde coral entre la luz y la sombra;
  - la luz de borde dorada en la cresta que mira al sol, y un filo fino en la otra;
  - destellos de cuatro puntas en la nieve al sol, cerca de la cresta.
- **Las pinceladas**: manchas de 3 a 6 trazos que siguen la pendiente de la ladera. Son cálidas al
  sol y frías en la sombra, con algún trazo de otro tono. Bajo el velo no hay: la montaña cerrada
  queda lisa, como lo lejano. Con la cámara cerca crecen algo, menos que la montaña.
- **La colina de delante**, con su textura, su borde coral y sus pinceladas.
- **La plaza**, con el borde de nieve y una sombra suave debajo.

Los pinos, los edificios y los remontes siguen como en la fase 1: son de la fase 3 (apartado 9).

### Cómo se dibuja: cuadros

Pintar todo esto en cada frame es caro (apartado 5). Por eso:

- **Con la cámara quieta**, el fondo entero (menos la plaza) se pinta una vez en un bitmap, un
  cuadro, y en cada frame solo se dibuja el cuadro. Se pinta otro si cambia el encuadre, el tamaño,
  la estación o la zona abierta. La plaza va siempre en directo: es lo que pisan las colas.
- **Mientras se mueve la cámara** (1,6 s al abrir una zona, 4 s al llegar a una estación):
  - el cielo y la luz se pintan en directo, porque están quietos en la pantalla;
  - la montaña sale de dos cuadros, el de donde viene y el de donde se parará, los dos con el velo
    de ahora. Se mueven con la cámara y se funden poco a poco;
  - se pintan al empezar, uno en cada uno de los dos primeros frames: el segundo aún no se ve,
    porque la cámara casi no se ha movido;
  - cada uno lleva 32 dp de montaña alrededor, y el que va encima (el más pequeño) se desvanece en
    ese margen: así no se ve su borde;
  - al llegar a una estación va encima, además, la montaña entera sin velo, que se apaga mientras
    baja la cámara: así vuelve el velo poco a poco. Son tres cuadros, uno por frame, mientras dura
    el destello blanco;
  - al parar, el cuadro entero se hace con la montaña ya pintada, el cielo y la luz: la montaña no
    se vuelve a pintar.

En el apartado 6 se eligió pintar en directo mientras se mueve la cámara. Con todo el estilo puesto,
costaba demasiado: unas 8 veces más pintado y 2,7 veces más grabado que antes, y unos 4,8 KB nuevos
en cada frame. Con los dos cuadros se ve igual y no hay salto al parar. Lo único distinto es que,
mientras dura el movimiento, los pinos y las pinceladas se ven un momento a dos tamaños: van en dp,
y cada cuadro los tiene a la medida de su encuadre.

### Coste

Con `RenderCostTest` en la Gran Estación con los Picos, alternando la fase 1 (9f1866c) y esta, dos
veces cada una:

| Por frame | Fase 1 | Fase 2 |
|---|---|---|
| Cámara quieta: grabado, de media | 160–192 µs | 163–179 µs |
| Cámara quieta: grabado, el frame típico | 152–185 µs | 154–170 µs |
| Cámara quieta: pintado | 4,8–5,5 ms | 4,7 ms |
| Cámara en marcha: grabado, el frame típico | 405–474 µs | 497–535 µs |
| Cámara en marcha: grabado, de media | 402–475 µs | 934–976 µs |
| Cámara en marcha: el peor frame grabado | 0,7–1,8 ms | 27–28 ms |
| Cámara en marcha: pintado | 4,8–5,4 ms | 30,5–30,6 ms |
| Cámara en marcha: bytes nuevos, de media (el típico) | 64–67 (64) | 2870 (64) |

- **Con la cámara quieta** cuesta lo mismo que en la fase 1, y el pintado, algo menos: todo el
  estilo va en el cuadro. Queda dentro del 25 %.
- **Con la cámara en marcha**, el frame típico cuesta algo más (0,5 ms frente a 0,4–0,5). Los que
  suben la media son los que pintan un cuadro: unos 27 ms cada uno, en la CPU y en el hilo
  principal. Son los dos primeros frames de cada movimiento (tres al llegar a una estación) y, al
  parar, uno más corto, el que junta la montaña con el cielo y la luz. Al principio eran 72–85 ms:
  bajaron al pintar un cuadro por frame en vez de todos a la vez, al no volver a pintar la montaña
  al parar y al poner la textura en píxeles enteros (así no se interpola, que es lo caro). Si en
  algún móvil se nota el tirón al empezar a moverse, el paso siguiente sería pintar los cuadros en
  otro hilo.
- **El pintado en marcha** es el de la CPU de la JVM: el cielo y la luz en directo y los cuadros
  escalados. En el móvil eso lo hace la GPU, en otro hilo; aquí sirve para comparar. Pintando la
  montaña en directo eran unas 8 veces el de la fase 1; con los cuadros, unas 6.
- **Los bytes** de media son los de los bitmaps nuevos, en esos mismos frames; en el frame típico,
  64, como antes.

### Tests

- **`BackdropTest`** (nuevo, con `-PuiTests`):
  - el cuadro es igual que el fondo pintado en directo, en cada estación y zona, y es un fondo
    pintado: más de 2000 tonos por encima de la plaza;
  - con la cámara quieta no se pinta otro cuadro; sí uno al cambiar la zona, el tamaño o la
    estación;
  - al abrir una zona se pintan dos cuadros al empezar, uno por frame, y uno al parar; al llegar a
    una estación, tres y uno. El principio y el final se ven como en directo, salvo el redondeo de
    juntar la montaña con el cielo (8 niveles de 255 como mucho);
  - el cuadro de encima es transparente en su borde y entero donde empieza el lienzo;
  - al moverse no se ve el borde de ningún cuadro: ni un salto al cruzarlo (un hueco o un cuadro
    fuera de sitio) ni un velo distinto dentro y fuera (los cuadros juntados en mal orden).
- **`CameraTest`** (nuevo): al abrir una zona y al llegar a una estación, la cámara empieza donde
  dice `startView` y se para justo donde dice `restView`, sin un decimal de diferencia (si no, al
  parar se pintaría otro cuadro); el fundido solo avanza, y en la pausa de la llegada no se mueve.
- **`BrushworkTest`** (nuevo): las pinceladas son siempre las mismas; cada mancha va en la nieve de
  su sitio y con el tono de su luz; siguen la ladera; y los destellos van en la nieve al sol, cerca
  de la cresta.
- **`PaletteTest`** cuenta los dos tonos nuevos de sombra (`ShadowDeep` y `ShadowCool`) y
  **`SceneryLookTest`** mira el cielo nuevo.
- **`RenderCostTest`** mide también con la cámara en marcha, y da el frame típico y el peor.

Pasan todos los tests (JVM y `-PuiTests`). Antes y después, a 360 dp:
[docs/img/visual3/fases/2_cielo_luz_montanas.png](img/visual3/fases/2_cielo_luz_montanas.png).

## 9. Fase 3: los pinos, la plaza, los edificios y los remontes

Más volumen en lo pequeño, con la misma luz que la montaña: el sol arriba a la izquierda, el lado
de la sombra frío y las sombras en la nieve, lavanda. Nada cambia de sitio ni de tamaño.

- **Los pinos**, a dos tonos: el lado del sol (algo más de la mitad, a la izquierda) en verde y el
  otro en verde azulado oscuro, con una luz de borde dorada en el lado del sol. La nieve de la copa
  también va a dos tonos, y cada pino deja su sombra en la nieve, abajo a la derecha, sin salir de
  lo que ocupa. Van en el cuadro del fondo: no cuestan en cada frame.
- **La plaza**, algo más cálida del lado del sol, con un filo dorado en el borde de nieve.
- **Los edificios**: un bloque con su lado en sombra (a la derecha), el borde de la izquierda al
  sol, nieve en el tejado (blanca al sol y lavanda en sombra) y su sombra en la nieve. Alrededor,
  la luz cálida de sus ventanas en la nieve, debajo de las pistas y los remontes; la de la Taquilla
  es más grande y dorada. Todo cabe en el mismo rectángulo que antes, menos la sombra, y el icono
  va en medio de la pared, bajo la nieve.
- **La Taquilla**, dorada, con su lado en sombra ocre (`TaquillaShade`, #BF8A4C, a ΔE 0,11 del
  naranja de la cola) y el icono en tinta (5:1 también sobre el lado en sombra).
- **Los remontes**: un brillo claro en el cable, del lado del sol, y las cabinas con su lado en
  sombra: un velo lavanda sobre la cabina, sus ventanas y su franja. Los pasajeros se siguen viendo
  en las ventanas en sombra (8:1).

### Coste

Con `RenderCostTest`, alternando la fase 2 (61c7392) y esta, dos veces cada una:

| Por frame | Fase 2 | Fase 3 |
|---|---|---|
| Cámara quieta: grabado, de media | 184–245 µs | 180–186 µs |
| Cámara quieta: grabado, el frame típico | 173–240 µs | 170–178 µs |
| Cámara quieta: pintado | 4,8–6,1 ms | 5,6–5,8 ms |
| Cámara en marcha: grabado, el frame típico | 550–559 µs | 556–574 µs |
| Cámara en marcha: el peor frame grabado | 29–31 ms | 29–30 ms |
| Cámara en marcha: pintado | 30,8–31,2 ms | 31,5–31,7 ms |

- La primera ronda de la fase 2 salió con ruido (245 µs y 6,1 ms). En la segunda, la más limpia,
  el grabado es el mismo (180 µs frente a 184) y el pintado en la CPU sube un 16 % (5,6 ms frente a
  4,8): son los degradados de la luz de las ventanas y de la plaza. Respecto al principio de la
  mejora visual 3 (4,95 ms), un 13 % más: dentro del 25 %. *(Estimado con medidas de otras tandas;
  medido en la misma tanda, salió más: apartado 12.)*
- Los pinos van en el cuadro del fondo, así que no cuestan en cada frame. Lo demás son unos pocos
  trazos por edificio, uno por cabina y uno por remonte.
- En el frame típico se siguen creando 64 bytes. Los óvalos de las sombras de los pinos y de los
  destellos se hacen sin crear objetos.

### Tests

- **`PaletteTest`**:
  - lo pequeño tiene volumen: en los pinos, su nieve, los edificios, la Taquilla y el cable, el
    lado al sol es más claro que el de la sombra, a 1,3:1 o más;
  - el icono se lee también sobre el lado en sombra: blanco sobre la madera en sombra (7,3:1) y
    tinta sobre el ocre de la Taquilla (5:1);
  - `TaquillaShade` está en la lista de la montaña, así que se mira que quede lejos de la cola.
- **`LiftLookTest`**: los pasajeros se ven en la ventana del lado en sombra de una cabina (8,2:1) y
  ese lado se nota (1,5:1 del blanco).
- **`BaseLookTest`**: el icono de cada edificio cabe en su pared, bajo la nieve del tejado, y la
  sombra de cada edificio del pueblo queda dentro de la plaza.
- **`SceneryLookTest`**: la sombra de un pino no sale de lo que ocupa ni llega a la plaza, y su
  lado al sol queda dentro de la copa.
- Siguen pasando `PineRules` (en `BaseLookTest`), `LiftLookTest`, `SlopeLookTest` y `DotRules`.

Pasan todos los tests (JVM y `-PuiTests`). Antes y después, a 360 dp:
[docs/img/visual3/fases/3_pinos_plaza_edificios_remontes.png](img/visual3/fases/3_pinos_plaza_edificios_remontes.png).

## 10. Fase 4: las pistas, la nevada, la nube y el «+5 €»

Lo que se juega, con el borde marcado, y la nevada, con la luz de la tarde. Los esquiadores y la
cola no cambian: tienen sus colores desde la fase 1 (el punto azul noche con su aro blanco cálido;
la cola, con su naranja y su rojo, que no usa nada más).

- **Las pistas** dejan su sombra en la nieve: lavanda y suave, abajo a la derecha (0,8 × 1,3 dp),
  como los pinos y los edificios. La pista se despega de la ladera, y donde cruza otra, su sombra
  cae también sobre la de abajo. Se pinta sin antialias: el borde de dentro queda bajo el borde
  blanco de la pista y el de fuera apenas se ve, y así cuesta mucho menos (ver «Coste»).
- **La nevada**: el velo, azul violeta en vez de gris (al 10 %), y los copos, blanco cálido con el
  borde lavanda (al 60 %). Sobre la nieve más clara, un copo se ve igual que antes (1,6:1).
- **La nube**: crema, con el borde lavanda marcado (se toca), la panza lavanda debajo y, dentro, la
  luz dorada del sol arriba a la izquierda. Su etiqueta azul sigue en AA (4,9:1).
- **El «+5 €»** de cada toque en la Taquilla lleva un contorno blanco cálido de 3 dp: se lee igual
  sobre la plaza, la nieve o una pista (4,9:1; antes, sobre la plaza, 4,3:1).
- **Una captura nueva**, `montana_13_toque_taquilla.png` (`PhoneShotsTest`): un toque en la
  Taquilla, con el «+5 €» subiendo.

### Coste

Con `RenderCostTest`, alternando la fase 3 (b4772a8) y esta, dos veces cada una:

| Por frame | Fase 3 | Fase 4 |
|---|---|---|
| Cámara quieta: grabado, de media | 204–288 µs | 212–240 µs |
| Cámara quieta: grabado, el frame típico | 195–269 µs | 201–231 µs |
| Cámara quieta: pintado | 5,8–6,3 ms | 6,0–6,4 ms |
| Cámara en marcha: grabado, el frame típico | 550–648 µs | 563–683 µs |
| Cámara en marcha: el peor frame grabado | 35–37 ms | 31–41 ms |
| Cámara en marcha: pintado | 32,4–35,5 ms | 32,0–35,6 ms |

- Esta vez la máquina iba algo más lenta: la fase 3 se pinta en 5,8–6,3 ms (al medirla en su fase,
  en 5,6–5,8). Por eso se compara en la misma tanda: el pintado sube un 1–4 % y el grabado es el
  mismo. Respecto al principio de la mejora visual 3, unos 15–18 % más: dentro del 25 %.
  *(Estimado encadenando tandas; medido de una vez frente al principio, salió más: apartado 12.)*
- Con antialias, la sombra de las pistas costaba un 15 % más de pintado (6,8 ms frente a 5,9, en
  una ronda): por eso se pinta sin él.
- La nevada y la nube no las mide `RenderCostTest`, porque van en una capa encima de la montaña.
  La nevada dibuja lo mismo que antes, con otros colores, y la nube, una forma más.
- En el frame típico se siguen creando 64 bytes. El contorno del «+5 €» es un trazo ya hecho.

### Tests

- **`SlopeLookTest`**:
  - la sombra de una pista cae del lado contrario al sol, a 2 dp como mucho, y es suave: se ve en
    la nieve (1,3:1) pero es más clara que la ladera en sombra;
  - los esquiadores se siguen viendo sobre cada pista con la sombra de otra pista encima y con el
    velo de la nevada: el punto o su aro, a 3:1 o más.
- **`PaletteTest`**:
  - la nube se separa de todo lo que puede tener detrás (el cielo, las montañas, la nieve y la
    plaza) por su crema o por su borde, a 1,5:1 o más;
  - un copo se ve por su borde sobre esos mismos fondos, a 1,5:1 o más;
  - la etiqueta de la nube, a 4,9:1; la panza, más oscura que la crema, y la luz dorada, que se ve
    sobre ella;
  - el «+5 €», a 4,9:1 sobre su contorno, que sale de 1 a 2 dp de cada letra.
- Siguen pasando `DotRules`, `LiftLookTest`, `BaseLookTest` y `SceneryLookTest`.

Pasan todos los tests (JVM y `-PuiTests`). Antes y después, a 360 dp:
[docs/img/visual3/fases/4_pistas_nevada_nube.png](img/visual3/fases/4_pistas_nevada_nube.png).

## 11. Fase 5: la interfaz

La interfaz pasa a la luz de la tarde, como la montaña: sin blanco puro ni el azul pálido de antes.

- **El fondo**, crema (`Palette.Background`, #F7F0E8; antes, azul muy pálido), y **las tarjetas,
  las hojas, los diálogos, los avisos y el panel de compras**, en blanco cálido (`Palette.Card`,
  #FFFBF6; antes, blanco).
- **Los grises del tema** (pestañas, chips, botones apagados, el fondo de las barras y los
  separadores): el blanco cálido mezclado en Oklab con el rosado del paseo de la plaza, del 12 al
  62 %. El borde lleva un 38 % del gris lavanda del texto secundario.
- **El naranja de los botones**, algo más suave (#F28A24 en vez de #FF8A00), con el texto en tinta
  (6:1).
- **El naranja oscuro del texto** (`AccentText`), algo más oscuro (#A14D0A en vez de #B45309): así
  llega a 4,5:1 también sobre el naranja suave (el ×2 de la tienda y el turbo, que se quedaban en
  4,2:1) y sobre el fondo crema (5,2:1). Es también el del «+5 €» de la montaña (5,7:1 sobre su
  contorno).
- **El texto de los botones azules**, en blanco cálido (5,1:1).
- **El texto del principio** dice «Toca la taquilla dorada…»: la Taquilla es dorada desde la fase 1.

### Coste

El renderer no cambia, así que la montaña cuesta lo mismo que en la fase 4. La interfaz dibuja lo
mismo, con otros colores.

### Tests

- **`ThemeTest`** (nuevo):
  - el texto del tema se lee sobre su fondo: la tinta y el secundario, sobre las tarjetas, cada uno
    de sus grises y el fondo; el de los botones azules y naranja, y el de los contenedores
    (≥ 4,5:1);
  - el texto de color (la tinta, el secundario, el naranja oscuro, el verde, el rojo y el azul), sobre
    las tarjetas y el fondo, y el naranja oscuro también sobre el naranja suave (≥ 4,5:1); la
    estrella de la mejor opción, sobre su círculo (≥ 3:1);
  - la interfaz es cálida (ni blanco puro ni azul) y las tarjetas se despegan del fondo;
  - el texto del principio habla de la taquilla dorada, sin «naranja».
- Siguen pasando todos los demás, también los de la interfaz con Robolectric (`GameScreenTest`).

Pasan todos los tests (JVM y `-PuiTests`). Antes y después, a 360 dp:
[docs/img/visual3/fases/5_interfaz.png](img/visual3/fases/5_interfaz.png).

## 12. Fase 6: repaso final

### Repaso a 360 dp

Repasadas a 360 × 640, a tamaño de móvil: las 12 situaciones de la montaña, las pantallas de la
galería (las hojas, los diálogos, los avisos, la tienda, la nevada y el turbo) y la pantalla con la
letra al 200 %. Todo se lee y nada nuevo se pisa: esta mejora cambia cómo se pinta, no dónde va
cada cosa. Lo único que se ha visto ya estaba antes: en los Picos, a 360 dp, la leyenda
«= 5 M esquiadores» tapa en parte la insignia «+11» de un remonte de arriba (igual en las capturas
de antes). No se toca aquí, porque es cambiar un sitio. *(Arreglado después: apartado 13.)*

### Capturas de después

En `docs/img/visual3/despues/`, con los mismos nombres que las de antes (`docs/img/visual3/antes/`):
las 12 situaciones de la montaña a 360 × 640 y a 392 × 850 (a 2x), el detalle del teleférico con
cola y la galería de 20 pantallas a 1x. La tabla de antes y después está en el README, y la hoja de
toda la mejora (cinco situaciones y dos detalles al triple), en
[docs/img/visual3/fases/6_antes_despues.png](img/visual3/fases/6_antes_despues.png).

### README

- La tabla de antes y después de la mejora visual 3, a 360 × 640: la primera partida, la cola, la
  primera estación entera, la Gran Estación con los Picos y la pantalla entera con la nevada.
- En la tabla de tests, las filas de `PaletteTest`, `BrushworkTest` y `CameraTest`, que faltaban.
- La fase 6 en el resumen de la mejora visual 3, y en «Rendimiento», lo que cuesta ahora el dibujo.
- En las fases 3 y 4, que el coste estimado se quedaba corto (ver «Coste final»).

### Coste final

Con `RenderCostTest`, en la Gran Estación con los Picos y con la cámara quieta, frente al principio
de la mejora visual 3 (9359f2a) y en la misma tanda.

**Lo que salió al medirlo de una vez.** En las fases 3 y 4 se comparaba cada fase con la anterior, y
el total se estimaba juntando medidas de tandas distintas: un 13 % y luego un 15–18 % más que al
principio. Medido de una vez frente al principio, era más. En dos tandas, el pintado en la CPU subía
un 18–38 % (un 29 % de media) y el grabado, un 9–64 % (un 38 % de media). La máquina cambia mucho de
una tanda a otra, así que solo vale comparar en la misma tanda.

Por fases, en una misma tanda (dos vueltas, alternando; la fase 5 dibuja la montaña igual que la
fase 4):

| Cámara quieta | Inicio | Fase 2 | Fase 3 | Fase 5 |
|---|---|---|---|---|
| Grabado, de media | 179–186 µs | 199–220 µs | 202–236 µs | 202–242 µs |
| Pintado | 5,01–5,08 ms | 4,94–5,03 ms | 5,76–6,11 ms | 5,98–6,41 ms |

El salto del pintado está en la fase 3 (los edificios, la plaza y los remontes) y la fase 4 añade
algo más.

**Qué cuesta cada capa.** En una copia aparte (su código no está en la rama), la fase 5 quitando una
capa cada vez, todas en el mismo proceso y alternando (la mejor de tres vueltas):

| Variante | Pintado | Grabado |
|---|---|---|
| Todo, como en la fase 5 | 6,02 ms | 190 µs |
| La plaza lisa (sin sus dos degradados) | 5,27 ms (−0,75) | 188 µs |
| Sin la luz de las ventanas | 5,58 ms (−0,43) | 178 µs |
| Sin la sombra de las pistas | 5,61 ms (−0,41) | 173 µs |
| Los edificios lisos | 5,79 ms (−0,22) | 158 µs |
| Sin la sombra de las cabinas ni el brillo del cable | 5,87 ms (−0,15) | 165 µs |
| Sin dibujar el cuadro del fondo | 5,69 ms (−0,33) | 161 µs |

Lo que más pesaba era la plaza: se pintaba en directo en cada frame, con dos degradados a todo lo
ancho.

**El arreglo: la plaza, en el cuadro.** Con la cámara quieta, la plaza va ya en el cuadro del fondo,
que se dibuja igualmente; mientras se mueve la cámara, sigue en directo, encima, porque no debe
moverse. Se ve igual: en las capturas solo cambia la franja de la plaza, como mucho en 3 niveles de
255, y el fondo guardado sigue siendo idéntico, píxel a píxel, al pintado en directo
(`BackdropTest`).

**Medido otra vez, con la plaza en el cuadro.** Una última tanda frente al principio: una vuelta de
calentamiento de cada uno y luego tres vueltas, alternando.

| Por frame | Inicio (9359f2a) | Fase 6 |
|---|---|---|
| Cámara quieta: grabado, de media | 200–246 µs | 170–204 µs |
| Cámara quieta: grabado, el frame típico | 193–233 µs | 161–187 µs |
| Cámara quieta: pintado | 5,18–5,46 ms | 5,14–5,30 ms |
| Cámara en marcha: grabado, el frame típico | — | 530–598 µs |
| Cámara en marcha: grabado, de media | — | 976–1093 µs |
| Cámara en marcha: el peor frame grabado | — | 30–31 ms |
| Cámara en marcha: pintado | — | 31,8–32,1 ms |
| Cámara en marcha: bytes nuevos, de media (el típico) | — | 3005–3007 (64) |

- **Con la cámara quieta**, la mejora visual 3 cuesta ahora lo mismo que al principio, o algo
  menos. En cada vuelta, el pintado queda entre un 1 y un 4 % por debajo, y el grabado, entre un 2 y
  un 31 % por debajo (el grabado varía mucho de una vuelta a otra). Dentro del 25 %.
- **Con la cámara en marcha**, como en las fases 3 a 5: el frame típico se graba en unos
  0,5–0,6 ms, y los dos o tres primeros de cada movimiento, en unos 30 ms, porque pintan un cuadro
  (apartado 8). Es lo único que cuesta más que al principio, y solo dura esos frames. El inicio no
  tiene esta medida: `RenderCostTest` la añadió en la fase 2.
- En el frame típico se siguen creando 64 bytes.

### Tests

- **`BackdropTest`**, uno nuevo: con la cámara quieta, cada frame es solo su cuadro, con la plaza
  dentro. Se comprueba en las dos estaciones: el frame es, píxel a píxel, el cuadro dibujado solo.
  Con la plaza pintada en directo, como antes, falla (unos 80 000 píxeles distintos en la primera
  estación). El de siempre sigue pasando: el cuadro es igual que el fondo pintado en directo.
- Siguen pasando todos los demás.

Pasan todos los tests (JVM y `-PuiTests`), también a 360 dp. Antes y después de toda la mejora, a
360 dp: [docs/img/visual3/fases/6_antes_despues.png](img/visual3/fases/6_antes_despues.png).

## 13. Después: la leyenda ya no tapa insignias

En el repaso de la fase 6 se vio que, en los Picos y a 360 dp, la leyenda de los puntos
(«= 5 M esquiadores», arriba a la izquierda) tapaba en parte la insignia «+11» de un remonte de
arriba. Ya pasaba antes de la mejora visual 3.

### Lo que cambia

- **La insignia pasa al otro lado** de su remonte si la leyenda la taparía, como ya hacía cuando
  no cabía en la pantalla. Su lado de siempre lo elige `Geo.badgeSide`: el que no tiene cables ni
  pistas que salgan casi en horizontal.
- **Si la leyenda la tapa en los dos lados**, va justo a la derecha de la leyenda, a la misma
  altura. Más abajo la taparía el cartel de la zona siguiente, que también baja por la leyenda.
  Pasa, por ejemplo, en el Glaciar a 360 dp sin aviso de cuello de botella; no sale en las capturas.
- **Para eso, la leyenda se coloca antes de dibujar las insignias** (antes se colocaba justo antes
  del cartel). Solo se mide; se sigue dibujando encima de todo, como antes.
- No se crea nada en cada frame: los sitios de las insignias van en un array que se hace una vez
  por estación.

En las capturas solo cambian las de los Picos a 360 dp (la montaña, la pantalla entera y la entrada
del teleférico): la «+11» va al otro lado de su remonte y se ve entera. Con el aviso de cuello de
botella, queda justo encima de él y roza su borde, pero se lee entera *(ya no lo roza: apartado
15)*. A 392 × 850 no cambia ninguna.
Las capturas de después de `docs/img/visual3/despues/` están rehechas; la hoja de la fase 6 se queda
como estaba. Antes y después:
[docs/img/visual3/leyenda_insignia.png](img/visual3/leyenda_insignia.png).

### Coste

Con `RenderCostTest`, en la Gran Estación con los Picos y con la cámara quieta. Ahí no se mueve
ninguna insignia, así que lo único nuevo son unas comparaciones por insignia.

**Comparando dos carpetas** (el último commit y el arreglo, alternando), el arreglo salió más lento
en 4 vueltas de 5: el grabado, hasta un 34 %, y el pintado, hasta un 9 %. Pero con el mismo código
en las dos carpetas la diferencia era igual de grande (un 12–22 %, hacia un lado o hacia el otro):
era ruido.

**En el mismo proceso**, con un interruptor entre el código de antes y el de ahora (en una copia
aparte, que no está en la rama) y alternando, cuatro vueltas:

| Cámara quieta | Antes | Ahora |
|---|---|---|
| Grabado, de media | 186–234 µs | 199–261 µs |
| Grabado, el frame típico | 174–224 µs | 187–242 µs |
| Pintado | 5,24–5,65 ms | 5,44–5,95 ms |

Vuelta a vuelta, el grabado va de un 3 % menos a un 11 % más (de media, un 4 % más) y el pintado, de
igual a un 8 % más (de media, un 3 %). En las dos últimas vueltas, cuando la máquina ya iba estable,
igual (±3 %). Dentro del 25 %. En el frame típico se siguen creando 64 bytes.

### Tests

- **`ZoneLabelTest`**, uno nuevo: en las situaciones de las capturas (y en la mejora a medias), en
  el lienzo de la montaña de un móvil pequeño y de uno grande, a dos densidades y sin aviso o con
  uno normal o muy ancho, la leyenda, con su texto de verdad («= 5 M esquiadores»), no tapa ninguna
  insignia. Y ninguna insignia, se haya movido o no, tapa un cable, la fila de una cola o la señal
  de una pista (lo mismo que mira `LiftLookTest` en el lado que elige `Geo.badgeSide`).
  - Con el código de antes, falla en 8 casos: 6 en los Picos (entre ellos, el de la captura) y 2 en
    el Glaciar.
  - Con las insignias dibujadas encima de su punta de arriba, la segunda parte falla en 302 casos:
    no pasa sin mirar.
- El test del cartel sigue igual: comparte con el nuevo cómo se dibuja el frame, y su leyenda
  sigue siendo más ancha que la de verdad.

Pasan todos los tests (JVM y `-PuiTests`), también a 360 dp.

## 14. Después: tope de letra en la montaña

Con la letra del sistema al 200 %, la leyenda de los puntos salía al doble y, a 360 dp, tapaba la
punta de una pista roja y cabinas de un telesilla, y rozaba el icono del restaurante. Ya pasaba
antes de la mejora visual 3: el HUD, las pestañas y el aviso de cuello de botella tenían un tope de
letra (1,15×, `CappedFontScale`), y los textos de la montaña no.

### Lo que cambia

- **Los textos de la montaña llegan como mucho a 1,15×**, como el HUD: la leyenda de los puntos,
  el cartel de la zona siguiente, las insignias «+k» y el «+5 €» de la Taquilla. `MountainView`
  los mide con un medidor de texto que tiene ese tope (`rememberCappedTextMeasurer`, junto a
  `CappedFontScale` en `FontCap.kt`).
- El renderer no cambia: sigue midiendo con el medidor que le da `MountainView`.
- Es el mismo compromiso que en el HUD: quien pone la letra al 200 % la quiere grande, pero en la
  montaña no hay sitio. Con el tope, estos textos salen algo más grandes que al 100 % y se leen a
  360 dp.

En las capturas solo cambian las de la letra al 130 y al 200 %, en los dos móviles:

- Al 200 %, a 360 dp, la leyenda ocupa un tercio de lo que ocupaba, y se ven la punta de la pista
  roja y las cabinas.
- Al 200 %, a 392 dp, la leyenda ya cabe al lado del aviso y no baja debajo de él, donde tapaba la
  parte de arriba de la pista roja.
- Al 130 %, la leyenda y las insignias salen un poco más pequeñas.

Antes y después: [docs/img/visual3/letra_montana.png](img/visual3/letra_montana.png). De las
capturas de después de `docs/img/visual3/despues/` cambia `galeria/letra_200.png`, en los dos
tamaños.

Lo que no cambia: en la Cumbre a 360 dp, el aviso de cuello de botella tapa casi entera la insignia
«+1» del remonte de arriba a la derecha, también con la letra al 100 %. Al 200 %, la insignia, al
doble, asomaba por debajo del aviso; ahora se ve como al 100 %. Las insignias se apartan de la
leyenda, pero no del aviso. *(Arreglado después: apartado 15.)*

### Coste

El mismo: lo que se dibuja en cada frame no cambia, y el medidor se crea una vez. Con la letra al
100 %, la montaña mide igual que antes.

### Tests

- **`MountainFontTest`**, nuevo: la misma montaña (los Picos, con leyenda, cartel e insignias) con
  la letra del sistema al 100, 115, 130 y 200 %, una debajo de otra, y un toque en la Taquilla en
  cada una. Al 130 y al 200 % se ve igual que al 115 %, y al 100 %, distinta.
  - Se compara con un margen de 16 niveles por canal: el suavizado de los bordes cambia un poco
    según dónde cae cada montaña en la ventana (unos 10 píxeles, hasta 3 niveles).
  - Con el código de antes, al 130 % cambian 9831 píxeles.
- **`ZoneLabelTest`** mira también la letra de la montaña en su tope (1,15×): el cartel de la zona
  no sale cortado ni pisa el aviso ni la leyenda, la leyenda no tapa ninguna insignia y las
  insignias no tapan cables, colas ni señales.

Pasan todos los tests (JVM y `-PuiTests`), también a 360 dp.

## 15. Después: ni el aviso ni el cartel tapan insignias

En el apartado 14 se vio que, en la Cumbre a 360 dp, el aviso de cuello de botella (arriba a la
derecha) tapaba más de media insignia «+1». Mirando todas las situaciones de las capturas con
`ZoneLabelTest`, a 360 dp el aviso también tapaba dos «+7» del Glaciar (una entera y otra casi) y
rozaba la «+11» de los Picos. Y, sin aviso, el cartel de la zona siguiente tapaba casi entera una
«+7» del Glaciar. Ya pasaba antes de la mejora visual 3. A 392 dp no pasaba.

### Lo que cambia

- **Las insignias se apartan del aviso y del cartel de la zona**, como ya se apartaban de la
  leyenda: si en su lado las tapa uno de ellos, pasan al otro lado de su remonte.
- **Si las tapa en los dos lados**, van justo encima o justo debajo de lo que las tapa, a un lado
  de su remonte: lo que quede más cerca de su sitio. Encima, como mucho hasta el borde de arriba de
  la montaña. Si lo que las tapa en los dos lados es la leyenda, como antes: justo a su derecha.
- **Del aviso cuenta lo que se ve**: una pastilla de 32 dp de alto en medio de su zona de toque de
  48 dp (`NOTICE_TOUCH_PAD_DP`: 8 dp por arriba y por abajo). Con la zona de toque entera, la «+11»
  de los Picos tendría que bajar hasta debajo del aviso, lejos de su remonte; así sube 2,5 dp.
- **El cartel de la zona se coloca antes de dibujar las insignias** (`placeZoneLabel`), como la
  leyenda. Se sigue dibujando encima de todo, y se toca donde se dibuja.
- No se crea nada en cada frame.

Lo que se ha descartado:

- Mirar la zona de toque del aviso, no lo que se ve: es más simple (sin el margen de 8 dp), pero
  aparta insignias que no se tapan, y alguna, lejos de su remonte.
- Mover el aviso: es de la pantalla, no de la montaña, y en otro sitio taparía otras cosas.
- Esconder la insignia tapada: se pierde lo que dice.
- Dibujar la insignia encima del aviso: no se puede, el aviso va en otra capa, encima de la montaña.

En las capturas solo cambian las de 360 dp:

- **La Cumbre** (la montaña, la pantalla entera y las tres de la letra grande): la «+1» se ve
  entera, justo debajo del aviso y al lado de su remonte.
- **El Glaciar**: una «+7» pasa al otro lado de su remonte, a la izquierda del aviso. La otra, la de
  un remonte que acaba debajo del aviso, sube justo encima de él.
- **Los Picos** (la montaña, la pantalla entera, la entrada del teleférico y la pantalla de la Gran
  Estación): la «+11» sube 2,5 dp y ya no roza el aviso.

En ninguna captura sale el Glaciar a 360 dp sin aviso. Ahí, la «+7» que tapaba el cartel sale ahora
justo debajo de él, al lado de su remonte; está en la hoja de antes y después, dibujado aparte.

A 392 dp no cambia ninguna. De las capturas de después de `docs/img/visual3/despues/` cambian, a
360 × 640, la Cumbre, el Glaciar, los Picos y la entrada del teleférico, y en la galería, la Cumbre,
la Gran Estación y la letra al 200 %. Antes y después:
[docs/img/visual3/aviso_insignia.png](img/visual3/aviso_insignia.png).

### Coste

Con `RenderCostTest`, en la Gran Estación con los Picos y con la cámara quieta. Ahí no hay aviso ni
cartel, y no se mueve ninguna insignia: lo nuevo es colocar el cartel antes (el mismo trabajo, en
otro momento) y unas comparaciones más por insignia.

En la misma carpeta, alternando el código de antes y el de ahora, una vuelta para calentar y tres
más:

| Cámara quieta | Antes | Ahora |
|---|---|---|
| Grabado, de media | 299–379 µs | 334–370 µs |
| Grabado, el frame típico | 292–348 µs | 307–329 µs |
| Pintado | 7,31–8,29 ms | 7,68–8,90 ms |

Vuelta a vuelta, el grabado de media va de un 4 % menos a un 12 % más, y el del frame típico, de un
5 % menos a un 5 % más (de media, igual). El pintado sale de un 3 a un 7 % más, aunque se dibuja lo
mismo: es ruido. La máquina iba más lenta que en el apartado 13, y con el mismo código los números
cambiaban hasta un 27 % de una vuelta a otra. Dentro del 25 %. En el frame típico se siguen creando
64 bytes.

### Tests

- **`ZoneLabelTest`**: el test de las insignias se llama ahora «ni la leyenda ni el aviso ni el
  cartel tapan ninguna insignia». Mira también el aviso tal y como se ve y el cartel de la zona,
  también en los frames sin leyenda. Y, como antes, que ninguna insignia, se haya movido o no, tape
  un cable, la fila de una cola o la señal de una pista. Las situaciones, los dos móviles, las dos
  densidades, los tres avisos (ninguno, uno normal y uno muy ancho) y las dos letras son los de los
  apartados 13 y 14.
  - Con el código de antes, falla en 42 casos, todos a 360 dp: 30 del aviso (8 en la Cumbre, 6 en
    los Picos y 16 en el Glaciar) y 12 del cartel (en el Glaciar). Ninguno de la leyenda, ni de
    cables, colas o señales.

Pasan todos los tests (JVM y `-PuiTests`), también a 360 dp.

## 16. Después: plegar el panel sin tirones

Al plegar o desplegar el panel de compras, la montaña iba a tirones. El panel cambia de alto con
una animación de 250 ms (`animateContentSize`), y con él cambia el lienzo de la montaña, en cada
frame. Con la cámara quieta, el fondo es un cuadro entero del tamaño del lienzo (apartado 12). Con
otro alto hacía falta otro cuadro, así que se pintaba uno entero en cada frame de la animación.

Medido en la JVM, en el lienzo de un móvil de 392 × 850 (de 425 a 681 dp de alto al plegar), con
la Gran Estación con los Picos y con la primera partida: `renderer.draw` grababa cada frame de la
animación en 32–70 ms (de media, 45–54 ms), frente a menos de medio milisegundo con el panel quieto.
Todos los frames de la animación pasaban de su tiempo: los 15 a 60 Hz (16,7 ms) y los 29 que cambian
de alto a 120 Hz (8,3 ms). Casi todo es rellenar píxeles: los degradados del cielo, la luz y la plaza
van a toda pantalla. Los trazados y los pinceles cuestan 1–2 ms.

### Lo que cambia

- **Mientras cambia el alto, como mientras se mueve la cámara:** el cielo, la luz y la plaza van en
  directo, y la montaña sale de un cuadro aparte, solo la montaña, que se dibuja donde la pone la
  cámara (`Backdrop.resizeFrame`).
- **Ese cuadro tiene la montaña de los dos altos del panel.** Se pinta en el primer frame, con lo
  que se ve con el panel desplegado y plegado (con 2 dp de holgura), y sirve hasta el final y
  también para volver. Para eso, la pantalla le dice al fondo cuánto cambia el alto: lo que ocupan
  la lista y su raya (`panelRoom`, en `ShopPanel`), el mismo número con el que se dibujan.
- **Si la escala no cambia con el alto** (lo normal en un móvil en vertical), ese cuadro se dibuja
  tal cual, a píxeles enteros, sin interpolar: se ve igual que pintado en directo.
- **Al acabar** (3 frames con el mismo alto, `CALM_FRAMES`), el cuadro entero se hace con esa
  montaña ya pintada, el cielo, la luz y la plaza, sin repintarla (`resizeAt`). Si la escala ha
  cambiado, o las pinceladas (van algo más gruesas de cerca, y en un lienzo bajo eso depende del
  alto), se pinta entero, una vez.
- **Se guarda también el cuadro entero del otro alto.** Al volver a plegar o desplegar, ya está: no
  se pinta nada.
- Todo sigue siendo un cuadro por frame como mucho. Mientras cambia el alto, cada frame crea unos
  20 KB: lo que depende del tamaño del lienzo, como los degradados, se rehace para el alto nuevo.
  Con el panel quieto, lo mismo que antes.

Cuántos cuadros se pintan: la primera vez que se pliega o se despliega después de mover la cámara
(al abrir la app, al abrir una zona o al llegar a una estación), dos: la montaña, en el primer frame,
y el cuadro entero, al acabar. Después, ninguno: plegar y desplegar ya no pinta nada.

Lo que se ha descartado:

- **Repintar el fondo a menos resolución mientras cambia el alto:** como casi todo es rellenar
  píxeles, a media resolución seguía costando 17–23 ms por frame, y a un cuarto, 6–9 ms, borroso.
- **Estirar el cuadro entero de antes:** la plaza va abajo, fija, y la montaña sube o baja con la
  cámara; estirado, todo se deforma.
- **Pintar la montaña de los dos altos de antemano**, al parar la cámara: costaría un cuadro más cada
  vez que para, aunque no se pliegue nunca, y un frame lento en otro momento.

### Coste

Con un frame grabado como en `RenderCostTest` (`renderer.draw` entero, con los puntos), en el
lienzo de un móvil de 392 × 850, con la Gran Estación con los Picos y con la primera partida, a 60 y
a 120 Hz. El panel se pliega, se despliega y se vuelve a plegar, con la curva de su animación. El
renderer es nuevo, como al abrir la app, y el JIT ya está caliente (con otro renderer):

| Plegar y desplegar (JVM) | Antes | Ahora |
|---|---|---|
| Cada frame mientras cambia el alto | 32–70 ms (de media, 45–54 ms) | 0,1–2,5 ms (el peor, 7,8 ms) |
| Frames lentos la primera vez | todos (15 a 60 Hz, 29 a 120 Hz) | 2: el primero, 30–88 ms, y uno al acabar, 29–83 ms |
| Frames lentos las veces siguientes | todos | ninguno |

Lo de antes es de la misma prueba, con el panel plegado y desplegado varias veces antes de medir.
Los dos frames lentos de ahora son los dos cuadros que se pintan: la montaña de los dos altos y el
cuadro entero plegado.

**Con el panel quieto, lo mismo que antes.** Con `RenderCostTest`, en la Gran Estación con los Picos
y con la cámara quieta, alternando el código de antes (el commit anterior) y el de ahora, siete
vueltas:

| Cámara quieta, mediana de 7 vueltas | Antes | Ahora |
|---|---|---|
| Grabado, de media | 276 µs | 287 µs |
| Grabado, el frame típico | 258 µs | 259 µs |
| Pintado | 6,57 ms | 6,49 ms |

Vuelta a vuelta, el grabado va de un 27 % menos a un 48 % más: es ruido de la máquina. Dentro del
25 %. La escena no es del todo la misma: con el reparto nuevo de los esquiadores (en el README,
«Esquiadores por todas las pistas»), los puntos van por otras pistas (340 en vez de 389). Lo que
hace el fondo con el panel quieto no cambia: dibuja su cuadro entero, tal cual.

**Memoria.** Con el panel quieto se guardan hasta tres cuadros en vez de uno: el entero de cada alto
del panel y la montaña de los dos altos. En un móvil de 1080 px de ancho son unos 21 MB, en vez de
5–8 MB; mientras se mueve la cámara ya se usaban unos 20 MB (tres cuadros con margen). Al mover la
cámara, la montaña de los dos altos se suelta.

### Tests

- **`BackdropTest`**, dos nuevos:
  - «al plegar y desplegar el panel no se pinta nada mientras cambia el alto»: en un móvil de
    392 × 850, con la cámara quieta, pliega el panel (15 frames, con la curva de la animación del
    panel), lo despliega y lo vuelve a plegar. Solo se pintan dos cuadros, la primera vez: la
    montaña de los dos altos, en el primer frame, y el cuadro entero plegado, al acabar. Mientras
    cambia el alto no hay cuadro entero, y cada frame se ve igual que pintado en directo (salvo el
    redondeo de juntar la montaña con el cielo); quieto otra vez, también.
  - «en una pantalla baja plegar el panel acaba igual que en directo aunque cambie la escala»: lo
    mismo en 360 × 640, en la Cumbre de la primera estación, donde la cámara se acerca al plegar.
    Cuenta los mismos cuadros y, quieto, se ve igual que en directo.
  - Con el arreglo apagado (el fondo como antes), los dos fallan en el primer frame: hay cuadro
    entero, recién pintado.
- **`GameScreenTest`**, uno nuevo: al plegar el panel, la montaña gana justo lo que ocupaban la lista
  y su raya (`panelRoom`), y al desplegarlo vuelve a su alto. Es el número que usa el fondo.
- Siguen pasando los demás de `BackdropTest`: el fondo quieto es igual que en directo, al mover la
  cámara se pintan los mismos cuadros y no se ve el borde de ninguno.

Pasan todos los tests (JVM y `-PuiTests`), también a 360 dp.

### Limitación

En una pantalla baja (360 × 640) y en las zonas de arriba, la escala cambia con el alto: con el
panel plegado, la cámara se acerca. Mientras dura la animación, la montaña sale del cuadro de la
escala más pequeña, ampliado, y los pinos y las pinceladas se ven algo más grandes y menos nítidos;
al acabar, el cuadro entero se pinta de nuevo y se ven como siempre. En un móvil de 360 dp de los de
ahora (unos 780 dp de alto), la escala no cambia.
