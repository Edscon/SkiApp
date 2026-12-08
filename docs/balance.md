# Balance de SkiApp

Todos los números de la economía están en un único archivo:
[`app/src/main/java/com/skiapp/data/Balance.kt`](../app/src/main/java/com/skiapp/data/Balance.kt).
Los mapas (`FirstMountain.kt`, `GreatMountain.kt`) solo dicen **dónde** está cada ranura (geometría y
grafo), y `SkierSim.kt` solo tiene constantes visuales de los puntos: ninguno cambia cuánto se gana.
`Station.kt` junta, para cada estación, su mapa con sus tablas de `Balance.kt`.

Este documento recoge las fórmulas, las tablas, el ritmo medido por el test y cómo ajustarlo.

Las cifras van en la escala larga, como en el juego: K (mil), M (millón), mil M (mil millones,
10⁹), B (billón, 10¹²), mil B (10¹⁵), T (trillón, 10¹⁸)…

---

## 1. Fórmulas

La economía se calcula con tasas agregadas (`Economy.of(state)`), no simulando a cada esquiador,
así que escala a millones y el progreso offline es exacto.

```
precio_zona     = priceMult de la zona abierta              (×1 · ×2,5 · ×7,5; los Picos, ×25)
forfait         = 5 € × precio_zona × mejoras de forfait
gasto           = Σ servicios (gasto × unidades × mejora del servicio) × precio_zona   (€ por esquiador)
afluencia       = Σ generadores (tasa × unidades × hitos × mejora del generador)       (esq/min)
demanda         = afluencia × mult_reputación × mult_variedad × mejoras de afluencia
capacidad       = mín(Σ capacidad de remontes, Σ capacidad de pistas)
atendidos       = mín(demanda, capacidad)                       ← solo pagan estos
ocupación       = demanda / capacidad
satisfacción    = 1                si ocupación' ≤ 1
                  1 / ocupación'²  si no               (ocupación' = ocupación / tolerancia a la cola)
                  y nunca menos que el suelo de las mejoras (Cañones de nieve: 60 %)
mult_permanente = 1 + 2 % × Cristales ganados en total + 1 % × logros   (gastarlos no lo baja)
mult_nevada     = ×3 mientras nieva (1 min tras tocar la nube); ×1 si no
mult_turbo      = ×2 mientras quede Turbo (1 h por anuncio visto, hasta 4 h); ×1 si no
mult_compra     = ×2 con «Ingresos ×2 para siempre» comprado (tienda con dinero real); ×1 si no
mult_ingresos   = mult_permanente × mult_nevada × mult_turbo × mult_compra
                                                                    (todo pasa por Modifiers.of)
ingresos (€/s)  = atendidos / 60 × (forfait + gasto × satisfacción) × mult_ingresos
toque (€)       = forfait × mult_toque × mult_ingresos + parte_toque × ingresos/s
                                                                       (parte_toque = 1 % + mejoras)
cuello botella  = ninguno si ocupación ≤ 1; si no, el menor de remontes / pistas
```

**Reputación** (0–5 ★, empieza en 2,5). En cada tick se acerca a `satisfacción × 5` con una
constante de tiempo de 20 s: `rep += (objetivo − rep) × (1 − e^(−dt/20))`. Así recorre el ~95 % del
camino en un minuto. Multiplica la afluencia: `mult_reputación = 0,5 + rep / 5` (×0,5 con 0 ★,
×1,5 con 5 ★).

**Variedad.** Según los colores distintos de pista abiertos, la afluencia sube
+0 % / +0 % / +10 % / +25 % / +50 % / +75 % (0 / 1 / 2 / 3 / 4 / 5 colores). El quinto color, el
snowpark, solo está en la Gran Estación.

**Costes**

| Qué | Fórmula |
|---|---|
| Generadores | `base × 1,25ⁿ`. Hitos: ×2 al tener 10, 25, 50 y 100 unidades (acumulables) |
| Servicios | `base × 1,25ⁿ` |
| Compra ×10 / Máx | Serie geométrica `base · rⁿ · (rᵏ − 1) / (r − 1)`. Máx = el mayor k que se puede pagar |
| Remontes | Cada nivel es el tipo siguiente: `coste del tipo × costMult de la zona`. Construir (nivel 0 → 1) incluye abrir su pista principal |
| Telecabina +k | Más allá del último tipo de la estación: capacidad `950 × 1,5ᵏ`, coste `350 K € × 2,5ᵏ` (× zona). En la Gran Estación, «Teleférico +k»: `1.600 × 1,5ᵏ` y `1,1 M € × 2,5ᵏ` |
| Pistas | Capacidad `base(dificultad) × capacityMult × 1,6^(nivel−1)`. Abrir: `coste(dificultad) × costMult`. Nivel n → n+1: `apertura × 1,5 × 2,2^(n−1)` |

**Progreso offline.** Al volver se gana al ritmo del momento del cierre:
`ingresos/s × mín(ausencia, tope)`, con tope de 4 h: +4 h con la mejora *Vigilancia nocturna* y
+4 h con la ventaja *Guardas nocturnos*, hasta 12 h. Los tiempos negativos (cambios de hora) cuentan
como 0. El aviso «Mientras no estabas…» solo sale si la ausencia
pasa de 60 s y se ganó algo. Si hay dos ausencias seguidas sin cerrar el aviso, se suman.

Fuera de la app no nieva, pero el Turbo sí corre, así que la ausencia se parte donde se acaba:

```
contado = mín(ausencia, tope)
con_turbo = mín(Turbo que quedaba, contado)
ganado = ingresos/s con Turbo × con_turbo + ingresos/s sin Turbo × (contado − con_turbo)
Turbo al volver = máx(0, Turbo que quedaba − ausencia)     ← la ausencia entera, aunque pase del tope
```

«Doblar (ver anuncio)» suma otra vez `ganado`, una sola vez por aviso.

El aviso «Tu estación está a tope» (se apaga en Ajustes) se programa al salir para `salida + tope`:
desde ese momento ya no se gana nada más. Si no hay nada que ganar (ingresos 0), no se programa.

**Temporadas y Cristales.** Con la última zona abierta se puede cerrar la temporada. La estación
vuelve a empezar y se cobran:

```
Cristales = ⌊ 7 × (ganado en la temporada / base)^(1/8) × mult_prensa × mult_anuncio ⌋
            (base = 1 mil M € en la primera estación y 1 B € en la Gran Estación;
             mult_prensa = ×1,1 con la ventaja Prensa especializada;
             mult_anuncio = ×1,25 si se cierra viendo un anuncio)
```

En la primera estación:

| Ganado en la temporada | Cristales |
|---:|---:|
| 1 mil M € | 7 |
| 1 B € | 16 |
| 10 B € | 22 |
| 100 B € | 29 |
| 1 mil B € | 39 |

Es una raíz muy suave: ganar diez veces más solo da un 33 % más de Cristales. Alargar la temporada
compensa cada vez menos, y lo que más rinde es cerrarla cuando los Cristales por hora dejan de subir.
Cada Cristal ganado da +2 % de ingresos para siempre (`mult_permanente`), aunque luego se gaste en
la tienda. Cada logro suma otro +1 % al mismo bonus. En la Gran Estación se gana a otra escala, y
con una base mil veces mayor sus temporadas dan unos 45–50 Cristales.

---

## 2. Tablas

### Generadores de afluencia

| Generador | Coste base | esq/min por unidad |
|---|---:|---:|
| Taquillero | 20 € | 2 |
| Cartel en la carretera | 220 € | 9 |
| Web de reservas | 15 K € | 48 |
| Autobús desde la ciudad | 600 K € | 250 |
| Agencia de viajes | 22 M € | 1.300 |
| Hotel a pie de pista | 500 M € | 7.000 |
| Tren de la nieve | 8 mil M € | 38.000 |
| Aeropuerto regional | 240 mil M € | 210.000 |

Cada unidad cuesta un 25 % más que la anterior (`GENERATOR_GROWTH`). Cada tipo cuesta mucho más que
el anterior porque sale cuando los ingresos ya son mucho mayores. Los precios están hechos para que
subir la demanda un 10 % cueste más o menos lo mismo que subir la capacidad un 10 %: más baratos,
Máx compraba docenas de golpe y la demanda se disparaba (ver §4, «La afluencia no se dispara», y
§6, «Afluencia más cara»).

### Servicios

El gasto es por esquiador atendido y por unidad, antes del multiplicador de precios de la zona.

| Servicio | Zona | Coste base | Gasto por unidad |
|---|---|---:|---:|
| Cafetería | Debutantes | 200 € | 0,5 € |
| Alquiler de material | Debutantes | 2,2 K € | 1,5 € |
| Escuela de esquí | Zona media | 28 K € | 4,5 € |
| Tienda | Zona media | 380 K € | 13 € |
| Restaurante panorámico | Cumbre | 300 M € | 40 € |
| Après-ski | Cumbre | 4 mil M € | 120 € |

