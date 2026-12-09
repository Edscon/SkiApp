package com.skiapp.render

import android.util.SparseArray
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isUnspecified
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.skiapp.data.Difficulty
import com.skiapp.data.Fill
import com.skiapp.data.LiftTypeDef
import com.skiapp.data.MountainMap
import com.skiapp.data.P
import com.skiapp.engine.Economy
import com.skiapp.engine.GameState
import com.skiapp.engine.Lifts
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.round
import kotlin.math.sin
import kotlin.math.sqrt

/** Lo que el jugador puede tocar en la montaña. */
sealed interface Selection {
    data object TicketOffice : Selection
    data class Lift(val id: String) : Selection
    data class Slope(val id: String) : Selection
    data class Service(val id: String) : Selection
    data class Zone(val zone: Int) : Selection
}

/** Datos de interfaz que el renderer necesita en cada frame (se rellenan desde Compose). */
class SceneUi {
    var state: GameState? = null
    var eco: Economy? = null
    var selection: Selection? = null
    /** Rótulo de la zona cerrada siguiente ("Zona media · 60,0 K €"), o null. */
    var zoneLabel: String? = null
    /** Texto de la leyenda para una escala de puntos dada. */
    var legend: (Double) -> String = { "" }
    /**
     * Lo que la leyenda no debe pisar, en px del lienzo: el chip de cuello de botella (vacío si no
     * está). Con letra grande en una pantalla estrecha no caben los dos arriba: la leyenda baja.
     */
    var avoid: Rect = Rect.Zero
    /** Momento (tiempo de la simulación) del último toque en la Taquilla, para el rebote. */
    var lastTapTime = -10f
}

/** Iconos vectoriales de los edificios (los servicios de todas las estaciones, por id). */
class SceneIcons(val ticket: Painter, val lock: Painter, val unlock: Painter, val services: Map<String, Painter>)

/** Texto flotante «+5 €» (pool fijo, se reutiliza). */
class Floater {
    var active = false
    var x = 0f
    var y = 0f
    var start = 0f
    var layout: TextLayoutResult? = null
}

/**
 * Dibuja la estación activa en un Canvas. Estilo plano: colores lisos y formas simples. Reutiliza
 * paths y trazos para no crear objetos en cada frame. Todo lo que dibuja sale del mapa de la
 * estación, así que sirve igual para cualquiera.
 */
class MountainRenderer(private val density: Float) {
    private fun dp(v: Float) = v * density

    /** Un grosor de trazo redondeado a píxeles enteros: en las animaciones, menos trazos distintos que guardar. */
    private fun px(v: Float) = max(1f, round(v))

    private val selectHalo = Palette.Ink.copy(alpha = 0.16f)
    private val badgeBack = Palette.Snow.copy(alpha = 0.8f)
    /** El velo de las zonas cerradas: la bruma lavanda del cielo. */
    private val fog = Palette.SkyMid.copy(alpha = 0.62f)
    private val fogClear = Palette.SkyMid.copy(alpha = 0f)
    /** Degradado del borde del velo, de alto fijo: se crea una vez y se dibuja desplazado. */
    private var fogBrush: Brush? = null

    private val path = Path()
    private val mountainPath = Path()
    private val glyph = Path()
    private val dashed = PathEffect.dashPathEffect(floatArrayOf(dp(5f), dp(4f)))
    private val dashedFine = PathEffect.dashPathEffect(floatArrayOf(dp(2.5f), dp(3.5f)))
    /** Los iconos: blanco cálido sobre la madera de los edificios; tinta sobre el dorado de la Taquilla. */
    private val white = ColorFilter.tint(Palette.Snow)
    private val inkIcon = ColorFilter.tint(Palette.Ink)
    private val tintReady = inkIcon
    private val tintLocked = ColorFilter.tint(Palette.Muted)
    /** Trazos ya creados, por grosor, discontinuidad y punta (sin cajas: no crea objetos al dibujar). */
    private val strokes = SparseArray<Stroke>()
    /**
     * Las pinturas de los puntos normales y de su aro, ya preparadas: así no se cambia de color en
     * cada punto (con una sola pintura, el aro blanco y el punto azul marino se turnan).
     */
    private val dotPaint = Paint().apply { color = Palette.Ink }
    private val ringPaint = Paint().apply { color = Palette.Snow }
    /** La sombra que proyectan los edificios: lavanda, no gris. */
    private val buildingShadow = Palette.CastShadow.copy(alpha = 0.3f)
    private val legendBack = Palette.Snow.copy(alpha = 0.85f)

    /**
     * El fondo que no cambia con la partida, guardado hecho para cada encuadre: la cordillera lejana
     * y los pinos (troncos, copas y nieve), los de la colina del primer plano ([1]) y los demás
     * ([0]). Solo se rehace si se mueve la cámara (al abrir una zona o al girar la pantalla) o
     * cambia la estación.
     */
    private val farPath = Path()
    private val pineTrunks = arrayOf(Path(), Path())
    private val pineCrowns = arrayOf(Path(), Path())
    private val pineSnow = arrayOf(Path(), Path())
    private val pineAny = BooleanArray(2)
    private var sceneryGeo: Geo? = null
    private val sceneryCam = FloatArray(3)

    /** La leyenda de la escala de puntos en este frame: si sale, dónde (px) y su texto. */
    private var legendShown = false
    private val legendRect = FloatArray(4)
    private var legendX = 0f
    private var legendY = 0f
    /** El cartel de la zona siguiente tal y como se dibujó (px), sin la zona de toque. */
    private val zoneDrawn = FloatArray(4)

    /** Cuándo se compró o mejoró cada remonte y cada pista, para el destello. */
    private val flashes = Flashes()

    private val labelStyle = TextStyle(fontSize = 12.sp, color = Palette.Ink, fontWeight = FontWeight.Medium)
    private val legendStyle = TextStyle(fontSize = 11.sp, color = Palette.Muted)
    private val badgeStyle = TextStyle(fontSize = 8.sp, color = Palette.Muted, fontWeight = FontWeight.Medium)

    /**
     * Textos ya medidos (no se miden en cada frame): las insignias «+k» por valor, el rótulo de la
     * zona y la leyenda. Si cambia el medidor (otra escala de letra), se vuelven a medir.
     */
    private var measurer: TextMeasurer? = null
    private val badgeLayouts = SparseArray<TextLayoutResult>()
    private var labelText: String? = null
    private var labelLayout: TextLayoutResult? = null
    private var legendLayout: TextLayoutResult? = null

    /** Último rectángulo del rótulo de zona, para el toque (izq, arriba, der, abajo). */
    private val zoneRect = FloatArray(4)
    private var zoneRectValid = false

    private var cachedLegendScale = -1.0

    /** Aspecto de cada remonte en este frame. */
    private var liftVis = IntArray(0)

    /**
     * Las cintas de las pistas construidas, ya en píxeles: el contorno y su borde blanco (un anillo
     * de [CASING_DP] a cada lado del contorno). No se rehacen en cada frame: solo al cambiar la
     * cámara, la estación o el nivel de la pista ([ensureRibbons]).
     */
    private var outerRibbons = emptyArray<Path>()
    private var casingRibbons = emptyArray<Path>()
    /** El contorno de dentro del borde blanco, de paso hacia [casingRibbons]. */
    private val casingInner = Path()
    /** Medio ancho (dp) con el que se hizo cada cinta; < 0 si está por hacer. */
    private var ribbonHalf = FloatArray(0)
    /** Para qué estación y qué cámara (origen y escala) se hicieron. */
    private var ribbonGeo: Geo? = null
    private val ribbonCam = FloatArray(3)

    private fun stroke(widthPx: Float, dash: Int = 0, round: Boolean = true): Stroke {
        val key = (widthPx * 4f).toInt() * 8 + dash * 2 + if (round) 1 else 0
        return strokes.get(key) ?: Stroke(
            width = widthPx,
            cap = if (round) StrokeCap.Round else StrokeCap.Butt,
            pathEffect = when (dash) {
                1 -> dashed
                2 -> dashedFine
                else -> null
            },
        ).also { strokes.put(key, it) }
    }

    fun draw(
        ds: DrawScope,
        cam: Camera,
        sim: SkierSim,
        ui: SceneUi,
        icons: SceneIcons,
        text: TextMeasurer,
        floaters: Array<Floater>,
    ) = with(ds) {
        val s = ui.state ?: return@with
        val st = s.station
        val map = st.map
        val geos = Geo.of(map)
        cam.fit(size.width, size.height, density)
        val time = sim.time
        if (text !== measurer) {
            measurer = text
            badgeLayouts.clear()
            labelText = null
            labelLayout = null
            legendLayout = null
            cachedLegendScale = -1.0
        }

        // --- Fondo ---
        ensureScenery(map, geos, cam)
        flashes.update(s, geos, time)
        drawSky()
        shapes(map.behind, cam)
        polygon(mountainPath, map.mountain, cam)
        drawPath(mountainPath, Palette.SnowLit)
        shapes(map.onMountain, cam)
        // Los pinos de la montaña van bajo el velo; los de la colina del primer plano, encima de ella.
        pines(inFront = false)
        // Velo sobre la parte de montaña que aún no está abierta (en la llegada a una estación
        // se levanta un momento para enseñarla entera).
        val reveal = cam.reveal
        val fogY = map.fogLimitY(s.zone)
        if (fogY > 0f && reveal < 1f) {
            val bottom = cam.sy(fogY)
            val band = dp(FOG_BAND_DP)
            val alpha = 1f - reveal
            clipPath(mountainPath) {
                val solid = (bottom - band).coerceIn(0f, size.height)
                if (solid > 0f) drawRect(fog, Offset.Zero, Size(size.width, solid), alpha = alpha)
                if (bottom - band < size.height && bottom > 0f) {
                    val brush = fogBrush ?: Brush.verticalGradient(listOf(fog, fogClear), startY = 0f, endY = band).also { fogBrush = it }
                    translate(0f, bottom - band) { drawRect(brush, Offset.Zero, Size(size.width, band), alpha = alpha) }
                }
            }
        }
        shapes(map.front, cam)
        pines(inFront = true)
        val wpd = density / cam.scale
        val plazaTop = cam.sy(map.plazaTop)
        drawRect(Palette.Plaza, Offset(0f, plazaTop), Size(size.width, size.height - plazaTop))
        plazaEdge(plazaTop)
        // El paseo: por aquí se anda de la Taquilla a las colas y del final de las pistas a los remontes.
        val walk = plazaTop + dp(Layout.WALK_DP)
        drawLine(Palette.Walkway, Offset(0f, walk), Offset(size.width, walk), dp(WALKWAY_DP))
        // Y los caminos que bajan al paseo desde el final de cada pista (la cinta tapa su arranque).
        for (j in geos.slopes.indices) {
            val geo = geos.slopes[j]
            if (geos.slopeToNode[j] >= 0 || s.slopeLevel(geo.slot.id) <= 0) continue
            val end = Geo.RIBBON_SAMPLES
            val x = cam.sx(geo.px[end])
            drawLine(Palette.Walkway, Offset(x, cam.sy(geo.py[end])), Offset(x, walk), dp(PATH_DP))
        }
        liftVisuals(s, geos)

        // --- Pistas ---
        val sel = ui.selection
        drawSlopes(s, geos, cam, wpd, sim, sel, time, reveal)

        // --- Remontes ---
        for (i in geos.lifts.indices) {
            val geo = geos.lifts[i]
            val slot = geo.slot
            val level = s.liftLevel(slot.id)
            if (level <= 0 && slot.zone > s.zone + 1 && reveal <= 0f) continue
            // El cable arranca en su pie en la plaza (más alto si de él cuelgan sillas o cabinas) o en el nodo.
            val by = if (level > 0) cableBottomY(i, geos, map, wpd) else geo.by
            val b = Offset(cam.sx(geo.bx), cam.sy(by))
            val tp = Offset(cam.sx(geo.tx), cam.sy(geo.ty))
            val selected = sel is Selection.Lift && sel.id == slot.id
            if (selected) drawLine(selectHalo, b, tp, dp(9f), StrokeCap.Round)
            if (level <= 0) {
                val faint = slot.zone > s.zone
                val color = when {
                    !faint -> Palette.Dashed
                    slot.zone == s.zone + 1 -> Palette.DashedFaint
                    else -> Palette.DashedFaint.copy(alpha = reveal)
                }
                drawLine(color, b, tp, dp(if (faint) 1.2f else 1.6f), pathEffect = if (faint) dashedFine else dashed)
                if (!faint) {
                    station(b, Palette.Dashed, hollow = true)
                    station(tp, Palette.Dashed, hollow = true)
                }
                continue
            }
            val flash = flashes.lift(i, time)
            if (flash >= 0f) liftFlash(b, tp, flash)
            drawLift(i, geo, Lifts.typeDef(st, Lifts.typeIndex(slot, level)), b, tp, by, sim, cam)
            station(b, Palette.Cable, hollow = false)
            station(tp, Palette.Cable, hollow = false)
        }

        // Las señales de salida de las pistas, encima de los remontes para que ninguna cabina las tape:
        // la dificultad también se lee por la forma.
        for (j in geos.slopes.indices) {
            val geo = geos.slopes[j]
            if (s.slopeLevel(geo.slot.id) > 0) startSign(geo, cam, wpd)
        }
        // Las insignias «+k» (mejoras por encima del mejor tipo de remonte), discretas, al lado del
        // cuadrado de arriba. Van en una segunda pasada para que ninguna cabina vecina las tape.
        for (i in geos.lifts.indices) {
            val geo = geos.lifts[i]
            val level = s.liftLevel(geo.slot.id)
            if (level <= 0) continue
            val extra = Lifts.extra(st, Lifts.typeIndex(geo.slot, level))
            val top = geos.liftTopNode[i]
            if (extra > 0) badge(text, extra, geo, geos.badgeSide[top], cam)
        }

        // --- Edificios: rectángulos redondeados con el icono de lo que son ---
        for (k in st.services.indices) {
            val def = st.services[k]
            if (s.serviceCount(def.id) <= 0) continue
            val c = serviceCenter(cam, map, def.id)
            if (c.isUnspecified) continue
            val selected = sel is Selection.Service && sel.id == def.id
            building(
                c, dp(Layout.BUILDING_W_DP), dp(Layout.BUILDING_H_DP), Palette.Building, icons.services[def.id],
                dp(SERVICE_ICON_DP), selected,
            )
        }
        val tc = ticketCenter(cam, map)
        val sinceTap = time - ui.lastTapTime
        val bounce = if (sinceTap in 0f..0.22f) 1f + TICKET_BOUNCE * (1f - sinceTap / 0.22f) else 1f
        if (s.taps < 3) {
            // Pista para el primer toque: anillo que se expande.
            val p = (time * 0.9f) % 1f
            drawCircle(Palette.Taquilla.copy(alpha = 0.85f * (1f - p)), dp(16f) + dp(16f) * p, tc, style = stroke(dp(2.5f)))
        }
        building(
            tc, dp(Layout.TICKET_W_DP) * bounce, dp(Layout.TICKET_H_DP) * bounce, Palette.Taquilla, icons.ticket,
            dp(TICKET_ICON_DP) * bounce, sel is Selection.TicketOffice, inkIcon,
        )

        // --- Esquiadores ---
        drawSkiers(sim, cam, time)

        // --- Rótulo de la zona siguiente y leyenda de la escala de puntos ---
        // La leyenda se coloca antes para que el rótulo no la pise; se dibuja encima, como antes.
        placeLegend(sim, ui, text)
        drawZoneLabel(s, cam, ui, icons, text)
        drawLegend()

        // --- Destello de la llegada a una estación ---
        val flash = cam.flash
        if (flash > 0f) drawRect(Palette.Snow, alpha = flash)

        // --- Textos flotantes «+5 €» ---
        for (f in floaters) {
            if (!f.active) continue
            val p = (time - f.start) / FLOAT_SECONDS
            if (p >= 1f || p < 0f) {
                f.active = false
                continue
            }
            val lay = f.layout ?: continue
            val rise = dp(38f) * (1f - (1f - p) * (1f - p))
            drawText(
                lay,
                topLeft = Offset(f.x - lay.size.width / 2f, f.y - lay.size.height - dp(14f) - rise),
                alpha = 1f - p * p,
            )
        }
    }