### Tipos de remonte

| Nivel de tipo | Tipo | Plazas | Capacidad (esq/min) | Coste en la zona 1 |
|---:|---|---:|---:|---:|
| 0 | Cinta | 1 | 10 | 60 € |
| 1 | Telesquí | 1 | 24 | 120 € |
| 2 | Telesilla 2 | 2 | 60 | 900 € |
| 3 | Telesilla 4 | 4 | 150 | 6,5 K € |
| 4 | Telesilla 6 desembragable | 6 | 380 | 48 K € |
| 5 | Telecabina | 8 | 950 | 350 K € |
| 5 + k | Telecabina +k | 8 | 950 × 1,5ᵏ | 350 K € × 2,5ᵏ |

### Pistas

| Dificultad | Capacidad a nivel 1 (zona 1) | Coste de apertura (zona 1) |
|---|---:|---:|
| Verde | 12 esq/min | 50 € |
| Azul | 16 esq/min | 300 € |
| Roja | 20 esq/min | 2,5 K € |
| Negra | 24 esq/min | 15 K € |

### Zonas

| Zona | Coste de apertura | Precios (forfait y servicios) | Capacidad de sus ranuras | Coste de sus ranuras |
|---|---:|---:|---:|---:|
| Debutantes | — | ×1 | ×1 | ×1 |
| Zona media | 100 K € | ×2,5 | ×5 | ×120 |
| Cumbre | 8 mil M € | ×7,5 | ×60 | ×900 |

### Ranuras del mapa (`MountainMap.kt`)

| Remonte | Zona | Se construye como | Abre la pista | Requisito |
|---|---|---|---|---|
| Debutantes | 1 | Cinta (ya construido al empezar) | Conejo (verde) | — |
| El Prado | 1 | Telesquí | Prado (azul) | — |
| El Collado | 2 | Telesquí | Pinar (azul) | — |
| El Bosque | 2 | Telesquí | Bosque (azul) | — |
| La Cumbre | 3 | Telesilla 2 | Cumbre (roja) | El Collado |
| El Glaciar | 3 | Telesilla 2 | Glaciar (negra) | El Bosque |

Pistas: Conejo y Ardilla (verdes) y Prado y Mirador (azules) en Debutantes. Pinar y Bosque (azules)
y Collado y Rebeco (rojas) en la Zona media. Cumbre (roja) y Águila, Glaciar y Diablo (negras) en la
Cumbre.

### Mejoras únicas (27)

| Mejora | Coste | Efecto | Aparece con |
|---|---:|---|---|
| TPV rápido | 60 € | Toque ×2 | 25 toques |
| Engrase de cables | 1,2 K € | Capacidad de remontes ×1,25 | 3 niveles de remonte en total |
| Máquina pisapistas | 2,5 K € | Capacidad de pistas ×1,2 | 3 pistas abiertas |
| Uniformes para taquilleros | 3 K € | Taquillero ×2 | 10 × Taquillero |
| Forfait digital | 7,5 K € | Afluencia ×1,25 | 5 K € ganados |
| Menú del día | 10 K € | Cafetería ×2 | 10 × Cafetería |
| Tarjeta de fidelidad | 15 K € | Toque +2 % de los ingresos/s | 500 toques |
| Carteles luminosos | 33 K € | Cartel en la carretera ×2 | 10 × Cartel en la carretera |
| Material premium | 80 K € | Alquiler de material ×2 | 10 × Alquiler de material |
| Megafonía de colas | 100 K € | Tolerancia a la cola ×1,1 | 60 K € ganados |
| Cañones de nieve | 250 K € | Satisfacción mínima 60 % | Zona media |
| Vigilancia nocturna | 300 K € | Tope offline +4 h | Zona media |
| Torniquetes automáticos | 800 K € | Capacidad de remontes ×1,25 | Zona media y 8 niveles de remonte en total |
| Patrulla de pistas | 1,2 M € | Capacidad de pistas ×1,25 | 6 pistas abiertas |
| Forfait de temporada | 2 M € | Forfait ×1,5 | Zona media y 1 M € ganados |
| Web en varios idiomas | 2,25 M € | Web de reservas ×2 | 10 × Web de reservas |
| Monitores titulados | 3 M € | Escuela de esquí ×2 | 10 × Escuela de esquí |
| App de la estación | 10 M € | Toque +3 % de los ingresos/s | 2.000 toques |
| Escaparate en la plaza | 40 M € | Tienda ×2 | 10 × Tienda |
| Autobuses eléctricos | 90 M € | Autobús desde la ciudad ×2 | 10 × Autobús desde la ciudad |
| Marca de lujo | 150 M € | Forfait ×2 | Cumbre |
| Paquetes con hotel | 3,3 mil M € | Agencia de viajes ×2 | 10 × Agencia de viajes |
| Terraza al sol | 10 mil M € | Restaurante panorámico ×2 | 10 × Restaurante panorámico |
| Spa del hotel | 75 mil M € | Hotel a pie de pista ×2 | 10 × Hotel a pie de pista |
| DJ en la terraza | 150 mil M € | Après-ski ×2 | 10 × Après-ski |
| Tren directo | 1,2 B € | Tren de la nieve ×2 | 10 × Tren de la nieve |
| Vuelos chárter | 36 B € | Aeropuerto regional ×2 | 10 × Aeropuerto regional |

La mejora ×2 de un generador cuesta 150 veces su precio base (`GENERATOR_UPGRADE_COST`), más o menos
la mitad de lo que costarían otras 10 unidades. Sale al tener 10, y dobla de golpe los esquiadores
de ese tipo: más barata, en cuanto salía subía la demanda la mitad de la capacidad por unos segundos
de ingresos.

### Ventajas de la tienda (8, 415 Cristales en total)

Se compran una vez con Cristales en la hoja Progreso y duran toda la partida.

| Ventaja | Cristales | Efecto | Se nota |
|---|---:|---|---|
| Capital inicial | 5 | Empiezas cada temporada con 50 K € | desde la temporada siguiente |
| Plantilla fija | 10 | Empiezas cada temporada con 10 Taquilleros | desde la temporada siguiente |
| Remonte renovado | 20 | La Cinta empieza 2 tipos más arriba (Telesilla 2) | desde la temporada siguiente |
| Guardas nocturnos | 30 | +4 h de tope de progreso offline | al momento |
| Meteorólogo propio | 40 | Las nubes de nevada pasan el doble de a menudo (cada 4–7,5 min) | al momento |
| Proveedores de confianza | 60 | Mejoras únicas a mitad de precio | al momento |
| Prensa especializada | 100 | +10 % de Cristales al cerrar la temporada | al momento |
| Accesos abiertos | 150 | Empiezas cada temporada con la Zona media abierta | desde la temporada siguiente |

### La Gran Estación

Se estrena al cerrar una temporada con **90 Cristales ganados** en total
(`GREAT_STATION_CRYSTALS`). Tiene todo lo de la primera estación, con estas diferencias.

**Zonas** (`greatZones`)

| Zona | Coste de apertura | Precios | Capacidad de sus ranuras | Coste de sus ranuras |
|---|---:|---:|---:|---:|
| Valle | — | ×1 | ×1 | ×1 |
| Lagos | 1 M € | ×2,5 | ×5 | ×110 |
| Glaciar | 220 mil M € | ×7,5 | ×60 | ×1.200 |
| Picos | 5 mil B € | ×25 | ×800 | ×15.000 |

**Teleférico.** Un tipo de remonte más, después de la Telecabina: 40 plazas, 1.600 esq/min y
1,1 M € en la zona 1. Desde ahí, «Teleférico +k».

**Ranuras del mapa** (`GreatMountain.kt`)

| Remonte | Zona | Se construye como | Abre la pista | Requisito |
|---|---|---|---|---|
| El Valle | 1 | Cinta (ya construido al empezar) | Corzo (verde) | — |
| La Solana | 1 | Telesquí | Solana (azul) | — |
| Los Abedules | 1 | Telesquí | Abedul (roja) | — |
| El Ibón | 2 | Telesquí | Ibón (azul) | — |
| La Laguna | 2 | Telesquí | Laguna (azul) | — |
| La Morrena | 3 | Telesilla 2 | Morrena (roja) | El Ibón |
| Los Seracs | 3 | Telesilla 2 | Seracs (negra) | La Laguna |
| El Hielo | 3 | Telesilla 2 | Hielo (roja) | La Solana |
| Pico Norte | 4 | Telesilla 4 | Cara Norte (negra) | La Morrena |
| De pico a pico | 4 | Teleférico | Vértigo (negra) | Pico Norte |

Pistas (20): Corzo y Liebre (verdes), Solana y Arroyo (azules) y Abedul (roja) en el Valle. Ibón y
Laguna (azules), Nutria y Garza (rojas) y el Parque del Lago (snowpark) en los Lagos. Morrena e Hielo
(rojas), Grieta y Seracs (negras) y Cornisa (snowpark) en el Glaciar. Helada (roja) y Cara Norte,
Corredor, Vértigo y Gran Bajada (negras) en los Picos.