    /**
     * Las pistas. Una construida es una cinta de su color del ancho por el que van los esquiadores,
     * más estrecha en los extremos, con un borde blanco fino que la separa de lo que cruza. Los
     * esquiadores se ven encima por su aro blanco (en las negras) o por el punto (en las verdes).
     * Las que aún no están, a trazos. Va en su propia función para que `draw` no pase del tamaño que
     * la JVM compila.
     */
    private fun DrawScope.drawSlopes(
        s: GameState, geos: Geo, cam: Camera, wpd: Float, sim: SkierSim, sel: Selection?, time: Float, reveal: Float,
    ) {
        for (j in geos.slopes.indices) {
            val geo = geos.slopes[j]
            val slot = geo.slot
            val level = s.slopeLevel(slot.id)
            val visible = level > 0 || slot.zone <= s.zone + 1 || reveal > 0f
            if (!visible) continue
            if (level > 0) {
                val half = Layout.slopeHalfWidthDp(level)
                ensureRibbons(j, geos, geo, half, cam, wpd)
                val outer = outerRibbons[j]
                if (sel is Selection.Slope && sel.id == slot.id) {
                    drawPath(outer, selectHalo, style = stroke(dp(8f)))
                }
                if (sim.slopeSaturated[j]) {
                    // Pista saturada: late en el rojo de la cola, porque también es un atasco.
                    val pulse = 0.18f + 0.22f * (0.5f + 0.5f * sin(time * 5f))
                    drawPath(outer, Palette.Alert.copy(alpha = pulse), style = stroke(dp(7f)))
                }
                val flash = flashes.slope(j, time)
                if (flash >= 0f) {
                    // Recién comprada o mejorada: un halo dorado que se abre y se apaga.
                    drawPath(outer, Palette.Flash.copy(alpha = 0.7f * (1f - flash)), style = stroke(px(dp(6f + 6f * flash))))
                }
                // Dos rellenos ya hechos y ningún trazo: el borde blanco y la cinta de su color.
                drawPath(casingRibbons[j], Palette.Snow)
                drawPath(outer, Palette.difficulty(slot.difficulty).copy(alpha = SLOPE_ALPHA))
                if (slot.difficulty == Difficulty.PARK) kickers(geo, half, cam, wpd)
                continue
            }
            slopePath(geo, cam)
            when {
                slot.zone <= s.zone -> {
                    if (sel is Selection.Slope && sel.id == slot.id) {
                        drawPath(path, selectHalo, style = stroke(dp(9f)))
                    }
                    drawPath(path, Palette.Dashed, style = stroke(dp(2f), dash = 1))
                }
                slot.zone == s.zone + 1 -> drawPath(path, Palette.DashedFaint, style = stroke(dp(1.5f), dash = 2))
                // Solo en la llegada: lo que habrá más arriba, apenas insinuado.
                else -> drawPath(path, Palette.DashedFaint.copy(alpha = reveal), style = stroke(dp(1.5f), dash = 2))
            }
        }
    }

    /**
     * Los esquiadores: puntos azul marino con un aro blanco fino, que se ven sobre cualquier fondo
     * (las pistas, la nieve, la plaza, las sillas). En la cola se ponen naranjas a los 8 s y rojos,
     * latiendo, a los 14 s. Dentro de una cabina cerrada no se ven; al aparecer o irse, con fundido.
     * Van en su propia función para que `draw` no crezca.
     */
    private fun DrawScope.drawSkiers(sim: SkierSim, cam: Camera, time: Float) {
        val r = dp(DOT_RADIUS_DP)
        val ring = dp(DOT_RING_DP)
        val canvas = drawContext.canvas
        for (d in 0 until SkierSim.N) {
            val st = sim.state[d]
            if (st == SkierSim.FREE) continue
            val a = sim.alpha[d].coerceIn(0f, 1f)
            if (a <= 0.01f) continue
            val c = Offset(cam.sx(sim.x[d]), cam.sy(sim.y[d]))
            val w = sim.wait[d]
            var color = Palette.Ink
            var radius = r
            if (st == SkierSim.QUEUE || (st == SkierSim.LEAVE && sim.angry[d])) {
                if (w >= SkierSim.PATIENCE_RED || sim.angry[d]) {
                    color = Palette.QueueAngry
                    radius = r * (1f + 0.3f * (0.5f + 0.5f * sin(time * 10f + d)))
                } else if (w >= SkierSim.PATIENCE_ORANGE) {
                    color = Palette.QueueWait
                }
            }
            if (a >= 1f && radius == r && color == Palette.Ink) {
                // Lo normal, con sus pinturas: el mismo dibujo con la mitad de llamadas al lienzo.
                canvas.drawCircle(c, r + ring, ringPaint)
                canvas.drawCircle(c, r, dotPaint)
            } else {
                drawCircle(Palette.Snow, radius + ring, c, alpha = a)
                drawCircle(color, radius, c, alpha = a)
            }
        }
    }

    /**
     * El cielo en franjas lisas, de más azul arriba a casi blanco abajo (en las tres cuartas partes
     * de arriba; luego, liso), y la cordillera lejana muy pálida detrás de las montañas del fondo.
     */
    private fun DrawScope.drawSky() {
        val bandH = size.height * SKY_SPAN / Palette.SKY_BANDS
        for (k in 0 until Palette.SKY_BANDS) {
            drawRect(Palette.skyBand(k), Offset(0f, k * bandH), Size(size.width, bandH + 1f))
        }
        val low = Palette.SKY_BANDS * bandH
        drawRect(Palette.SkyLow, Offset(0f, low), Size(size.width, size.height - low))
        drawPath(farPath, Palette.FarRange)
    }

    /** Un borde de nieve entre la montaña y la plaza, que queda más baja, con su sombra sobre ella. */
    private fun DrawScope.plazaEdge(plazaTop: Float) {
        drawRect(Palette.BankShadow, Offset(0f, plazaTop + dp(2f)), Size(size.width, dp(3f)))
        drawRect(Palette.BankShade, Offset(0f, plazaTop + dp(5f)), Size(size.width, dp(2f)))
        drawRect(Palette.SnowLow, Offset(0f, plazaTop - dp(2f)), Size(size.width, dp(4f)))
    }

    /**
     * El destello de un remonte recién comprado o mejorado ([p], de 0 a 1): un halo dorado a lo
     * largo del cable y un aro que se abre en su punta de arriba, y los dos se apagan.
     */
    private fun DrawScope.liftFlash(b: Offset, tp: Offset, p: Float) {
        drawLine(Palette.Flash.copy(alpha = 0.6f * (1f - p)), b, tp, dp(7f + 5f * p), StrokeCap.Round)
        drawCircle(
            Palette.Flash.copy(alpha = 0.8f * (1f - p)), dp(6f + 18f * p), tp,
            style = stroke(px(dp(2.4f * (1f - p) + 0.6f))),
        )
    }

    /**
     * Coloca la leyenda de la escala de puntos, sin dibujarla: arriba a la izquierda, o debajo del
     * aviso de cuello de botella si lo pisaría (con letra grande en una pantalla estrecha no caben
     * los dos arriba).
     */
    private fun placeLegend(sim: SkierSim, ui: SceneUi, text: TextMeasurer) {
        legendShown = sim.scale > 1.0
        if (!legendShown) return
        if (sim.scale != cachedLegendScale) {
            cachedLegendScale = sim.scale
            legendLayout = text.measure(ui.legend(sim.scale), legendStyle)
        }
        val lay = legendLayout!!
        val x0 = dp(14f)
        var y0 = dp(10f)
        val a = ui.avoid
        if (!a.isEmpty && x0 + lay.size.width + dp(20f) > a.left && y0 - dp(3f) < a.bottom) y0 = a.bottom + dp(7f)
        legendX = x0
        legendY = y0
        legendRect[0] = x0 - dp(6f)
        legendRect[1] = y0 - dp(3f)
        legendRect[2] = x0 + lay.size.width + dp(16f)
        legendRect[3] = y0 + lay.size.height + dp(3f)
    }