**Snowpark.** 20 esq/min a nivel 1 y 8 K € de apertura en la zona 1 (entre la roja y la negra), y
cuenta como quinto color para la variedad.

**Generadores y servicios nuevos**

| Qué | Zona | Coste base | Efecto por unidad |
|---|---|---:|---:|
| Tren de alta velocidad (generador) | — | 10 B € | 1,2 M esq/min |
| Vuelos internacionales (generador) | — | 140 B € | 6,5 M esq/min |
| Balneario (servicio) | Glaciar | 50 mil M € | 360 € |
| Helisquí (servicio) | Picos | 700 mil M € | 1.100 € |

**Mejoras nuevas (15)**, además de las 27 de siempre:

| Mejora | Coste | Efecto | Aparece con |
|---|---:|---|---|
| Escuela de freestyle | 10 M € | Afluencia ×1,25 | Lagos |
| Forfait de los Lagos | 50 M € | Forfait ×1,5 | Lagos |
| Pistas más anchas | 200 M € | Capacidad de pistas ×1,25 | Lagos y 9 pistas abiertas |
| App con mapa en vivo | 1 mil M € | Toque +5 % de los ingresos/s | 5.000 toques |
| Cabinas XL | 20 mil M € | Capacidad de remontes ×1,25 | Glaciar |
| Pisapistas con GPS | 50 mil M € | Capacidad de pistas ×1,25 | Glaciar |
| Forfait del Glaciar | 500 mil M € | Forfait ×2 | Glaciar |
| Colas VIP | 1 B € | Tolerancia a la cola ×1,2 | Glaciar |
| Termas romanas | 5 B € | Balneario ×2 | 10 × Balneario |
| Segundo helicóptero | 70 B € | Helisquí ×2 | 10 × Helisquí |
| Campeonato del mundo | 100 B € | Afluencia ×1,5 | 100 B € ganados |
| Tren exprés | 1,5 mil B € | Tren de alta velocidad ×2 | 10 × Tren de alta velocidad |
| Aeropuerto propio | 21 mil B € | Vuelos internacionales ×2 | 10 × Vuelos internacionales |
| Innivación total | 30 mil B € | Satisfacción mínima 75 % | Picos |
| Forfait de los Picos | 50 mil B € | Forfait ×2 | Picos |

### Logros

Son 30 (`Balance.achievements`). Cada uno da +1 % de ingresos para siempre (`ACHIEVEMENT_BONUS`) y
se conserva al cerrar la temporada y al mudarse. Van en el orden en que llegan al ritmo del bot, que
es también el de la lista en Progreso.

| Logro | Objetivo | Bot |
|---|---|---:|
| Primer Taquillero | 1 Taquillero | 0 h 00 min |
| Primera mejora | 1 mejora | 0 h 00 min |
| Primer servicio | 1 servicio cualquiera | 0 h 01 min |
| Primera telesilla | un remonte en Telesilla 2 | 0 h 02 min |
| Cinco estrellas | 4,95 ★ de reputación (el HUD enseña 5,0) | 0 h 03 min |
| Mil forfaits | 1.000 toques en la Taquilla, en toda la partida | 0 h 08 min |
| Zona media | abrir la Zona media | 0 h 26 min |
| 1.000 € por segundo | ingresos de 1.000 €/s | 0 h 31 min |
| 1.000 esquiadores | 1.000 esq/min atendidos | 0 h 32 min |
| Primera telecabina | un remonte en Telecabina | 0 h 41 min |
| 1 M € por segundo | ingresos de 1 M €/s | 0 h 52 min |
| Quince mejoras | 15 mejoras en una temporada | 1 h 06 min |
| 100.000 esquiadores | 100.000 esq/min atendidos | 1 h 23 min |
| La Cumbre | abrir la Cumbre | 1 h 38 min |
| Los cuatro colores | pistas verde, azul, roja y negra abiertas a la vez | 1 h 38 min |
| Todos los servicios | al menos 1 de cada servicio de la estación | 1 h 44 min |
| 1 mil M € por segundo | ingresos de 1 mil M €/s | 1 h 54 min |
| Primera temporada | cerrar 1 temporada | 2 h 50 min |
| Primera ventaja | comprar 1 ventaja | 2 h 50 min |
| La Gran Estación | estrenarla | 6 h 39 min |
| Primer teleférico | un remonte en Teleférico | 6 h 52 min |
| Snowpark | abrir un snowpark | 6 h 52 min |
| El Glaciar | abrir el Glaciar | 7 h 48 min |
| 1 B € por segundo | ingresos de 1 B €/s | 8 h 11 min |
| Los Picos | abrir los Picos | 8 h 59 min |
| Helisquí | 1 Helisquí | 8 h 59 min |
| 100 Cristales | 100 Cristales ganados en total | 9 h 45 min |
| 300 Cristales | 300 Cristales ganados en total | 15 h 58 min |
| Diez temporadas | cerrar 10 temporadas | 17 h 08 min |
| Tienda completa | las 8 ventajas | 18 h 08 min |

Las barras de Progreso enseñan cuánto falta (`Achievements.progress`, de 0 a 1). Abrir una zona y
estrenar la Gran Estación miden el dinero o los Cristales que faltan, pero se quedan en el 99 %
hasta hacerlo.

### Nevadas

| Constante | Valor |
|---|---|
| Entre una nube y la siguiente (`CLOUD_MIN_SECONDS`–`CLOUD_MAX_SECONDS`) | 8–15 min de juego, al azar; la mitad con «Meteorólogo propio» |
| Primera nube de cada temporada | a los 8 min (`Weather()` empieza con `CLOUD_MIN_SECONDS`) |
| Lo que tarda la nube en cruzar (`CLOUD_SECONDS`) | 20 s |
| Nevada (`SNOW_SECONDS`) | 60 s |
| Ingresos y toques durante la nevada (`SNOW_MULT`) | ×3 |

Los tres contadores (`GameState.weather`) son segundos de juego: solo bajan en el tick, con la app
abierta. Fuera de la app no nieva (el progreso offline va sin el ×3) y la nube no se acerca, así
que cambiar la hora del móvil no hace nada. Si la nube se escapa, la siguiente se sortea igual que
si se hubiera tocado.

### Anuncios recompensados

Siempre opcionales y solo si hay un anuncio cargado. Salen desde la primera vez que se abre la Zona
media (`Unlocks.ADS`); antes no se pide ni el consentimiento.

| Constante | Valor |
|---|---|
| Turbo por anuncio (`TURBO_SECONDS`) | 1 h |
| Tope del Turbo (`TURBO_MAX_SECONDS`) | 4 h: se puede ver otro anuncio cuando quedan 3 h o menos |
| Ingresos y toques con Turbo (`TURBO_MULT`) | ×2 (×6 si además nieva; con el ×2 comprado, ×4 y ×12) |
| «Doblar» lo ganado fuera | ×2, una vez por aviso |
| Cristales al cerrar viendo un anuncio (`AD_CRYSTAL_MULT`) | ×1,25 sobre la fórmula, redondeado hacia abajo |

El Turbo se guarda como los segundos que quedan (`Progress.turboSeconds`). Jugando lo gasta el
tick; con la app cerrada, la ausencia (ver §1). Sigue al cerrar la temporada y al estrenar la Gran
Estación.

### Tienda con dinero real (`Products.kt`)

Detalles, precios y por qué en [tienda.md](tienda.md). Lo que toca al balance:

| Constante | Valor |
|---|---|
| Packs de Cristales | 25, 80 y 200 (0,99 €, 2,99 € y 5,99 €); la oferta, 120 (2,99 €) |
| Ingresos y toques con el ×2 comprado (`DOUBLE_MULT`) | ×2, para siempre y también con la app cerrada; se suma al Turbo y a la nevada |
| La oferta sale con (`OFFER_MIN_PLAY_SECONDS`) | 30 min de juego en total, la Cumbre abierta alguna vez y ventajas por comprar; una vez al día |
| Aviso de la oferta (`OFFER_BANNER_MILLIS`) | 10 s |
| Calma tras una compra (`QUIET_AFTER_PURCHASE_MILLIS`) | 10 s sin oferta |

Los Cristales comprados van a los que se gastan (`crystals`), nunca a los ganados
(`crystalsEarned`): no suben `mult_permanente` ni cuentan para los 90 de la Gran Estación. Por eso
un pack solo adelanta las ventajas.

### Otras constantes

| Constante | Valor |
|---|---|
| Tick del motor | 0,1 s (10 Hz); el render va a cada frame |
| Autoguardado | cada 15 s y al pasar a segundo plano |
| Forfait base · parte del toque | 5 € · 1 % de los ingresos/s |
| Reputación | empieza en 2,5 ★, máx. 5 ★, τ = 20 s, multiplicador ×0,5–×1,5 |
| Offline | tope 4 h; «Mientras no estabas…» a partir de 60 s de ausencia; «Tu estación está a tope» al llenarse el tope |
| Puntos (solo visual) | máx. 400 a la vez, con los que van tapados en estaciones y cabinas (la escala deja unos 200 a la vista); 3–6 bajadas por esquiador; escala 1 · 2 · 3 · 5 · 10 · 20 · 30 · 50…; en cola se vuelven naranjas a los 8 s y rojos a los 14 s, y se marchan a los 20 s |

---

## 3. Desbloqueo progresivo (`Unlocks.kt`)

Lo desvelado se guarda en la partida y ya no desaparece.

| Elemento | Aparece cuando… |
|---|---|
| Taquillero | desde el principio |
| Cada generador siguiente | tienes al menos 1 del anterior y has ganado el 35 % de su coste base |
| Pestaña Remontes | la ocupación llega al 80 %, hay cuello de botella o has ganado 120 € |
| Pestaña Pistas | las pistas son el cuello de botella, suman 3 niveles de remonte o abres la Zona media |
| Pestaña Servicios | has ganado 120 € (60 % de la Cafetería) |
| Cada servicio | su zona está abierta, tienes al menos 1 del anterior y has ganado el 35 % de su coste |
| Pestaña Mejoras | alguna mejora cumple sus requisitos |
| Tarjeta de la zona siguiente (en Remontes) | has ganado el 25 % de su coste (el cartel del mapa se ve siempre) |
| Anuncios (Turbo, «Doblar», +25 % de Cristales) | abres la Zona media por primera vez o ya has cerrado una temporada; los botones, solo con un anuncio cargado |

---

## 4. Ritmo: objetivos y resultado

> **Balance actual.** El bot sin anuncios cumple todos los objetivos: la Cumbre en 1 h 39 min, el
> primer cierre a las 2 h 50 min, la Gran Estación a las 6 h 39 min, sus Picos en 2 h 20 min y todo
> completo en 18 h 8 min. Con el Turbo siempre activo llega a todo un 47 % antes. Jugando por
> sesiones lo tiene todo en 11 días con 4 × 10 min al día, y en 27,5 días con 2 × 5 min. Después de la
> versión 0.2.0 solo ha cambiado el precio de la afluencia, en dos vueltas (§6, «Afluencia más
> cara»). La tienda con dinero real no cambia nada para quien no paga; con el ×2 comprado en el
> primer cierre, todo completo en 10 h 50 min («Con la tienda con dinero real», abajo). Todas las
> cifras de esta sección salen de la última ejecución del test de ritmo.

El test de ritmo simula una partida: `PacingTest`, la primera temporada (siempre, con `./gradlew
test`), y `PacingFullGameTest`, la partida entera, el Turbo, la demanda y el juego por sesiones
(solo con `-Ppacing`, porque tarda unos 7 min). Un bot toca la Taquilla 2 veces por segundo y compra siempre
lo que antes se amortiza: `espera hasta poder pagarlo + coste / ganancia`, con la ganancia medida en
ingresos por segundo a la reputación de equilibrio. Solo ve lo que la interfaz enseñaría.

Remontes y pistas se complementan (la capacidad es el mínimo de los dos), y la capacidad no sirve sin
demanda que la llene. Por eso el bot también valora parejas remonte + pista y ampliaciones
(capacidad nueva más los generadores necesarios para llenarla), como haría un jugador que mira la
barra de demanda/capacidad. Y una opción «crecer en equilibrio»: comprar a la vez lo más barato de
remontes, pistas y afluencia hasta tener un 25 % más de esquiadores atendidos. Sin ella, cuando
remontes, pistas y demanda van igualados ninguna compra suelta mejora nada y el bot se quedaba
parado (en el Glaciar de la Gran Estación, más de 5 h sin comprar).

El bot toca todas las nubes de nevada en cuanto aparecen (el azar va con semilla fija, así que cada
ejecución da lo mismo). En el registro, lo que pasa mientras nieva lleva la marca «(nevada)»: esos
ingresos son ×3.

| Hito | Objetivo | Resultado del bot |
|---|---|---|
| Primera automatización (primer generador) | < 1 min | 2,3 s |
| Primera mejora de remonte | < 5 min | 0,8 min (construye El Prado); sube la Cinta a Telesquí a los 1,2 min |
| Zona media | 20–40 min | 26,5 min |
| Cumbre | 1,5–3 h | 1 h 39 min (98,9 min) |
| Rato más largo sin nada que merezca la pena comprar | < 25 min (comprobación extra de fluidez) | 15,2 min (ahorrando para la Cumbre) |

Partida del bot:

| Minuto | Zona | Ingresos | Demanda | Capacidad |
|---:|---|---:|---:|---:|
| 10 | Debutantes | 37,9 €/s | 151 esq/min | 150 esq/min |
| 20 | Debutantes | 123 €/s | 239 | 239 |
| 26,5 | → abre la Zona media | 457 €/s | | |
| 30 | Zona media | 889 €/s | 529 | 525 |
| 40 | Zona media | 13,1 K €/s | 1,7 K | 1,7 K |
| 50 | Zona media | 177 K €/s | 9,4 K | 9,4 K |
| 60 | Zona media | 994 K €/s | 24,8 K | 24,7 K |
| 70 | Zona media | 2,9 M €/s | 52,4 K | 52,4 K |
| 80 | Zona media | 4,7 M €/s | 85,9 K | 85,7 K |
| 90 | Zona media | 6,5 M €/s | 115 K | 109 K |
| 98,9 | → abre la Cumbre | 19,5 M €/s | | |

(Ninguna de estas filas cae en plena nevada. Las 9 nevadas de esta partida se notan en el registro
como saltos de ×3 que duran un minuto.)

Lo que se ve en la partida:

- **Debutantes (0–26 min).** Al principio manda el toque. En segundos llega el primer Taquillero, y
  enseguida hay que alternar Taquilleros con remontes y pistas. La estación va casi siempre al
  límite de su capacidad, que es la gracia de la gestión.
- **Zona media (26–99 min).** Abrirla multiplica los precios ×2,5 y trae ranuras de capacidad ×5.
  Los ingresos crecen deprisa hasta el minuto 70. Los últimos ~15 min se ahorra para la Cumbre,
  cuyo cartel enseña el progreso. Por el camino llegan media docena de logros y una nube de nevada
  cada 8–15 min.
- **Cumbre (desde 1 h 39 min).** Triplica los precios (×7,5) y trae ranuras ×60, el Restaurante y el
  Après-ski. Desde aquí se puede cerrar la temporada a cambio de Cristales (ver la sección
  siguiente).

El bot es optimista: toca sin parar y nunca se equivoca. Un jugador real irá algo más lento, así que
conviene dejar al bot en la mitad baja de cada rango.

### La partida entera

El segundo test (`la partida entera llega a todo a su tiempo`) juega hasta tener la tienda completa
y la última zona de las dos estaciones. El bot cierra la temporada cuando sus Cristales por hora
(`Cristales(ganado) / tiempo de temporada`) caen un 0,5 % por debajo del mejor valor que ha visto.
Estrena la Gran Estación en cuanto puede. Después de cada cierre gasta los Cristales en la ventaja
más barata que pueda pagar, una tras otra.

| Objetivo | Resultado del bot |
|---|---|
| Cerrar la primera temporada compensa entre las 2 y las 3 h | 2 h 50 min, 26 Cristales |
| Cada temporada llega antes a la última zona de su estación, sin bajar de ~30 min (el test exige ≥ 25) | Primera estación: 99 → 65 → 41 → 34 min. Gran Estación: 140 → 94 → 76 → 66 → 59 → 52 → 46 min |
| La Gran Estación se puede estrenar entre las 5 y las 8 h | 6 h 39 min |
| Su primera temporada llega a la última zona (Picos) en 2–4 h | 2 h 20 min |
| Tienda, logros y las dos estaciones completas entre las 15 y las 25 h | 18 h 8 min |
| Varios logros en la primera hora, para tener siempre uno cerca (el test exige ≥ 6) | 11 |
| Ningún rato de más de 25 min sin nada útil que comprar | 19,2 min (ahorrando para el Glaciar en la primera temporada de la Gran Estación) |
| (Nevadas tocadas en toda la partida) | 129 |

Zona 2, 3 y 4 son la Zona media y la Cumbre en la primera estación, y los Lagos, el Glaciar y los
Picos en la Gran Estación. «Bonus» es el de la temporada siguiente: Cristales ganados y logros.