    private fun DrawScope.drawLegend() {
        if (!legendShown) return
        val lay = legendLayout!!
        val x0 = legendX
        val y0 = legendY
        drawRoundRect(
            legendBack, Offset(x0 - dp(6f), y0 - dp(3f)),
            Size(lay.size.width + dp(22f), lay.size.height + dp(6f)), CornerRadius(dp(8f)),
        )
        drawCircle(Palette.Ink, dp(DOT_RADIUS_DP), Offset(x0 + dp(2f), y0 + lay.size.height / 2f))
        drawText(lay, topLeft = Offset(x0 + dp(10f), y0))
    }

    /**
     * El cartel de la zona siguiente, en su sitio de la montaña; pero nunca cortado por arriba ni
     * debajo del aviso de cuello de botella o de la leyenda: si los pisaría, baja justo debajo
     * ([below]). Se toca donde se dibuja.
     */
    private fun DrawScope.drawZoneLabel(s: GameState, cam: Camera, ui: SceneUi, icons: SceneIcons, text: TextMeasurer) {
        zoneRectValid = false
        val st = s.station
        val label = ui.zoneLabel
        if (label == null || s.zone >= st.lastZone) return
        val pos = st.map.zoneLabelPos(s.zone + 1)
        if (label != labelText) {
            labelText = label
            labelLayout = text.measure(label, labelStyle)
        }
        val lay = labelLayout!!
        val icon = dp(14f)
        val padH = dp(10f)
        val w = lay.size.width + icon + dp(6f) + padH * 2
        val h = max(lay.size.height.toFloat(), icon) + dp(10f)
        val left = cam.sx(pos.x) - w / 2f
        val gap = dp(LABEL_GAP_DP)
        var top = max(cam.sy(pos.y) - h / 2f, dp(LABEL_MARGIN_DP))
        val a = ui.avoid
        if (!a.isEmpty) top = below(top, left, w, h, a.left, a.top, a.right, a.bottom, gap)
        if (legendShown) top = below(top, left, w, h, legendRect[0], legendRect[1], legendRect[2], legendRect[3], gap)
        if (top >= size.height) return
        val cy = top + h / 2f
        // Si ya se puede pagar, el cartel invita a tocarlo: dorado como la Taquilla (en la montaña,
        // el dorado es lo que se toca) y con el candado abierto.
        val ready = s.money >= st.zone(s.zone + 1).unlockCost
        val fill = if (ready) Palette.Taquilla else Palette.Snow.copy(alpha = 0.92f)
        val edge = if (ready) Palette.Snow else Palette.Dashed
        drawRoundRect(fill, Offset(left, top), Size(w, h), CornerRadius(h / 2f))
        drawRoundRect(edge, Offset(left, top), Size(w, h), CornerRadius(h / 2f), style = stroke(dp(if (ready) 2f else 1f)))
        translate(left + padH, cy - icon / 2f) {
            val painter = if (ready) icons.unlock else icons.lock
            with(painter) { draw(Size(icon, icon), colorFilter = if (ready) tintReady else tintLocked) }
        }
        drawText(lay, topLeft = Offset(left + padH + icon + dp(6f), cy - lay.size.height / 2f))
        zoneDrawn[0] = left; zoneDrawn[1] = top
        zoneDrawn[2] = left + w; zoneDrawn[3] = top + h
        // El cartel mide menos de 48 dp de alto: la zona de toque se amplía, el dibujo no.
        val padX = max(0f, dp(2 * TOUCH_DP) - w) / 2f
        val padY = max(0f, dp(2 * TOUCH_DP) - h) / 2f
        zoneRect[0] = left - padX; zoneRect[1] = top - padY
        zoneRect[2] = left + w + padX; zoneRect[3] = top + h + padY
        zoneRectValid = true
    }

    /** El cartel de la zona siguiente tal y como se dibujó en el último frame (px), o null. Para los tests. */
    fun zoneLabelBounds(): Rect? =
        if (zoneRectValid) Rect(zoneDrawn[0], zoneDrawn[1], zoneDrawn[2], zoneDrawn[3]) else null

    /** La leyenda de la escala de puntos en el último frame (px), o null si no salió. Para los tests. */
    fun legendBounds(): Rect? =
        if (legendShown) Rect(legendRect[0], legendRect[1], legendRect[2], legendRect[3]) else null

    /**
     * Rehace el fondo guardado si se ha movido la cámara o ha cambiado la estación: la cordillera
     * lejana y, de cada pino, su tronco, sus dos pisos de copa y su nieve (la punta y un poco bajo
     * el piso de arriba, dentro de la copa).
     */
    private fun ensureScenery(map: MountainMap, geos: Geo, cam: Camera) {
        val x0 = cam.sx(0f)
        val y0 = cam.sy(0f)
        if (geos === sceneryGeo && x0 == sceneryCam[0] && y0 == sceneryCam[1] && cam.scale == sceneryCam[2]) return
        sceneryGeo = geos
        sceneryCam[0] = x0
        sceneryCam[1] = y0
        sceneryCam[2] = cam.scale
        farPath.reset()
        for (k in 0 until FAR_RANGE.size / 2) {
            val x = cam.sx(FAR_RANGE[2 * k])
            val y = cam.sy(FAR_RANGE[2 * k + 1])
            if (k == 0) farPath.moveTo(x, y) else farPath.lineTo(x, y)
        }
        farPath.close()
        for (f in 0..1) {
            pineTrunks[f].reset()
            pineCrowns[f].reset()
            pineSnow[f].reset()
            pineAny[f] = false
        }
        val pines = map.pines
        for (k in pines.indices) {
            val f = if (geos.pineInFront[k]) 1 else 0
            pineAny[f] = true
            val x = cam.sx(pines[k].x)
            val y = cam.sy(pines[k].y)
            val sc = Layout.pineScale(k)
            val hw = dp(Layout.PINE_W_DP / 2f) * sc
            val h = dp(Layout.PINE_H_DP) * sc
            val trunk = h * Layout.PINE_TRUNK
            val tw = dp(0.7f) * sc
            val trunkTop = y - trunk - dp(0.5f)
            pineTrunks[f].apply {
                moveTo(x - tw, trunkTop)
                lineTo(x + tw, trunkTop)
                lineTo(x + tw, y)
                lineTo(x - tw, y)
                close()
            }
            triangle(pineCrowns[f], x, y - h * Layout.PINE_LOW_TOP, hw, y - trunk)
            triangle(pineCrowns[f], x, y - h, hw * Layout.PINE_UP_W, y - h * Layout.PINE_UP_BASE)
            for (c in 0..1) {
                val top = y - h * Layout.pineSnowTop(c)
                triangle(pineSnow[f], x, top, hw * Layout.pineSnowHalf(c), top + h * Layout.pineSnowHeight(c))
            }
        }
    }

    /** Un triángulo con la punta en ([x], [top]) y la base horizontal en [baseY], de medio ancho [half]. */
    private fun triangle(p: Path, x: Float, top: Float, half: Float, baseY: Float) {
        p.moveTo(x - half, baseY)
        p.lineTo(x + half, baseY)
        p.lineTo(x, top)
        p.close()
    }

    /**
     * Rehace la cinta de la pista [j] y su borde blanco si hace falta: si cambia la estación o la
     * cámara (se mueve o hace zoom: al abrir una zona o al girar la pantalla), los de todas; si sube
     * el nivel de la pista (más ancha), solo los suyos. El resto de frames se dibujan los de antes.
     */
    private fun ensureRibbons(j: Int, geos: Geo, geo: Geo.SlopeGeo, half: Float, cam: Camera, wpd: Float) {
        val n = geos.slopes.size
        if (outerRibbons.size != n) {
            outerRibbons = Array(n) { Path() }
            casingRibbons = Array(n) { Path() }
            ribbonHalf = FloatArray(n) { -1f }
        }
        val x0 = cam.sx(0f)
        val y0 = cam.sy(0f)
        if (geos !== ribbonGeo || x0 != ribbonCam[0] || y0 != ribbonCam[1] || cam.scale != ribbonCam[2]) {
            ribbonGeo = geos
            ribbonCam[0] = x0
            ribbonCam[1] = y0
            ribbonCam[2] = cam.scale
            ribbonHalf.fill(-1f)
        }
        if (ribbonHalf[j] != half) {
            ribbonHalf[j] = half
            ribbonPath(outerRibbons[j], geo, half, cam, wpd)
            // El borde blanco es lo que queda entre la cinta algo más ancha y la algo más estrecha
            // (relleno par-impar): lo mismo que un trazo de 2·CASING_DP por el contorno, pero ya hecho.
            val casing = casingRibbons[j]
            ribbonPath(casing, geo, half, cam, wpd, insetDp = -CASING_DP)
            ribbonPath(casingInner, geo, half, cam, wpd, insetDp = CASING_DP)
            casing.addPath(casingInner)
            casing.fillType = PathFillType.EvenOdd
        }
    }

    /**
     * Un remonte con sus sillas o cabinas, una a una tal y como las lleva la simulación (así sus
     * pasajeros van siempre en ellas). [by] es la altura a la que arranca el cable abajo.
     */
    private fun DrawScope.drawLift(
        i: Int, geo: Geo.LiftGeo, type: LiftTypeDef, b: Offset, tp: Offset, by: Float, sim: SkierSim, cam: Camera,
    ) {
        val count = sim.chairCount[i]
        when (SkierSim.visualOf(type)) {
            SkierSim.VISUAL_CONVEYOR -> {
                // Cinta: banda ancha gris oscuro (se ve construida sobre la nieve y la plaza) con
                // marcas blancas que avanzan.
                drawLine(Palette.Conveyor, b, tp, dp(CONVEYOR_DP), StrokeCap.Round)
                val n = Offset(geo.nx, geo.ny) * dp(2f)
                for (k in 0 until count) {
                    val t = sim.chairT(i, k)
                    val c = Offset(cam.sx(geo.x(t)), cam.sy(by + (geo.ty - by) * t))
                    drawLine(Palette.Snow, c - n, c + n, dp(1.2f))
                }
            }
            SkierSim.VISUAL_TBAR -> {
                // Telesquí: cable fino con perchas en T colgando.
                towers(b, tp, TBAR_TOWER_DP)
                drawLine(Palette.Cable, b, tp, dp(1.2f))
                val hang = dp(SkierSim.TBAR_HANG_DP)
                val half = dp(1.8f)
                for (k in 0 until count) {
                    val t = sim.chairT(i, k)
                    val cx = cam.sx(geo.x(t))
                    val cy = cam.sy(by + (geo.ty - by) * t)
                    drawLine(Palette.Cable, Offset(cx, cy), Offset(cx, cy + hang), dp(1f))
                    drawLine(Palette.Cable, Offset(cx - half, cy + hang), Offset(cx + half, cy + hang), dp(1.4f), StrokeCap.Round)
                }
            }
            SkierSim.VISUAL_CHAIR -> {
                // Telesillas: sillas colgadas, tan anchas como sus plazas (2, 4 o 6).
                val seats = type.seats
                towers(b, tp, CHAIR_TOWER_DP)
                drawLine(Palette.Cable, b, tp, dp(1.6f + 0.1f * seats))
                val hang = dp(SkierSim.CHAIR_HANG_DP)
                val half = dp(seats * SkierSim.CHAIR_SEAT_DP / 2f + 0.8f)
                // Más finas y más claras que el cable: a 360 dp no parecen una escalera y los
                // pasajeros (puntos) se distinguen del asiento.
                for (k in 0 until count) {
                    val t = sim.chairT(i, k)
                    val cx = cam.sx(geo.x(t))
                    val cy = cam.sy(by + (geo.ty - by) * t)
                    drawLine(Palette.Chair, Offset(cx, cy), Offset(cx, cy + hang), dp(CHAIR_HANGER_DP))
                    drawLine(Palette.Chair, Offset(cx - half, cy + hang), Offset(cx + half, cy + hang), dp(CHAIR_SEAT_LINE_DP), StrokeCap.Round)
                }
            }
            SkierSim.VISUAL_CABIN -> {
                // Telecabina: cabinas redondeadas colgadas. Los pasajeros van dentro y se ven en la
                // ventana, uno por punto.
                towers(b, tp, CABIN_TOWER_DP)
                drawLine(Palette.Cable, b, tp, dp(2.2f))
                val hang = dp(SkierSim.CABIN_HANG_DP)
                val w = dp(SkierSim.CABIN_W_DP)
                val h = dp(SkierSim.CABIN_H_DP)
                val corner = CornerRadius(dp(2f))
                for (k in 0 until count) {
                    val t = sim.chairT(i, k)
                    val cx = cam.sx(geo.x(t))
                    val cy = cam.sy(by + (geo.ty - by) * t)
                    drawLine(Palette.Cable, Offset(cx, cy), Offset(cx, cy + hang), dp(1f))
                    val tl = Offset(cx - w / 2f, cy + hang)
                    drawRoundRect(Palette.Snow, tl, Size(w, h), corner)
                    windowBand(tl.x + dp(1.3f), tl.y + dp(1.3f), w - dp(2.6f), dp(2.6f), Palette.Window, sim.chairLoad(i, k), CABIN_HEADS)
                    drawRoundRect(Palette.Cable, tl, Size(w, h), corner, style = stroke(dp(1.1f)))
                }
            }
            else -> {
                // Teleférico: doble cable y cabinas grandes, blancas con una franja roja abajo (no
                // se confunden con las pistas rojas), con su franja de ventanas.
                towers(b, tp, CABIN_TOWER_DP)
                val off = Offset(geo.nx, geo.ny) * dp(1.4f)
                drawLine(Palette.Cable, b - off, tp - off, dp(1.4f))
                drawLine(Palette.Cable, b + off, tp + off, dp(1.4f))
                val hang = dp(SkierSim.TRAM_HANG_DP)
                val w = dp(SkierSim.TRAM_W_DP)
                val h = dp(SkierSim.TRAM_H_DP)
                val corner = CornerRadius(dp(2.5f))
                for (k in 0 until count) {
                    val t = sim.chairT(i, k)
                    val cx = cam.sx(geo.x(t))
                    val cy = cam.sy(by + (geo.ty - by) * t)
                    drawLine(Palette.Cable, Offset(cx, cy), Offset(cx, cy + hang), dp(1.3f))
                    val tl = Offset(cx - w / 2f, cy + hang)
                    drawRoundRect(Palette.Snow, tl, Size(w, h), corner)
                    drawRoundRect(Palette.Tram, Offset(tl.x, tl.y + h * (1f - TRAM_BAND)), Size(w, h * TRAM_BAND), corner)
                    windowBand(tl.x + dp(1.6f), tl.y + dp(1.5f), w - dp(3.2f), h * 0.4f, Palette.Window, sim.chairLoad(i, k), TRAM_HEADS)
                    drawRoundRect(Palette.Cable, tl, Size(w, h), corner, style = stroke(dp(1.1f)))
                }
            }
        }
    }