| Temporada | Estación | Empieza | Zona 2 | Zona 3 | Zona 4 | Cierre | Cristales | Total | Bonus | Compra |
|---:|---|---:|---:|---:|---:|---:|---:|---:|---:|---|
| 1 | Primera | 0 h | 26,5 min | 99 min | — | 2 h 50 min | 26 | 26 | +71 % | Capital inicial, Plantilla fija |
| 2 | Primera | 2,8 h | 16,9 min | 65 min | — | 1 h 49 min | 25 | 51 | +121 % | Remonte renovado |
| 3 | Primera | 4,7 h | 6,6 min | 41 min | — | 1 h 18 min | 25 | 76 | +171 % | Guardas nocturnos |
| 4 | Primera | 5,9 h | 5,3 min | 34 min | — | 42 min | 14 | 90 | +200 % | (estrena la Gran Estación) |
| 5 | Gran | 6,7 h | 9,8 min | 70 min | 140 min | 3 h 7 min | 48 | 138 | +303 % | Meteorólogo propio |
| 6 | Gran | 9,8 h | 8,3 min | 47 min | 94 min | 2 h 3 min | 48 | 186 | +399 % | Proveedores de confianza |
| 7 | Gran | 11,8 h | 6,7 min | 38 min | 76 min | 1 h 33 min | 43 | 229 | +485 % | (ahorra) |
| 8 | Gran | 13,4 h | 5,7 min | 35 min | 66 min | 1 h 23 min | 43 | 272 | +571 % | Prensa especializada |
| 9 | Gran | 14,8 h | 5,0 min | 30 min | 59 min | 1 h 13 min | 47 | 319 | +666 % | (ahorra) |
| 10 | Gran | 16,0 h | 4,4 min | 27 min | 52 min | 1 h 10 min | 53 | 372 | +773 % | (ahorra) |
| 11 | Gran | 17,1 h | 3,9 min | 23 min | 46 min | 60 min | 52 | 424 | +878 % | Accesos abiertos (tienda completa) |

Un bonus de ingresos ×m equivale a jugar la misma temporada m veces más deprisa. El bot cierra en el
mismo punto de la curva y gana los mismos Cristales, pero en menos tiempo. Por eso las temporadas se
acortan solas mientras los Cristales por temporada se mantienen (~25 en la primera estación, ~48 en
la Gran Estación). La cuarta temporada se cierra a los 8 min de abrir la Cumbre, en cuanto sus 14
Cristales llegan a los 90, y el bot se muda.

La primera temporada en la Gran Estación solo depende de lo que se lleva al mudarse (90 Cristales y
20 logros, +200 %, y las ventajas compradas), porque allí se empieza de cero. Por eso es la
referencia para ajustar sus zonas (ver §6).

### Con el Turbo siempre activo

El tercer test (`con el Turbo siempre activo la partida va al menos un 20 % mas rapida`) juega la
misma partida, pero viendo un anuncio de Turbo cada vez que cabe otra hora: 4 seguidos al abrir la
Zona media y después uno por hora. Tiene que llegar a todo al menos un 20 % antes. Que el Turbo no
sea imprescindible para ningún hito lo demuestra el bot sin anuncios, que los cumple todos.

| Hito | Sin anuncios | Turbo siempre activo |
|---|---:|---:|
| Zona media (sale el Turbo) | 26,5 min | 26,5 min |
| Cumbre, primera temporada | 1 h 39 min | 63 min |
| Cierre de la primera temporada | 2 h 50 min, 26 Cristales | 1 h 38 min, 26 Cristales |
| Estreno de la Gran Estación | 6 h 39 min | 3 h 30 min |
| Primera temporada allí, hasta los Picos | 2 h 20 min | 71 min |
| Todo completo | 18 h 8 min | **9 h 37 min (−47 %)** |
| Anuncios de Turbo vistos | — | 13 |

Las dos partidas cierran el mismo número de temporadas (4 en la primera estación y 7 en la Gran
Estación) y con parecidos Cristales cada una: el Turbo no cambia qué se hace, solo lo comprime.

### Con la tienda con dinero real

El test `el que paga va mas rapido sin saltarse el juego` juega la partida entera con el bot que
paga: en su primer cierre de temporada compra un producto, que le llega por `Shop.settle` como le
llegaría de Play. Lo demás es igual. Tiene que llegar a todo, también a las diez temporadas del
logro. El ×2 tiene que acabar entre un 30 % y un 50 % antes que sin pagar, y nunca antes que con el
Turbo siempre activo; el Saco, como mucho un 20 % antes; y el ×2 con el Turbo, antes que nadie.

| Bot | Primer cierre | Gran Estación | Sus Picos | Todo completo | Temporadas |
|---|---:|---:|---:|---:|---:|
| Sin pagar | 2 h 50 min | 6 h 39 min | 2 h 20 min | 18 h 8 min | 11 |
| Saco (80 Cristales) | 2 h 50 min | 6 h 5 min | 2 h | 15 h 59 min (−12 %) | 10 |
| ×2 | 2 h 50 min | 4 h 42 min | 1 h 10 min | 10 h 50 min (−40 %) | 11 |
| Turbo siempre (anuncios) | 1 h 37 min | 3 h 29 min | 1 h 11 min | 9 h 37 min (−47 %) | 11 |
| ×2 y Turbo siempre | 1 h 37 min | 2 h 34 min | 39 min | 5 h 49 min (−68 %) | 11 |