    /**
     * Torres de un remonte (las reparte [Layout.towerAtDp]): postes bajo el cable con su brazo,
     * apartados de las puntas. Van debajo del cable y de las sillas, que pasan por delante.
     */
    private fun DrawScope.towers(b: Offset, tp: Offset, heightDp: Float) {
        val len = (tp - b).getDistance()
        val lenDp = len / density
        val n = Layout.towerCount(lenDp)
        val h = dp(heightDp)
        val arm = dp(TOWER_ARM_DP)
        for (k in 0 until n) {
            val p = b + (tp - b) * (Layout.towerAtDp(k, n, lenDp) / lenDp)
            drawLine(Palette.Cable, p, Offset(p.x, p.y + h), dp(TOWER_POST_DP))
            drawLine(Palette.Cable, Offset(p.x - arm, p.y), Offset(p.x + arm, p.y), dp(TOWER_ARM_LINE_DP), StrokeCap.Round)
        }
    }

    /** Franja de ventanas de una cabina, con una cabeza por cada pasajero (hasta [max]). */
    private fun DrawScope.windowBand(x: Float, y: Float, w: Float, h: Float, color: Color, load: Int, max: Int) {
        drawRect(color, Offset(x, y), Size(w, h))
        val n = minOf(load, max)
        val r = dp(HEAD_DP)
        for (m in 0 until n) {
            drawCircle(Palette.Ink, r, Offset(x + w * (m + 0.5f) / max, y + h - r * 0.9f))
        }
    }

    /** Saltos del snowpark: tres rampas blancas atravesadas, con su sombra debajo. */
    private fun DrawScope.kickers(geo: Geo.SlopeGeo, halfDp: Float, cam: Camera, wpd: Float) {
        val lenDp = geo.length / wpd
        for (t in KICKERS) {
            val half = dp(halfDp * Layout.slopeTaper(t * lenDp, lenDp) + 2f)
            val dx = geo.dx(t) * cam.scale
            val dy = geo.dy(t) * cam.scale
            val len = sqrt(dx * dx + dy * dy)
            if (len < 1e-3f) continue
            val ux = dx / len
            val uy = dy / len
            val c = Offset(cam.sx(geo.x(t)), cam.sy(geo.y(t)))
            val n = Offset(-uy, ux) * half
            val down = Offset(ux, uy) * dp(2.2f)
            drawLine(Palette.ParkShadow, c - n + down, c + n + down, dp(2.2f), StrokeCap.Round)
            drawLine(Palette.Snow, c - n, c + n, dp(2.6f), StrokeCap.Round)
        }
    }

    /** Relieve decorativo: cada forma con su relleno (el lago, además, con su orilla). */
    private fun DrawScope.shapes(list: List<com.skiapp.data.Shape>, cam: Camera) {
        for (k in list.indices) {
            val shape = list[k]
            polygon(path, shape.points, cam)
            drawPath(path, fillColor(shape.fill))
            if (shape.fill == Fill.LAKE) drawPath(path, Palette.LakeEdge, style = stroke(dp(1.5f)))
            if (shape.fill == Fill.ICE) drawPath(path, Palette.LakeEdge.copy(alpha = 0.6f), style = stroke(dp(1f)))
        }
    }

    private fun fillColor(f: Fill): Color = when (f) {
        Fill.BACK -> Palette.BackMountain
        Fill.SNOW -> Palette.SnowLit
        Fill.SHADOW -> Palette.MountainShadow
        Fill.ICE -> Palette.Ice
        Fill.LAKE -> Palette.Lake
    }

    /** Aspecto de cada remonte construido (-1 si no): de él depende lo alto que va el pie del cable. */
    private fun liftVisuals(s: GameState, geos: Geo) {
        if (liftVis.size != geos.lifts.size) liftVis = IntArray(geos.lifts.size)
        for (i in geos.lifts.indices) {
            val g = geos.lifts[i]
            val level = s.liftLevel(g.slot.id)
            liftVis[i] = if (level > 0) SkierSim.visualOf(Lifts.typeDef(s.station, Lifts.typeIndex(g.slot, level))) else -1
        }
    }

    /** Donde arranca el cable del remonte construido [i] (unidades de mapa). */
    private fun cableBottomY(i: Int, geos: Geo, map: MountainMap, wpd: Float): Float =
        if (geos.liftBottomNode[i] >= 0) geos.lifts[i].by else Layout.cableBottomY(liftVis[i], map.plazaTop, wpd)

    /** Cuadrado de una punta de un remonte: lleno si está construido, solo el borde si aún no. */
    private fun DrawScope.station(c: Offset, color: Color, hollow: Boolean) {
        val s = dp(STATION_DP)
        if (hollow) {
            drawRoundRect(color, Offset(c.x - s / 2, c.y - s / 2), Size(s, s), CornerRadius(dp(1.5f)), style = stroke(dp(1.2f)))
        } else {
            drawRoundRect(color, Offset(c.x - s / 2, c.y - s / 2), Size(s, s), CornerRadius(dp(1.5f)))
        }
    }

    /**
     * Edificio, todo dentro de su rectángulo ([w] × [h] centrado en [c]): un rectángulo redondeado
     * de su color con el icono de lo que es ([tint]: blanco cálido o, en la Taquilla, tinta), de
     * [iconSize] de lado.
     */
    private fun DrawScope.building(
        c: Offset, w: Float, h: Float, color: Color, icon: Painter?, iconSize: Float, selected: Boolean,
        tint: ColorFilter = white,
    ) {
        val l = c.x - w / 2f
        val t = c.y - h / 2f
        // Una sombra corta abajo y algo a la derecha, como si el sol estuviera arriba a la izquierda.
        drawRoundRect(buildingShadow, Offset(l + dp(0.8f), t + dp(1.8f)), Size(w, h), CornerRadius(dp(BUILDING_CORNER_DP)))
        if (selected) {
            drawRoundRect(selectHalo, Offset(l - dp(4f), t - dp(4f)), Size(w + dp(8f), h + dp(8f)), CornerRadius(dp(7f)))
        }
        drawRoundRect(color, Offset(l, t), Size(w, h), CornerRadius(dp(BUILDING_CORNER_DP)))
        if (icon != null) {
            translate(c.x - iconSize / 2f, c.y - iconSize / 2f) {
                with(icon) { draw(Size(iconSize, iconSize), colorFilter = tint) }
            }
        }
    }

    /**
     * Pinos del mapa ([inFront]: los de la colina del primer plano o los demás): un tronco corto,
     * dos pisos de copa y nieve en la punta y bajo el piso de arriba, con el pie en su punto. Van
     * en tres trazados guardados ([ensureScenery]): los troncos, las copas y la nieve.
     */
    private fun DrawScope.pines(inFront: Boolean) {
        val f = if (inFront) 1 else 0
        if (!pineAny[f]) return
        drawPath(pineTrunks[f], Palette.Trunk)
        drawPath(pineCrowns[f], Palette.Pine)
        drawPath(pineSnow[f], Palette.PineSnow)
    }

    /**
     * Insignia «+k» de un remonte: texto pequeño y gris sobre una pastilla blanca suave, a un lado de
     * su punta de arriba ([side]; al otro si en ese no cabe en la pantalla) y por encima de ella: algo
     * apartada del cuadrado, para no tapar los cables y las pistas que salen de él, y sobre la fila
     * de la cola que sale del nodo.
     */
    private fun DrawScope.badge(text: TextMeasurer, extra: Int, geo: Geo.LiftGeo, side: Int, cam: Camera) {
        val lay = badgeLayouts.get(extra) ?: text.measure("+$extra", badgeStyle).also { badgeLayouts.put(extra, it) }
        val w = lay.size.width + 2f * dp(BADGE_PAD_DP)
        val h = lay.size.height.toFloat()
        val half = dp(BADGE_SIDE_DP)
        val up = dp(BADGE_UP_DP)
        val cx = cam.sx(geo.tx)
        val top = cam.sy(geo.ty) - up
        val right = cx + half + dp(BADGE_GAP_DP)
        val left = cx - half - dp(BADGE_GAP_DP) - w
        val x = if (side > 0) (if (right + w > size.width) left else right) else (if (left < 0f) right else left)
        drawRoundRect(badgeBack, Offset(x, top), Size(w, h), CornerRadius(h / 2f))
        drawText(lay, topLeft = Offset(x + dp(BADGE_PAD_DP), top))
    }

    private fun polygon(p: Path, pts: List<P>, cam: Camera) {
        p.reset()
        for (k in pts.indices) {
            val pt = pts[k]
            val x = cam.sx(pt.x)
            val y = cam.sy(pt.y)
            if (k == 0) p.moveTo(x, y) else p.lineTo(x, y)
        }
        p.close()
    }

    /**
     * Contorno de una pista construida en [into]: los dos bordes de la cinta (el ancho de los
     * esquiadores, que se estrecha en los extremos) y dos puntas redondas. Un solo contorno, así que
     * se rellena de una vez. Con [insetDp] sale más estrecho (> 0) o más ancho (< 0): los dos lados
     * del borde blanco. Nunca por debajo de [MIN_HALF_DP] de medio ancho.
     */
    private fun ribbonPath(into: Path, geo: Geo.SlopeGeo, halfDp: Float, cam: Camera, wpd: Float, insetDp: Float = 0f) {
        val n = Geo.RIBBON_SAMPLES
        val lenDp = geo.length / wpd
        into.reset()
        for (k in 0..n) {
            val h = dp(max(MIN_HALF_DP, halfDp * Layout.slopeTaper(k * lenDp / n, lenDp) - insetDp))
            val x = cam.sx(geo.px[k]) + geo.pnx[k] * h
            val y = cam.sy(geo.py[k]) + geo.pny[k] * h
            if (k == 0) into.moveTo(x, y) else into.lineTo(x, y)
        }
        val endR = dp(max(MIN_HALF_DP, halfDp * Layout.TAPER_MIN - insetDp))
        roundEnd(into, cam.sx(geo.px[n]), cam.sy(geo.py[n]), geo.pny[n], -geo.pnx[n], geo.pnx[n], geo.pny[n], endR)
        for (k in n downTo 0) {
            val h = dp(max(MIN_HALF_DP, halfDp * Layout.slopeTaper(k * lenDp / n, lenDp) - insetDp))
            into.lineTo(cam.sx(geo.px[k]) - geo.pnx[k] * h, cam.sy(geo.py[k]) - geo.pny[k] * h)
        }
        roundEnd(into, cam.sx(geo.px[0]), cam.sy(geo.py[0]), -geo.pny[0], geo.pnx[0], -geo.pnx[0], -geo.pny[0], endR)
        into.close()
    }

    /**
     * Media vuelta de radio [r] alrededor de (cx, cy) en [path]: de c + n·r a c − n·r pasando por
     * c + u·r, con dos cuartos de círculo.
     */
    private fun roundEnd(path: Path, cx: Float, cy: Float, ux: Float, uy: Float, nx: Float, ny: Float, r: Float) {
        val k = ARC_K * r
        val mx = cx + ux * r
        val my = cy + uy * r
        path.cubicTo(cx + nx * r + ux * k, cy + ny * r + uy * k, mx + nx * k, my + ny * k, mx, my)
        path.cubicTo(mx - nx * k, my - ny * k, cx - nx * r + ux * k, cy - ny * r + uy * k, cx - nx * r, cy - ny * r)
    }

    /**
     * Señal de salida de una pista, sobre la pista pasado su nodo de arriba (y lo bastante lejos
     * para que no la tapen los remontes que salen de él): un disco blanco con el símbolo de su
     * dificultad (● verde, ■ azul, ▲ roja, ◆ negra, ★ snowpark).
     */
    private fun DrawScope.startSign(geo: Geo.SlopeGeo, cam: Camera, wpd: Float) {
        val t = geo.tAt(Layout.signAtDp(geo.length / wpd) * wpd)
        val c = Offset(cam.sx(geo.x(t)), cam.sy(geo.y(t)))
        val d = geo.slot.difficulty
        val color = Palette.difficulty(d)
        drawCircle(Palette.Snow, dp(Layout.SIGN_DP / 2f), c)
        drawCircle(color, dp(Layout.SIGN_DP / 2f), c, style = stroke(dp(1f)))
        val g = dp(GLYPH_DP / 2f)
        when (d) {
            Difficulty.GREEN -> drawCircle(color, g * 0.85f, c)
            Difficulty.BLUE -> drawRect(color, Offset(c.x - g * 0.75f, c.y - g * 0.75f), Size(1.5f * g, 1.5f * g))
            else -> {
                val pts = when (d) {
                    Difficulty.RED -> TRIANGLE
                    Difficulty.BLACK -> DIAMOND
                    else -> STAR
                }
                glyph.reset()
                for (k in 0 until pts.size / 2) {
                    val x = c.x + pts[2 * k] * g
                    val y = c.y + pts[2 * k + 1] * g
                    if (k == 0) glyph.moveTo(x, y) else glyph.lineTo(x, y)
                }
                glyph.close()
                drawPath(glyph, color)
            }
        }
    }

    private fun slopePath(geo: Geo.SlopeGeo, cam: Camera) {
        val slot = geo.slot
        path.reset()
        path.moveTo(cam.sx(slot.p0.x), cam.sy(slot.p0.y))
        path.cubicTo(
            cam.sx(slot.c1.x), cam.sy(slot.c1.y),
            cam.sx(slot.c2.x), cam.sy(slot.c2.y),
            cam.sx(slot.p3.x), cam.sy(slot.p3.y),
        )
    }

    /**
     * Centro de la Taquilla en pantalla: en la fila de edificios de la plaza. Sale de [Layout], como
     * en la simulación de los puntos y en los tests que los vigilan (`DotRules`, `BaseLookTest`).
     */
    fun ticketCenter(cam: Camera, map: MountainMap): Offset =
        Offset(cam.sx(map.ticketOffice.x), cam.sy(Layout.rowY(map.plazaTop, density / cam.scale)))

    /**
     * Centro del edificio de un servicio en pantalla (en la plaza, en su fila), o
     * [Offset.Unspecified] si no tiene sitio. Sin `null`: un `Offset?` es un objeto, y se pide en
     * cada frame.
     */
    fun serviceCenter(cam: Camera, map: MountainMap, id: String): Offset {
        val spot = map.serviceSpots[id] ?: return Offset.Unspecified
        return Offset(cam.sx(spot.x), cam.sy(Layout.serviceY(spot.y, map.plazaTop, density / cam.scale)))
    }

    /** ¿Qué hay bajo el dedo? (coordenadas de pantalla). */
    fun hitTest(px: Float, py: Float, cam: Camera, s: GameState): Selection? {
        val st = s.station
        val map = st.map
        val geos = Geo.of(map)
        val tc = ticketCenter(cam, map)
        if (dist(px, py, tc.x, tc.y) <= dp(TICKET_TOUCH_DP)) return Selection.TicketOffice
        if (zoneRectValid && px in zoneRect[0]..zoneRect[2] && py in zoneRect[1]..zoneRect[3]) {
            return Selection.Zone(s.zone + 1)
        }
        // Los edificios son pequeños y van encima: ganan a remontes y pistas, que se pueden tocar
        // en cualquier punto de su recorrido. Entre los del mismo tipo gana el más cercano.
        var best: Selection? = null
        var bestD = dp(TOUCH_DP)
        for (def in st.services) {
            if (s.serviceCount(def.id) <= 0) continue
            val c = serviceCenter(cam, map, def.id)
            if (c.isUnspecified) continue
            val d = dist(px, py, c.x, c.y)
            if (d < bestD) {
                bestD = d
                best = Selection.Service(def.id)
            }
        }
        if (best != null) return best
        // Un remonte se toca en su línea, en su pie en la plaza o en el zigzag de su cola.
        val plazaTop = cam.sy(map.plazaTop)
        for ((i, geo) in geos.lifts.withIndex()) {
            val slot = geo.slot
            val level = s.liftLevel(slot.id)
            if (slot.zone > s.zone && level <= 0) continue
            var d = segDist(px, py, cam.sx(geo.bx), cam.sy(geo.by), cam.sx(geo.tx), cam.sy(geo.ty))
            if (level > 0 && geos.liftBottomNode[i] < 0) {
                val hx = dp(Layout.ZIGZAG_HALF_DP)
                val inMaze = px in cam.sx(geo.bx) - hx..cam.sx(geo.bx) + hx &&
                    py in plazaTop - dp(MAZE_TOUCH_ABOVE_DP)..plazaTop + dp(Layout.ZIGZAG_BOTTOM_DP)
                if (inMaze) d = 0f
            }
            if (d < bestD) {
                bestD = d
                best = Selection.Lift(slot.id)
            }
        }
        for (geo in geos.slopes) {
            val slot = geo.slot
            if (slot.zone > s.zone && s.slopeLevel(slot.id) <= 0) continue
            var px0 = cam.sx(geo.x(0f))
            var py0 = cam.sy(geo.y(0f))
            for (k in 1..24) {
                val t = k / 24f
                val px1 = cam.sx(geo.x(t))
                val py1 = cam.sy(geo.y(t))
                val d = segDist(px, py, px0, py0, px1, py1)
                if (d < bestD) {
                    bestD = d
                    best = Selection.Slope(slot.id)
                }
                px0 = px1
                py0 = py1
            }
        }
        return best
    }