Un pack solo adelanta las ventajas: la partida también pide logros (300 Cristales ganados, diez
temporadas) que los Cristales comprados no adelantan. El ×2 se suma al Turbo (×4), así que quien
paga y además ve los anuncios es el más rápido: un tercio de la partida de quien no paga. Más
medidas (el Puñado, el Cofre y por sesiones) en [tienda.md §6](tienda.md#6-ritmo-medido-con-el-bot).

### La afluencia no se dispara

El cuarto test (`no es facil pasarse de demanda`) repasa la partida entera del bot sin anuncios con
una foto por minuto. En cada foto prueba a gastar unos segundos de ingresos en Máx de cada generador
a la vista y apunta cuánto sube la demanda, en veces la capacidad de ese momento. También mira cuánto
cuesta cada mejora ×2 de un generador cuando sale, en segundos de ingresos:

| Qué mide | Exige | Antes | Ahora |
|---|---|---:|---:|
| Primera temporada, Máx con 1 min de ingresos: subida mediana | < +50 % | +59 % | +22 % |
| Primera temporada, Máx con 1 min de ingresos: peor subida | ≤ +150 % | +233 % (12 Autobuses) | +135 % (10 Carteles en el min 32) |
| Primera temporada, la mejora ×2 más barata al salir | ≥ 1 min de ingresos | menos de 1 s (Web en varios idiomas) | 85 s (Autobuses eléctricos, en el min 53) |
| Partida entera, Máx con 10 s de ingresos: peor subida | ≤ +120 % | +171 % (8 Agencias de viajes) | +91 % (6 Autobuses en el min 718) |
| Partida entera, Máx con 10 s de ingresos: subida mediana | — | +25 % | +5 % |

«Antes» son los precios de la primera vuelta de «Afluencia más cara» (§6), con los que el test falla.

### Por sesiones

Los dos últimos tests juegan la partida entera por sesiones, sin anuncios: el mismo bot, unos
minutos al día y con la app cerrada entre medias. Al volver cobra el progreso offline (al ritmo del
cierre, hasta el tope de horas). Antes de irse compra la mejora de horas offline si ya puede. Cierra
cada temporada cuando sus Cristales por hora de reloj dejan de subir, porque con la app cerrada
también se gana.

| Jugador | Todo completo | Exige (±20 %) | Sesiones | De juego | Gran Estación | Temporadas |
|---|---:|---:|---:|---:|---:|---:|
| 4 × 10 min al día (8, 13, 18 y 22 h) | 11,0 días | 8,8–13,2 días | 45 | 7 h 20 min | día 3 | 10 |
| 2 × 5 min al día (8 y 21 h) | 27,5 días | 22–33 días | 56 | 4 h 35 min | día 7 | 10 |

Así se juega mucho menos que de seguido (18 h 8 min): el progreso offline hace buena parte del
trabajo. Los márgenes no son un objetivo de diseño. Son los días medidos con este balance, ±20 %, y
avisan si un cambio mueve el ritmo de quien juega poco. Con la tienda con dinero real, el ×2
comprado en el primer cierre lo baja a 9 y 23,5 días, y el Saco a 11 y 27
([tienda.md §6](tienda.md#6-ritmo-medido-con-el-bot)).

---

## 5. Cómo ajustar

1. Cambia los números de `Balance.kt`.
2. Lanza el test de ritmo e imprime la partida del bot:

   ```bash
   ./gradlew testDebugUnitTest --tests 'com.skiapp.engine.Pacing*' -Ppacing -PshowTestOutput --rerun
   ```

   (`--rerun` lo ejecuta aunque Gradle crea que no ha cambiado nada; sin `-q`, que ocultaría la
   salida.) El informe también queda en
   `app/build/test-results/testDebugUnitTest/TEST-com.skiapp.engine.PacingTest.xml` (primera
   temporada) y en `TEST-com.skiapp.engine.PacingFullGameTest.xml` (partida entera).
   Lista la primera compra de cada cosa, un resumen cada 10 min, los hitos y el rato más largo sin
   comprar; después, la tabla de temporadas.
3. Si un hito se sale de su rango, el test falla y dice cuál y por cuánto.
4. Lanza también `./gradlew test -Ppacing`: los demás tests leen los valores de `Balance` y no
   números fijos. Hazlo antes de cada commit que toque `engine/` o `data/`.

Qué tocar según lo que quieras cambiar:

| Para… | toca… |
|---|---|
| Que la primera automatización llegue antes o después | coste del Taquillero, `BASE_TICKET_PRICE` |
| Mover la Zona media | `ZoneDef(2).unlockCost`, costes de los generadores y remontes baratos |
| Acelerar o frenar la Zona media | `ZoneDef(2).costMult`, `ZoneDef(2).priceMult`, `LIFT_EXTRA_COST_GROWTH` |
| Mover la Cumbre | `ZoneDef(3).unlockCost` (cuidado: más caro = más rato ahorrando) |
| Que la afluencia cueste más o menos (y cuánto sube la demanda con Máx) | `GENERATOR_GROWTH`, el coste base de cada generador y `GENERATOR_UPGRADE_COST` (el precio de sus mejoras ×2, en veces el precio base); el test de la afluencia vigila que no sea fácil pasarse (§4) |
| Que los servicios pesen más o menos | `SERVICE_GROWTH` y el gasto de cada servicio |
| Que las colas castiguen más o menos | la fórmula de satisfacción, `megafonia` y `canones` |
| Más o menos tiempo offline | `OFFLINE_CAP_HOURS`, la mejora `vigilancia` y la ventaja `vigilantes` |
| Más o menos Cristales en cada cierre | `CRYSTAL_K` (escala todos por igual) |
| Que alargar la temporada compense más o menos | `CRYSTAL_P`: más alto, más compensa alargar y más tarde llega el mejor cierre |
| Que cada temporada acelere más o menos | `CRYSTAL_BONUS` (+2 % de ingresos por Cristal) |
| Precio o efecto de las ventajas | `Balance.perks` |
| Que la Gran Estación llegue antes o después | `GREAT_STATION_CRYSTALS` (Cristales ganados para estrenarla) |
| El ritmo dentro de la Gran Estación | `greatZones`: el coste de cada zona marca cuánto se ahorra antes de abrirla |
| Más o menos Cristales por temporada en la Gran Estación | `GREAT_CRYSTAL_BASE` |
| Que los logros pesen más o menos | `ACHIEVEMENT_BONUS` (+1 % de ingresos por logro) |
| Qué logros hay y su objetivo | `Balance.achievements`; cada tipo de objetivo (`Goal`) se mide en `Achievements.progress` |
| Que las nevadas pesen más o menos | `SNOW_MULT` y `SNOW_SECONDS` (lo que dan), `CLOUD_MIN_SECONDS` y `CLOUD_MAX_SECONDS` (cada cuánto pasan) |
| Que los anuncios den más o menos | `TURBO_MULT`, `TURBO_SECONDS` y `TURBO_MAX_SECONDS` (el test del perfil Turbo exige ≥ 20 % más rápido), `AD_CRYSTAL_MULT` |

**Ahorro antes de cada zona.** El bot deja de comprar cuando abrir la zona siguiente se amortiza
antes que cualquier otra cosa. A partir de ahí, el rato de ahorro es más o menos
`coste de la zona / ingresos/s`. Subir el coste de la Cumbre la retrasa, pero alarga ese rato. Para
retrasarla sin parones, mejor frenar la Zona media (`costMult`, `priceMult`).

---

## 6. Decisiones y desviaciones del enunciado

- **Cinta 10 esq/min y pista verde 12 (el enunciado sugería 6 y 8).** Probadas las dos opciones con
  el test de ritmo. Con 6/8 la estación se satura con 2–3 Taquilleros, las pistas verdes (que se
  suben mucho de nivel en Debutantes) frenan toda la zona baja (74 €/s a los 20 min frente a
  145 €/s) y la Zona media se va a los 28,8 min. Con 10/12, el remonte sigue siendo el primer cuello
  de botella, con un poco más de margen para aprender.
- **Los servicios se pagan según la satisfacción** (`forfait + gasto × satisfacción`). Si no, cuando
  la demanda supera la capacidad saturar la estación casi no costaría nada: los atendidos ya están
  topados por la capacidad. Así las colas se notan en la caja, no solo en la reputación.
- **El multiplicador de la zona se aplica a forfait y servicios** (el enunciado solo hablaba del
  forfait). Sin él, el gasto en servicios acababa siendo casi todos los ingresos y abrir una zona
  apenas se notaba.
- **Servicios con crecimiento 1,25.** Su valor crece con el número de atendidos. Con 1,15 se
  convertían en una inversión desbocada que eclipsaba todo lo demás. Los generadores también
  pasaron de 1,15 a 1,25, por otro motivo (ver «Afluencia más cara»).
- **Remontes más allá de la Telecabina («Telecabina +k»)**: ×1,5 de capacidad por ×2,5 de coste. Así
  cada ranura sigue creciendo y nunca se acaba la capacidad. Con ×6, el valor anterior, había un
  parón de 47 min sin nada útil que comprar antes de la Cumbre.
- **Construir un remonte abre su pista principal** (su coste va incluido), para que ningún remonte
  quede sin bajada.
- **Ranuras de la Zona media ×120 de coste.** Frenan la subida de la Zona media para que no se agote
  mucho antes de la Cumbre. Eran ×80 hasta que llegaron las nevadas (ver más abajo).
- **Servicios y mejoras de la Cumbre caros** (Restaurante 300 M €, Après-ski 4 mil M €). Están pensados
  para los ingresos con los que se llega a la Cumbre (~30–40 M €/s). Con precios más bajos, el
  Restaurante se amortizaba en segundos y la Cumbre se «ganaba» en 4 minutos.
- **Tocar nunca empeora la satisfacción.** El toque da dinero directamente y su punto solo aparece si
  hay hueco en la cola (`SkierSim.spawnFromTap`), tal como pide el enunciado.
- **Raíz octava para los Cristales.** Tras abrir la Cumbre, las ganancias se disparan durante unos
  45–60 min. Con una raíz más fuerte (1/6, 1/7), el mejor momento para cerrar la primera temporada
  caía a las 3 h o más. Con 1/8 cae entre las 2 y las 3 h (hoy, a las 2 h 50 min), y la constante 7
  deja unos 25 Cristales en ese cierre.
- **Ocho ventajas en la tienda.** Se descartó «empezar con todo desvelado», porque lo desvelado ya
  se conserva entre temporadas (nunca vuelve a ocultarse). «Meteorólogo propio» (nevadas el doble de
  frecuentes) llegó con las nevadas.
- **Cerrar la temporada exige la última zona.** Así el primer cierre llega con ganancias de verdad y
  el botón no distrae durante la primera hora.
- **Récords por estación y zona** (`"1:2"` = Zona media de la primera estación), guardados como el
  menor tiempo de temporada en abrirla.
- **La Gran Estación se estrena con 90 Cristales ganados.** Al ritmo del bot llega en la cuarta
  temporada (6 h 39 min), dentro de las 5–8 h pedidas. Cuentan los ganados y no los que se tienen,
  así que comprar ventajas nunca la retrasa.
- **La mudanza es para siempre.** Elegir estación al cerrar cada temporada obligaría a equilibrar
  las dos a la vez durante toda la partida. La primera queda en Progreso, con sus récords.
- **Al mudarse se olvidan las zonas desveladas** (las claves `zone:N`, que en la otra estación son
  otras zonas) y se conservan las pestañas. Así la Gran Estación se descubre de nuevo sin volver a
  esconder la interfaz.
- **Base de los Cristales: 1 B € en la Gran Estación.** Allí los precios llegan a ×25 y las
  ranuras a ×800, así que con la base de la primera estación cada temporada daría unos 125
  Cristales y la tienda se completaría en un par de temporadas.
- **Teleférico como tipo 6 y «Teleférico +k»**: como en la primera estación con «Telecabina +k»,
  cada ranura sigue creciendo y nunca se acaba la capacidad.
- **Coste de las zonas de la Gran Estación.** Su primera temporada debía llegar a los Picos en
  2–4 h sin ratos de más de 25 min sin comprar. Se probaron con el bot (Lagos / Glaciar / Picos):

  | Lagos | Glaciar | Picos | Llega a los Picos | Rato más largo | Por qué no |
  |---:|---:|---:|---:|---:|---|
  | 250 K € | 40 mil M € | 2 mil B € | 89 min | — | demasiado deprisa |
  | 1 M € | 500 mil M € | 100 mil B € | 335 min | 78 min | demasiado despacio |
  | 500 K € | 100 mil M € | 10 mil B € | 150 min | 27,4 min | rato largo |
  | 500 K € | 100 mil M € | 5 mil B € | 126 min | 26,3 min | rato largo |
  | 500 K € | 200 mil M € | 3 mil B € | 122 min | 19,0 min | justo de tiempo |
  | 2 M € | 400 mil M € | 6 mil B € | 160 min | 26,5 min | rato largo |
  | **1 M €** | **300 mil M €** | **4 mil B €** | **139 min** | **21,6 min** | **elegido** |

  Medido antes de los logros y las nevadas. Con las nevadas cambió el coste de su contenido y los
  Picos pasaron a 5 mil B € (ver «Nevadas» abajo). Al encarecer la afluencia, el Glaciar bajó a 220 mil M €
  (ver «Afluencia más cara»). Hoy la primera temporada allí llega a los Picos en 140 min.
- **Cambios del bot para la Gran Estación.** Se muda en cuanto puede. En mapas grandes (más de 80
  parejas remonte + pista) solo prueba parejas entre los 4 remontes y las 6 pistas que más capacidad
  dan por euro, para no tardar. Y tiene la opción «crecer en equilibrio» (ver §4).
- **Logros: +1 % cada uno, sumado al bonus de los Cristales y no multiplicado.** El bonus es
  `1 + 2 % × Cristales ganados + 1 % × logros`. Los 30 juntos dan +30 %, que pesa en la primera
  temporada y es poco frente al +840 % de los Cristales al final. Si multiplicaran (×1,3 sobre el
  bonus de los Cristales), al final valdrían como unos 125 Cristales más y acelerarían de más la
  Gran Estación.
- **Se comprueban en cada tick** con la misma `Economy` del tick, sin listeners: son 30
  comparaciones. El ViewModel compara los de antes y después de cada tanda de ticks y saca un único
  aviso para todos los nuevos.
- **Los objetivos que hay que hacer a mano se quedan en el 99 %.** Abrir una zona o estrenar la Gran
  Estación miden cuánto falta para poder pagarlo. Pero poder pagarlo no basta, así que la barra no
  llega al 100 % hasta hacerlo.
- **«Quince mejoras» y no veinte.** Con 20 el bot no lo conseguía hasta las 7 h, ya en la Gran
  Estación. Con 15 llega en la primera temporada: hacia el minuto 50 con los precios de la versión
  0.2.0, a la 1 h 38 min tras la primera vuelta de «Afluencia más cara» y a la 1 h 6 min tras la
  segunda. Las mejoras, los ingresos y los esquiadores se miden en la temporada en curso, así que
  pueden conseguirse en cualquiera.
- **El orden de la lista es el orden en que llegan** al ritmo del bot (ver la tabla de §2): primero
  los de la primera hora y al final el de la tienda completa. Con el mismo progreso, «los 3 más
  cercanos» siguen ese orden.
- **El bot y los logros.** Apunta cuándo llega cada uno, y la partida entera no acaba hasta tenerlos
  todos. No los persigue: le llegan jugando como siempre.
- **Nevadas en segundos de juego, no con el reloj.** `GameState.weather` guarda tres contadores
  (hasta la próxima nube, lo que le queda a la que cruza y lo que queda de nevada) que solo baja el
  tick. Así no depende de la hora del móvil y el progreso offline no tiene que simular nubes: fuera
  de la app no nieva y se cobra sin el ×3.
- **Cuánto dan.** Una nube cada 8–15 min (11,5 de media) que da un minuto a ×3 suma 2 min de
  ingresos cada 11,5: un +17 % de media para quien las toca todas, como el bot. Con «Meteorólogo
  propio», un +35 %. Si se escapa no se pierde nada: la siguiente se sortea igual.
- **Cada temporada empieza en calma**: la temporada nueva empieza con `Weather()`, así que se pierde
  la nevada en curso (como mucho un minuto) y la primera nube sale a los 8 min. Es lo más simple, y
  las primeras zonas no dependen de la suerte.
- **El azar va aparte.** `tick` recibe el `Random` con el que se sortea la próxima nube. El juego usa
  el de Kotlin; el bot, uno con semilla fija, para que el test de ritmo dé siempre lo mismo.
- **Zonas más caras por las nevadas.** Con ellas el bot tardaba un 15–17 % menos y se salía de los
  rangos: la Cumbre a los 80 min (se pide 1,5–3 h) y la Gran Estación a las 4 h 58 min (5–8 h). Se
  probaron estos cambios con el bot:

  | Prueba | Primera estación | Gran Estación | Cumbre | Gran Estación estrenada | Llega a los Picos | Todo completo | Rato más largo | Por qué no |
  |---|---|---|---:|---:|---:|---:|---:|---|
  | Sin cambios | — | — | 80 min | 4 h 58 min | 112 min | 14 h 28 min | 16,9 min | todo demasiado deprisa |
  | A | Zona media ×110, Cumbre 15 mil M € | Lagos ×110, Glaciar ×1.200, Picos 5 mil B € | 87 min | 5 h 21 min | 125 min | 15 h 43 min | 19,0 min | Cumbre demasiado pronto |
  | B | Zona media ×130 | Lagos ×130, Glaciar ×1.300 | 84 min | 5 h 12 min | 122 min | 15 h 26 min | 19,0 min | Cumbre demasiado pronto |
  | D | Precios de la Zona media ×2 (no ×2,5) | como A | 93 min | 5 h 44 min | 126 min | 16 h 1 min | 19,0 min | Cumbre muy justa y rompe la escalera ×2,5 / ×7,5 |
  | E | como C | como A, Picos 6 mil B € | 96,5 min | 5 h 49 min | 128 min | 16 h 26 min | 20,4 min | más rato ahorrando sin ganar nada |
  | **C** | **Zona media 100 K € y ×120, Cumbre 20 mil M €** | **como A** | **96,5 min** | **5 h 49 min** | **126 min** | **16 h 6 min** | **19,2 min** | **elegida** |

  C es la que deja más margen en el hito más justo (la Cumbre) sin tocar los precios de las zonas.
  Al encarecer la afluencia, la Cumbre bajó a 15 mil M € y después a 8 mil M € (ver «Afluencia más cara»).
- **Sin tocar ninguna nube** (medido con C y el bot dejándolas pasar todas): la Cumbre a 1 h 56 min,
  el primer cierre a las 3 h 6 min, la Gran Estación a las 7 h, los Picos en 2 h 25 min y todo
  completo a las 19 h 22 min, con un rato más largo de 23,5 min. Es un 20 % más lento y todo sigue
  dentro de los rangos salvo el primer cierre, 6 min por encima de las 3 h. Tocar las nubes compensa,
  y perderlas no deja la partida atascada.
- **Los anuncios salen al abrir la Zona media** (o en cualquier temporada después de cerrar la
  primera): el bot llega a los 26,5 min. Hasta entonces no hay botones de anuncio ni se pide el
  consentimiento, así que la primera vez que se abre la app solo se juega.
- **El Turbo se guarda como los segundos que quedan, no como una hora de fin.** El enunciado sugería
  `grantTurbo(state, nowMs)`. Con los segundos que quedan es más simple: el tick los gasta mientras se
  juega, y el progreso offline resta la ausencia con el mismo reloj con el que ya cobra. Así aguanta
  los cambios de hora igual que el offline: con el reloj hacia atrás no se gasta ni se cobra nada, y
  adelantarlo una vez gasta Turbo a cambio de, como mucho, el tope offline. Por eso `grantTurbo` no
  necesita la hora. Mover la hora varias veces sí pasa del tope: adelantarla, abrir la app, volver a
  la hora buena y repetir cobra un tope en cada vuelta (con 4 h, 40 h en 10 vueltas). Se acepta: es
  un juego para un solo jugador, sin clasificaciones, y quien lo hace solo se adelanta a sí mismo.
- **Otra hora solo si cabe entera.** Ver un anuncio con 3 h 30 min y quedarse en 4 h haría perder
  media hora del premio. Con más de 3 h, el diálogo no ofrece el anuncio y dice cuándo se podrá.
- **El Turbo se conserva al cerrar la temporada y al mudarse**: es tiempo que ya se ha ganado
  viendo anuncios.
- **Turbo y nevada se multiplican** (×6 con los dos). Los dos pasan por `Modifiers.of`, como los
  Cristales y los logros.
- **Lo que da el Turbo.** Se pedía ×2 y que el bot con Turbo fuera al menos un 20 % más rápido: va
  un 47 % más rápido (9 h 37 min frente a 18 h 8 min). Se deja así, porque el bot sin anuncios
  cumple todos los hitos y el Turbo no hace falta para ninguno.
- **+25 % de Cristales**: se aplica a la fórmula antes de redondear hacia abajo, y se ofrece en el
  diálogo de cerrar la temporada y en el de estrenar la Gran Estación. Como cerrar es una vez por
  temporada, el premio también.
- **Afluencia más cara.** Un jugador contó que, en cuanto salió el Autobús, tenía dinero para 13 de
  golpe: la demanda llegó al 1.000 % de la capacidad, las colas hundieron la satisfacción y el
  dinero se vino abajo. No era solo el Autobús. Los generadores costaban casi lo mismo durante toda
  la partida, mientras lo que deja cada esquiador crece ×20.000 o más (zonas, servicios, mejoras).
  Desde la Zona media, +10 % de demanda costaba 0–5 s de ingresos, frente a 13–423 s para +10 % de
  capacidad, y los generadores eran el 0–5 % del gasto. Cada tipo nuevo salía tan barato que con
  Máx se compraban docenas.

  Lo que cambió:
  - El crecimiento de los generadores pasó de 1,15 a 1,25: cada unidad cuesta un 25 % más que la
    anterior, así que el mismo dinero compra menos de golpe.
  - Cada generador, desde la Web, pasó a costar más cuanto más tarde aparece: la Web ×2, el Autobús
    ×7,7, la Agencia ×25, el Hotel ×50, el Tren ×60, el Aeropuerto ×143, y el AVE y los Vuelos
    internacionales ×500. Sus mejoras ×2 subieron más o menos en la misma proporción, para que no
    fueran un atajo barato. El Taquillero y el Cartel conservaron su precio base (hasta la segunda
    vuelta), pero también subían un 25 % por unidad: los primeros minutos iban algo más despacio
    (34,6 €/s a los 10 min, antes 44).
  - Con la afluencia más cara la demanda crecía más despacio: la Cumbre se iba a la 1 h 46 min, el
    primer cierre a las 2 h 48 min y el rato más largo sin comprar a 23,4 min, cerca del tope de 25.
    Para compensarlo, la Cumbre bajó de 20 mil M € a 15 mil M € y el Glaciar de 300 mil M € a 220 mil M €.

  Medido con la partida entera del bot, una foto por minuto (como el test de la afluencia, §4):

  | Dinero gastado en Máx | Antes: peor subida | Antes: minutos con más de +100 % | Después: peor subida | Después: minutos con más de +100 % |
  |---|---:|---:|---:|---:|
  | 1 s de ingresos | +3.792 % de la capacidad | 59 % | +78 % | 0 % |
  | 10 s de ingresos | +18.961 % | 89 % | +171 % | 5 % |
  | 1 min de ingresos | +28.820 % | 96 % | +701 % | 39 % |

  Tras esta primera vuelta, +10 % de demanda solía costar de 2 a 45 s de ingresos, y los
  generadores solían ser el 2–12 % del gasto de la temporada (en los Picos, hasta un 26 %).
  El ritmo apenas cambió: la Zona media llegaba a los 24,8 min, la Cumbre a la 1 h 38 min y todo
  completo a las 16 h 11 min (antes 23,5 min, 1 h 36 min y 16 h 6 min).

  Lo que quedaba tras esta primera vuelta:
  - El primer lote de un tipo nuevo seguía pesando. Con 1 min de ingresos ahorrados, Máx de un tipo
    que aún no se tiene compraba 10 o más de golpe y pasaba el hito ×2 de las 10 unidades: la
    demanda podía subir hasta +700 %.
  - Un Autobús comprado con lo ahorrado para la Zona media (100 K €) dejaba la demanda en torno al
    doble de la capacidad.
  - Al empezar temporada con «Plantilla fija», los 10 Taquilleros dejaban la demanda al 333–400 % de
    la capacidad hasta comprar el primer remonte (el bot tardaba 1 s, con el dinero de «Capital
    inicial»).
- **Afluencia más cara, segunda vuelta.** El jugador siguió viendo que las mejoras de afluencia
  salían demasiado baratas y que era fácil pasarse de demanda. Medido con el bot (una foto por
  minuto, §4):
  - En la primera temporada, las mejoras ×2 de los generadores salían, cuando aparecen, por menos
    de 30 s de ingresos (la Web en varios idiomas, por menos de 1 s; solo los Vuelos chárter pasaban
    del minuto), y cada una sube la demanda entre un 40 y un 70 % de la capacidad.
  - En la primera temporada, Máx con 1 min de ingresos subía la demanda de mediana un 59 % de la
    capacidad, y hasta un 233 % (12 Autobuses en el min 44).
  - Subir la capacidad un 10 % costaba de mediana unas 6 veces más que subir la demanda un 10 %, así
    que lo fácil era pasarse.

  Lo que cambió:
  - Los generadores cuestan unas 6 veces más: el Taquillero 20 € (antes 15), el Cartel 220 € (110),
    la Web 15 K € (2,4 K), el Autobús 600 K € (100 K), la Agencia 22 M € (3,6 M), el Hotel 500 M €
    (85 M), el Tren 8 mil M € (1,25 mil M), el Aeropuerto 240 mil M € (40 mil M), el AVE 10 B € (1,75 B) y los
    Vuelos internacionales 140 B € (22,5 B). Con estos precios, +10 % de demanda y +10 % de
    capacidad cuestan parecido (de mediana, la capacidad sale 1,6 veces más cara; antes, 6).
  - Cada mejora ×2 cuesta 150 veces el precio base de su generador (`GENERATOR_UPGRADE_COST`), más
    o menos la mitad de lo que costarían otras 10 unidades: los Uniformes 3 K € (antes 400), los
    Carteles luminosos 33 K € (3,5 K), la Web en varios idiomas 2,25 M € (90 K), los Autobuses
    eléctricos 90 M € (4,5 M), los Paquetes con hotel 3,3 mil M € (150 M), el Spa del hotel 75 mil M €
    (4 mil M), el Tren directo 1,2 B € (60 mil M), los Vuelos chárter 36 B € (2,2 B), el Tren exprés
    1,5 mil B € (15 B) y el Aeropuerto propio 21 mil B € (200 B). En la primera temporada, cada una sale
    ahora por entre 85 s y 5 min de ingresos. La regla está en el código: los precios salen de
    multiplicar, así que no se desajustan al tocar un generador.
  - Con la afluencia más cara y la Cumbre a 15 mil M €, el bot llegaba a ella hacia la 1 h 50 min y
    cerraba la primera temporada a las 3 h, justo en el límite. Para compensarlo, la Cumbre baja de
    15 mil M € a 8 mil M €. El Glaciar y los Picos se quedan como estaban: más baratos, la
    primera temporada de la Gran Estación llegaba a los Picos en menos de 2 h (se pide 2–4 h).
  - Con el nuevo ritmo, «Primera mejora» llega antes que «Primer servicio», «Primera telesilla»
    antes que «Cinco estrellas» y «Quince mejoras» a la 1 h 6 min, antes que «100.000 esquiadores».
    La lista de logros se reordena para seguir el orden en que llegan.

  Antes y después, con el test de §4 (el de antes falla con los precios de antes):

  | Qué mide | Antes | Ahora |
  |---|---:|---:|
  | Primera temporada, Máx con 1 min de ingresos: subida mediana | +59 % | +22 % |
  | Primera temporada, Máx con 1 min de ingresos: peor subida | +233 % | +135 % |
  | Primera temporada, la mejora ×2 más barata al salir | menos de 1 s de ingresos | 85 s |
  | Partida entera, Máx con 10 s de ingresos: peor subida | +171 % | +91 % |
  | Partida entera, Máx con 10 s de ingresos: subida mediana | +25 % | +5 % |
  | Partida entera, Máx con 1 min de ingresos: peor subida (no lo mira el test) | +701 % | +214 % |
  | Partida entera, Máx con 1 min de ingresos: subida mediana (no lo mira el test) | +80 % | +35 % |

  El ritmo sigue dentro de sus rangos, algo más pausado: la Zona media a los 26,5 min, la Cumbre a
  la 1 h 39 min, el primer cierre a las 2 h 50 min, la Gran Estación a las 6 h 39 min, sus Picos en
  2 h 20 min y todo completo a las 18 h 8 min (antes 24,8 min, 1 h 38 min, 2 h 36 min, 6 h 1 min,
  2 h 7 min y 16 h 11 min). El rato más largo sin nada útil que comprar baja de 21,3 a 19,2 min.

  Lo que queda:
  - Con el bonus de los Cristales todo sale más barato en segundos de ingresos, también la
    afluencia. En la primera temporada de la Gran Estación (+303 %), los Uniformes salen por 9 s de
    ingresos y el Spa del hotel por 11 s (antes, el Tren exprés salía por menos de 1 s). Y en la
    cuarta temporada (+171 %), Máx con 1 min de ingresos puede comprar 10 Webs de golpe, pasar su
    hito ×2 y subir la demanda un 214 %.
  - En los Picos se invierte: allí ampliar la capacidad sale más barato que llenarla (de mediana,
    +10 % de capacidad cuesta 0,6 veces lo que +10 % de demanda), así que manda la demanda.
  - Al empezar temporada con «Plantilla fija», los 10 Taquilleros dejan la demanda al 333–400 % de
    la capacidad hasta comprar el primer remonte (el bot tarda 1 s, con el dinero de «Capital
    inicial»).