    private fun dist(x0: Float, y0: Float, x1: Float, y1: Float): Float {
        val dx = x1 - x0
        val dy = y1 - y0
        return sqrt(dx * dx + dy * dy)
    }

    private fun segDist(px: Float, py: Float, ax: Float, ay: Float, bx: Float, by: Float): Float {
        val vx = bx - ax
        val vy = by - ay
        val len2 = vx * vx + vy * vy
        if (len2 < 1e-6f) return dist(px, py, ax, ay)
        val t = (((px - ax) * vx + (py - ay) * vy) / len2).coerceIn(0f, 1f)
        return dist(px, py, ax + vx * t, ay + vy * t)
    }

    companion object {
        const val FOG_BAND_DP = 40f
        const val DOT_RADIUS_DP = 2.25f
        /** Aro blanco alrededor de cada punto (dp): se ven sobre cualquier fondo. */
        const val DOT_RING_DP = 0.8f
        /** Parte de arriba del lienzo con las franjas del cielo; abajo, el tono más claro. */
        private const val SKY_SPAN = 0.75f
        /** El cartel de la zona: margen con el borde de arriba y hueco con el aviso y la leyenda (dp). */
        const val LABEL_MARGIN_DP = 6f
        const val LABEL_GAP_DP = 6f

        /**
         * La cordillera lejana, en coordenadas del mapa (x, y): las mismas en las dos estaciones,
         * más ancha que el mapa por los lados y hasta debajo de la plaza.
         */
        private val FAR_RANGE = floatArrayOf(
            -0.4f, 1.3f, -0.4f, 0.42f, -0.15f, 0.30f, 0.05f, 0.38f, 0.2f, 0.25f, 0.36f, 0.34f, 0.5f, 0.2f,
            0.64f, 0.31f, 0.78f, 0.19f, 0.92f, 0.30f, 1.1f, 0.22f, 1.4f, 0.36f, 1.4f, 1.3f,
        )

        /**
         * El borde de arriba del cartel ([left], [top], [w]×[h]) tras apartarlo del rectángulo
         * ([l], [t], [r], [b]): si lo pisaría, con [gap] de margen, justo debajo; si no, donde estaba.
         */
        fun below(top: Float, left: Float, w: Float, h: Float, l: Float, t: Float, r: Float, b: Float, gap: Float): Float =
            if (left + w > l && left < r && top < b + gap && top + h > t - gap) b + gap else top
        /** Grosor del paseo de la plaza (dp). */
        const val WALKWAY_DP = 7f
        /** El pie del remonte en la plaza también se toca: hasta este alto sobre la plaza (dp). */
        const val MAZE_TOUCH_ABOVE_DP = 15f
        const val TICKET_TOUCH_DP = 32f
        /** Radio de toque de edificios, remontes, pistas y cartel: 48 dp de lado, el mínimo de Material. */
        const val TOUCH_DP = 24f
        const val FLOAT_SECONDS = 0.9f
        /** Dónde van los saltos a lo largo de una pista de snowpark. */
        private val KICKERS = floatArrayOf(0.3f, 0.55f, 0.8f)
        /** Lado del cuadrado de cada punta de un remonte (dp). */
        const val STATION_DP = 6f
        /** Ancho de los caminos que bajan del final de las pistas al paseo (dp). */
        const val PATH_DP = 5f
        /** Edificios: radio de sus esquinas y lado del icono de los servicios y de la Taquilla (dp). */
        const val BUILDING_CORNER_DP = 4f
        const val SERVICE_ICON_DP = 12f
        const val TICKET_ICON_DP = 15f
        /** Al tocarla, la Taquilla crece esta parte un momento y vuelve a su tamaño. */
        const val TICKET_BOUNCE = 0.12f
        /**
         * Pinos, en partes de su alto: el tronco; el piso de abajo, de la base del tronco a su punta;
         * el de arriba, de su base (con su ancho, en partes del de abajo) a la punta del pino.
         */
        /**
         * Insignias «+k»: margen del texto; desde el centro de la punta, dónde empieza a un lado
         * (más [BADGE_GAP_DP]) y cuánto sube su borde de arriba (dp). El de abajo queda por encima
         * de los puntos de la cola.
         */
        const val BADGE_PAD_DP = 2.5f
        const val BADGE_GAP_DP = 1.5f
        const val BADGE_SIDE_DP = 13f
        const val BADGE_UP_DP = 14f
        /** Medio brazo de las torres de los remontes (dp). */
        const val TOWER_ARM_DP = 2.5f
        /** Grosor del poste y del brazo de las torres (dp). */
        const val TOWER_POST_DP = 1.7f
        const val TOWER_ARM_LINE_DP = 1.5f
        /** Ancho de la cinta transportadora (dp). */
        const val CONVEYOR_DP = 5.5f
        /** Grosor de la percha y del asiento de las sillas (dp). */
        const val CHAIR_HANGER_DP = 0.9f
        const val CHAIR_SEAT_LINE_DP = 1.3f
        /** Parte de la cabina del teleférico que lleva la franja roja, abajo. */
        const val TRAM_BAND = 0.4f
        /** Alto de las torres bajo el cable (dp): las del telesquí, bajas; las de cabinas, más altas. */
        const val TBAR_TOWER_DP = 5f
        const val CHAIR_TOWER_DP = 7f
        const val CABIN_TOWER_DP = 9f
        /** Cabezas que caben en la ventana de una cabina y en la del teleférico, y su radio (dp). */
        const val CABIN_HEADS = 3
        const val TRAM_HEADS = 4
        const val HEAD_DP = 0.85f
        /** Borde blanco de las pistas: media anchura, a cada lado del contorno de la cinta (dp). */
        const val CASING_DP = 1f
        /** Opacidad de la cinta de su color: deja ver un poco lo que hay debajo (lo que cruza). */
        const val SLOPE_ALPHA = 0.88f
        /** Medio ancho mínimo de una cinta (dp): en las puntas de las estrechas solo queda el borde. */
        private const val MIN_HALF_DP = 0.3f
        /** Brazo de control de un cuarto de círculo con una curva cúbica (por unidad de radio). */
        private const val ARC_K = 0.5523f
        /** Símbolo de la señal de salida (dp). */
        const val GLYPH_DP = 7f
        /** Símbolos por dificultad, en unidades del medio símbolo (centrados). */
        private val TRIANGLE = floatArrayOf(0f, -1.05f, 0.95f, 0.6f, -0.95f, 0.6f)
        private val DIAMOND = floatArrayOf(0f, -1.05f, 0.85f, 0f, 0f, 1.05f, -0.85f, 0f)
        private val STAR = FloatArray(20) { i ->
            val k = i / 2
            val r = if (k % 2 == 0) 1.1f else 0.47f
            val a = -Math.PI / 2 + k * Math.PI / 5
            (if (i % 2 == 0) r * cos(a) else r * sin(a)).toFloat()
        }
    }
}
