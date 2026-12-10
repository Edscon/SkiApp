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
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.skiapp.data.Difficulty
import com.skiapp.data.LiftTypeDef
import com.skiapp.data.MountainMap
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
     * El chip de cuello de botella, en px del lienzo, con su zona de toque (vacío si no está). La
     * leyenda y el cartel de la zona no lo pisan (con letra grande en una pantalla estrecha no caben
     * arriba: bajan), y las insignias «+k» se apartan de lo que se ve de él.
     */
    var avoid: Rect = Rect.Zero
    /** Momento (tiempo de la simulación) del último toque en la Taquilla, para el rebote. */
    var lastTapTime = -10f
    /**
     * Lo que crece o encoge el lienzo al plegar o desplegar el panel de compras (px). Con eso, el fondo
     * pinta una vez la montaña de los dos altos y no repinta nada mientras el panel se mueve.
     */
    var room = 0f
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

    /** El fondo pintado: el cielo, las montañas, los pinos, el velo y la plaza. */
    private val backdrop = Backdrop(density)

    private val path = Path()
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
    /** La sombra que proyectan los edificios y el lado en sombra de las cabinas: lavanda, no gris. */
    private val buildingShadow = Palette.CastShadow.copy(alpha = 0.3f)
    private val cabinShadow = Palette.CastShadow.copy(alpha = CABIN_SHADE_ALPHA)
    /**
     * La sombra de las pistas, sin antialias: el borde de dentro queda bajo el borde blanco de la
     * pista y el de fuera es un lavanda suave sobre la nieve, así que no se nota, y en la CPU cuesta
     * bastante menos.
     */
    private val slopeShadow = Paint().apply {
        color = Palette.CastShadow.copy(alpha = SLOPE_SHADOW_ALPHA)
        isAntiAlias = false
    }
    /** El contorno del «+5 €», en blanco cálido: se lee sobre la nieve, la plaza, las pistas y la luz dorada. */
    private val floaterOutline = Stroke(dp(FLOATER_OUTLINE_DP), join = StrokeJoin.Round)
    /**
     * La luz cálida de las ventanas en la nieve de alrededor, y la de la Taquilla, más grande y dorada.
     * Centradas en (0, 0): se dibujan trasladadas, así no se crea un degradado en cada frame.
     */
    private val serviceGlow = Brush.radialGradient(
        0f to Palette.Window.copy(alpha = 0.65f), 0.55f to Palette.Window.copy(alpha = 0.3f), 1f to Palette.Window.copy(alpha = 0f),
        center = Offset.Zero, radius = dp(SERVICE_GLOW_DP),
    )
    private val ticketGlow = Brush.radialGradient(
        0f to Palette.Rim.copy(alpha = 0.8f), 0.55f to Palette.Rim.copy(alpha = 0.38f), 1f to Palette.Rim.copy(alpha = 0f),
        center = Offset.Zero, radius = dp(TICKET_GLOW_DP),
    )
    private val legendBack = Palette.Snow.copy(alpha = 0.85f)

    /** La leyenda de la escala de puntos en este frame: si sale, dónde (px) y su texto. */
    private var legendShown = false
    private val legendRect = FloatArray(4)
    private var legendX = 0f
    private var legendY = 0f
    /** El cartel de la zona siguiente tal y como se dibuja (px), sin la zona de toque. */
    private val zoneDrawn = FloatArray(4)
    /** El aviso de cuello de botella en este frame: si está y dónde se ve (px), sin la zona de toque. */
    private var noticeShown = false
    private val noticeRect = FloatArray(4)
    /** Las insignias «+k» tal y como se dibujaron (px), de cuatro en cuatro, y cuántas. */
    private var badgeDrawn = FloatArray(0)
    private var badgeCount = 0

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
        // El cielo, las montañas con su luz, los pinos, el velo de las zonas cerradas (en la llegada a
        // una estación se levanta un momento para enseñarla entera), la plaza y el paseo: por él se
        // anda de la Taquilla a las colas y del final de las pistas a los remontes.
        flashes.update(s, geos, time)
        backdrop.draw(this, map, geos, cam, s.zone, ui.room)
        val reveal = cam.reveal
        val wpd = density / cam.scale
        val plazaTop = cam.sy(map.plazaTop)
        val walk = plazaTop + dp(Layout.WALK_DP)
        // Los caminos que bajan al paseo desde el final de cada pista (la cinta tapa su arranque).
        for (j in geos.slopes.indices) {
            val geo = geos.slopes[j]
            if (geos.slopeToNode[j] >= 0 || s.slopeLevel(geo.slot.id) <= 0) continue
            val end = Geo.RIBBON_SAMPLES
            val x = cam.sx(geo.px[end])
            drawLine(Palette.Walkway, Offset(x, cam.sy(geo.py[end])), Offset(x, walk), dp(PATH_DP))
        }
        liftVisuals(s, geos)
        // La luz de las ventanas de los edificios en la nieve, debajo de todo lo demás.
        for (k in st.services.indices) {
            val def = st.services[k]
            if (s.serviceCount(def.id) <= 0) continue
            val c = serviceCenter(cam, map, def.id)
            if (!c.isUnspecified) translate(c.x, c.y) { drawCircle(serviceGlow, dp(SERVICE_GLOW_DP), Offset.Zero) }
        }
        val tc = ticketCenter(cam, map)
        translate(tc.x, tc.y) { drawCircle(ticketGlow, dp(TICKET_GLOW_DP), Offset.Zero) }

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
        // cuadrado de arriba. Van en una segunda pasada para que ninguna cabina vecina las tape, y
        // después de colocar la leyenda de los puntos, el aviso de cuello de botella y el cartel de
        // la zona, para que no queden debajo de ninguno de los tres.
        placeLegend(sim, ui, text)
        placeNotice(ui)
        placeZoneLabel(s, cam, ui, text)
        if (badgeDrawn.size < 4 * geos.lifts.size) badgeDrawn = FloatArray(4 * geos.lifts.size)
        badgeCount = 0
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
                c, dp(Layout.BUILDING_W_DP), dp(Layout.BUILDING_H_DP), Palette.Building, Palette.BuildingTop,
                Palette.BuildingShade, icons.services[def.id], dp(SERVICE_ICON_DP), selected,
            )
        }
        val sinceTap = time - ui.lastTapTime
        val bounce = if (sinceTap in 0f..0.22f) 1f + TICKET_BOUNCE * (1f - sinceTap / 0.22f) else 1f
        if (s.taps < 3) {
            // Pista para el primer toque: anillo que se expande.
            val p = (time * 0.9f) % 1f
            drawCircle(Palette.Taquilla.copy(alpha = 0.85f * (1f - p)), dp(16f) + dp(16f) * p, tc, style = stroke(dp(2.5f)))
        }
        building(
            tc, dp(Layout.TICKET_W_DP) * bounce, dp(Layout.TICKET_H_DP) * bounce, Palette.Taquilla, Palette.TaquillaTop,
            Palette.TaquillaShade, icons.ticket, dp(TICKET_ICON_DP) * bounce, sel is Selection.TicketOffice, inkIcon,
        )

        // --- Esquiadores ---
        drawSkiers(sim, cam, time)

        // --- Rótulo de la zona siguiente y leyenda de la escala de puntos ---
        // Los dos ya están colocados (antes de las insignias): se dibujan encima de todo, como antes.
        drawZoneLabel(s, icons)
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
            val at = Offset(f.x - lay.size.width / 2f, f.y - lay.size.height - dp(14f) - rise)
            val fade = 1f - p * p
            drawText(lay, Palette.Snow, at, fade, drawStyle = floaterOutline)
            drawText(lay, Palette.AccentText, at, fade, drawStyle = Fill)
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
                // Su sombra en la nieve, abajo a la derecha: la pista queda marcada en la ladera.
                translate(dp(SLOPE_SHADOW_DX_DP), dp(SLOPE_SHADOW_DY_DP)) {
                    drawContext.canvas.drawPath(casingRibbons[j], slopeShadow)
                }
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
     * El aviso de cuello de botella tal y como se ve: [SceneUi.avoid] es su zona de toque, 48 dp de
     * alto, y la pastilla que se ve mide 32 ([NOTICE_TOUCH_PAD_DP] menos por arriba y por abajo).
     */
    private fun placeNotice(ui: SceneUi) {
        val a = ui.avoid
        noticeShown = !a.isEmpty
        if (!noticeShown) return
        noticeRect[0] = a.left
        noticeRect[1] = a.top + dp(NOTICE_TOUCH_PAD_DP)
        noticeRect[2] = a.right
        noticeRect[3] = a.bottom - dp(NOTICE_TOUCH_PAD_DP)
    }

    /**
     * Coloca el cartel de la zona siguiente, sin dibujarlo: en su sitio de la montaña, pero nunca
     * cortado por arriba ni debajo del aviso de cuello de botella o de la leyenda: si los pisaría,
     * baja justo debajo ([below]). Se toca donde se dibuja.
     */
    private fun DrawScope.placeZoneLabel(s: GameState, cam: Camera, ui: SceneUi, text: TextMeasurer) {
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
        val w = lay.size.width + dp(LABEL_ICON_DP) + dp(LABEL_ICON_GAP_DP) + dp(LABEL_PAD_DP) * 2
        val h = max(lay.size.height.toFloat(), dp(LABEL_ICON_DP)) + dp(10f)
        val left = cam.sx(pos.x) - w / 2f
        val gap = dp(LABEL_GAP_DP)
        var top = max(cam.sy(pos.y) - h / 2f, dp(LABEL_MARGIN_DP))
        val a = ui.avoid
        if (!a.isEmpty) top = below(top, left, w, h, a.left, a.top, a.right, a.bottom, gap)
        if (legendShown) top = below(top, left, w, h, legendRect[0], legendRect[1], legendRect[2], legendRect[3], gap)
        if (top >= size.height) return
        zoneDrawn[0] = left; zoneDrawn[1] = top
        zoneDrawn[2] = left + w; zoneDrawn[3] = top + h
        // El cartel mide menos de 48 dp de alto: la zona de toque se amplía, el dibujo no.
        val padX = max(0f, dp(2 * TOUCH_DP) - w) / 2f
        val padY = max(0f, dp(2 * TOUCH_DP) - h) / 2f
        zoneRect[0] = left - padX; zoneRect[1] = top - padY
        zoneRect[2] = left + w + padX; zoneRect[3] = top + h + padY
        zoneRectValid = true
    }

    /** Dibuja el cartel de la zona siguiente donde lo dejó [placeZoneLabel], si sale. */
    private fun DrawScope.drawZoneLabel(s: GameState, icons: SceneIcons) {
        if (!zoneRectValid) return
        val lay = labelLayout!!
        val left = zoneDrawn[0]
        val top = zoneDrawn[1]
        val w = zoneDrawn[2] - left
        val h = zoneDrawn[3] - top
        val icon = dp(LABEL_ICON_DP)
        val padH = dp(LABEL_PAD_DP)
        val cy = top + h / 2f
        // Si ya se puede pagar, el cartel invita a tocarlo: dorado como la Taquilla (en la montaña,
        // el dorado es lo que se toca) y con el candado abierto.
        val ready = s.money >= s.station.zone(s.zone + 1).unlockCost
        val fill = if (ready) Palette.Taquilla else Palette.Snow.copy(alpha = 0.92f)
        val edge = if (ready) Palette.Snow else Palette.Dashed
        drawRoundRect(fill, Offset(left, top), Size(w, h), CornerRadius(h / 2f))
        drawRoundRect(edge, Offset(left, top), Size(w, h), CornerRadius(h / 2f), style = stroke(dp(if (ready) 2f else 1f)))
        translate(left + padH, cy - icon / 2f) {
            val painter = if (ready) icons.unlock else icons.lock
            with(painter) { draw(Size(icon, icon), colorFilter = if (ready) tintReady else tintLocked) }
        }
        drawText(lay, topLeft = Offset(left + padH + icon + dp(LABEL_ICON_GAP_DP), cy - lay.size.height / 2f))
    }

    /** El cartel de la zona siguiente tal y como se dibujó en el último frame (px), o null. Para los tests. */
    fun zoneLabelBounds(): Rect? =
        if (zoneRectValid) Rect(zoneDrawn[0], zoneDrawn[1], zoneDrawn[2], zoneDrawn[3]) else null

    /** Si algo de [w] px de ancho que empieza en [x] cabe a lo ancho del lienzo. */
    private fun DrawScope.fits(x: Float, w: Float) = x >= 0f && x + w <= size.width

    /** Si el rectángulo [r] (izquierda, arriba, derecha, abajo) pisa el de [w]×[h] que empieza en ([x], [y]) (px). */
    private fun hits(r: FloatArray, x: Float, y: Float, w: Float, h: Float) =
        x < r[2] && x + w > r[0] && y < r[3] && y + h > r[1]

    /**
     * Qué tapa este rectángulo (px) de lo que ya está colocado en este frame: la leyenda de los
     * puntos, el aviso de cuello de botella o el cartel de la zona (su rectángulo); o null si nada.
     */
    private fun coverOf(x: Float, y: Float, w: Float, h: Float): FloatArray? = when {
        legendShown && hits(legendRect, x, y, w, h) -> legendRect
        noticeShown && hits(noticeRect, x, y, w, h) -> noticeRect
        zoneRectValid && hits(zoneDrawn, x, y, w, h) -> zoneDrawn
        else -> null
    }

    /** Si una insignia de [w]×[h] px cabe en ([x], [y]): a lo ancho del lienzo y sin nada encima. */
    private fun DrawScope.free(x: Float, y: Float, w: Float, h: Float) = fits(x, w) && coverOf(x, y, w, h) == null

    /** La x de una insignia con el borde de arriba en [y]: en su lado si cabe, si no en el otro; NaN si en ninguno. */
    private fun DrawScope.sideFor(mine: Float, other: Float, y: Float, w: Float, h: Float) = when {
        free(mine, y, w, h) -> mine
        free(other, y, w, h) -> other
        else -> Float.NaN
    }

    /** La leyenda de la escala de puntos en el último frame (px), o null si no salió. Para los tests. */
    fun legendBounds(): Rect? =
        if (legendShown) Rect(legendRect[0], legendRect[1], legendRect[2], legendRect[3]) else null

    /** Las insignias «+k» tal y como se dibujaron en el último frame (px). Para los tests. */
    fun badgeBounds(): List<Rect> = List(badgeCount) {
        val k = 4 * it
        Rect(badgeDrawn[k], badgeDrawn[k + 1], badgeDrawn[k + 2], badgeDrawn[k + 3])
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
                glint(b, tp, dp(0.6f))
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
                glint(b, tp, dp(0.8f + 0.05f * seats))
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
                glint(b, tp, dp(1.1f))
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
                    cabinShade(tl, w, h)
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
                glint(b, tp, dp(2.1f))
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
                    cabinShade(tl, w, h)
                    drawRoundRect(Palette.Cable, tl, Size(w, h), corner, style = stroke(dp(1.1f)))
                }
            }
        }
    }

    /**
     * El lado en sombra de una cabina (el de la derecha; el sol está arriba a la izquierda): un velo
     * lavanda sobre todo lo que tiene. Medio dp por dentro: sus esquinas las tapa el borde.
     */
    private fun DrawScope.cabinShade(tl: Offset, w: Float, h: Float) {
        val inset = dp(0.5f)
        drawRect(cabinShadow, Offset(tl.x + w * CABIN_LIT, tl.y + inset), Size(w * (1f - CABIN_LIT) - inset, h - 2f * inset))
    }

    /**
     * El brillo del cable del lado del sol: un tramo fino y claro de su primer tercio a la mitad, a
     * [off] del cable hacia el sol (arriba a la izquierda).
     */
    private fun DrawScope.glint(b: Offset, tp: Offset, off: Float) {
        val dx = tp.x - b.x
        val dy = tp.y - b.y
        val len = sqrt(dx * dx + dy * dy)
        if (len < 1f) return
        var nx = -dy / len
        var ny = dx / len
        if (nx * Backdrop.LIGHT_X + ny * Backdrop.LIGHT_Y < 0f) {
            nx = -nx
            ny = -ny
        }
        val ox = nx * off
        val oy = ny * off
        drawLine(
            Palette.CableLight, Offset(b.x + dx * GLINT_FROM + ox, b.y + dy * GLINT_FROM + oy),
            Offset(b.x + dx * GLINT_TO + ox, b.y + dy * GLINT_TO + oy), dp(GLINT_DP), StrokeCap.Round,
        )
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
     * Edificio, todo dentro de su rectángulo ([w] × [h] centrado en [c]) menos su sombra: un bloque
     * redondeado de su color, con el lado de la derecha en sombra ([shade]) y el borde de la
     * izquierda al sol ([top]), nieve en el tejado y el icono de lo que es ([tint]: blanco cálido o,
     * en la Taquilla, tinta), de [iconSize] de lado. El sol está arriba a la izquierda.
     */
    private fun DrawScope.building(
        c: Offset, w: Float, h: Float, color: Color, top: Color, shade: Color, icon: Painter?, iconSize: Float,
        selected: Boolean, tint: ColorFilter = white,
    ) {
        val l = c.x - w / 2f
        val t = c.y - h / 2f
        val snow = dp(ROOF_SNOW_DP)
        val over = dp(ROOF_OVER_DP)
        // Las paredes, bajo la nieve que sobresale un poco por los lados.
        val bl = l + over
        val bt = t + snow / 2f
        val bw = w - 2f * over
        val bh = h - snow / 2f
        val corner = CornerRadius(dp(BUILDING_CORNER_DP))
        // Su sombra en la nieve, abajo a la derecha.
        drawRoundRect(buildingShadow, Offset(bl + dp(SHADOW_DX_DP), bt + dp(SHADOW_DY_DP)), Size(bw, bh), corner)
        if (selected) {
            drawRoundRect(selectHalo, Offset(l - dp(4f), t - dp(4f)), Size(w + dp(8f), h + dp(8f)), CornerRadius(dp(7f)))
        }
        drawRoundRect(shade, Offset(bl, bt), Size(bw, bh), corner)
        drawRoundRect(color, Offset(bl, bt), Size(bw * BUILDING_LIT, bh), corner)
        val edge = bl + dp(1.1f)
        drawLine(top, Offset(edge, bt + snow), Offset(edge, bt + bh - corner.y), dp(1.2f), StrokeCap.Round)
        // La nieve del tejado: blanca al sol y lavanda del lado de la sombra.
        val roof = CornerRadius(snow / 2f)
        drawRoundRect(Palette.PineSnowShade, Offset(l, t), Size(w, snow), roof)
        drawRoundRect(Palette.Snow, Offset(l, t), Size(w * BUILDING_LIT, snow), roof)
        if (icon != null) {
            // En medio de lo que se ve de la pared, bajo la nieve.
            translate(c.x - iconSize / 2f, c.y + snow / 2f - iconSize / 2f) {
                with(icon) { draw(Size(iconSize, iconSize), colorFilter = tint) }
            }
        }
    }

    /**
     * Insignia «+k» de un remonte: texto pequeño y gris sobre una pastilla blanca suave, a un lado de
     * su punta de arriba ([side]) y por encima de ella: algo apartada del cuadrado, para no tapar los
     * cables y las pistas que salen de él, y sobre la fila de la cola que sale del nodo. Se aparta de
     * la leyenda de los puntos, del aviso de cuello de botella y del cartel de la zona: si en su lado
     * no cabe en la pantalla o la tapa uno de ellos, va al otro. Si la leyenda la tapa en los dos
     * lados, va justo a su derecha; si es el aviso o el cartel, justo encima o debajo de él, lo que
     * quede más cerca de su sitio.
     */
    private fun DrawScope.badge(text: TextMeasurer, extra: Int, geo: Geo.LiftGeo, side: Int, cam: Camera) {
        val lay = badgeLayouts.get(extra) ?: text.measure("+$extra", badgeStyle).also { badgeLayouts.put(extra, it) }
        val w = lay.size.width + 2f * dp(BADGE_PAD_DP)
        val h = lay.size.height.toFloat()
        val half = dp(BADGE_SIDE_DP)
        val gap = dp(BADGE_GAP_DP)
        val cx = cam.sx(geo.tx)
        val top = cam.sy(geo.ty) - dp(BADGE_UP_DP)
        val right = cx + half + gap
        val left = cx - half - gap - w
        val mine = if (side > 0) right else left
        val other = if (side > 0) left else right
        var y = top
        var x = sideFor(mine, other, top, w, h)
        // Si la leyenda (arriba a la izquierda) la tapa en los dos lados, va justo a su derecha, a la
        // misma altura: debajo de la leyenda suele estar el cartel de la zona, que también baja por ella.
        val pastLegend = legendRect[2] + gap
        if (x.isNaN() && legendShown && hits(legendRect, right, top, w, h) && free(pastLegend, top, w, h)) {
            x = pastLegend
        }
        // Si en un lado la tapa el aviso (arriba a la derecha) o el cartel, justo encima o justo
        // debajo de él, lo que quede más cerca de su sitio; encima, como mucho hasta el borde.
        if (x.isNaN()) {
            val c = coverOf(mine, top, w, h).takeIf { it !== legendRect }
                ?: coverOf(other, top, w, h).takeIf { it !== legendRect }
            if (c != null) {
                val above = max(0f, c[1] - gap - h)
                val below = c[3] + gap
                y = if (top - above <= below - top) above else below
                x = sideFor(mine, other, y, w, h)
            }
        }
        if (x.isNaN()) {
            y = top
            x = if (fits(mine, w)) mine else other
        }
        drawRoundRect(badgeBack, Offset(x, y), Size(w, h), CornerRadius(h / 2f))
        drawText(lay, topLeft = Offset(x + dp(BADGE_PAD_DP), y))
        val k = 4 * badgeCount++
        badgeDrawn[k] = x; badgeDrawn[k + 1] = y
        badgeDrawn[k + 2] = x + w; badgeDrawn[k + 3] = y + h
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
        const val DOT_RADIUS_DP = 2.25f
        /** Aro blanco alrededor de cada punto (dp): se ven sobre cualquier fondo. */
        const val DOT_RING_DP = 0.8f
        /** El cartel de la zona: margen con el borde de arriba y hueco con el aviso y la leyenda (dp). */
        const val LABEL_MARGIN_DP = 6f
        const val LABEL_GAP_DP = 6f
        /** El cartel de la zona: lado del candado, hueco hasta el texto y margen a los lados (dp). */
        const val LABEL_ICON_DP = 14f
        const val LABEL_ICON_GAP_DP = 6f
        const val LABEL_PAD_DP = 10f
        /**
         * El aviso de cuello de botella es una pastilla de 32 dp de alto en una zona de toque de 48
         * ([SceneUi.avoid]): lo que sobra por arriba y por abajo (dp).
         */
        const val NOTICE_TOUCH_PAD_DP = 8f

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
        /**
         * Edificios: el alto de la nieve del tejado, cuánto sobresale por los lados, la parte del
         * ancho que da al sol y dónde cae su sombra, a la derecha y abajo (dp).
         */
        const val ROOF_SNOW_DP = 2.6f
        const val ROOF_OVER_DP = 1f
        const val BUILDING_LIT = 0.78f
        const val SHADOW_DX_DP = 1.2f
        const val SHADOW_DY_DP = 1.8f
        /** El radio de la luz de las ventanas de un servicio en la nieve y el de la Taquilla (dp). */
        const val SERVICE_GLOW_DP = 18f
        const val TICKET_GLOW_DP = 28f
        /** Cabinas: la parte del ancho que da al sol y lo opaco del velo lavanda del otro lado. */
        const val CABIN_LIT = 0.74f
        const val CABIN_SHADE_ALPHA = 0.26f
        /** El brillo de los cables: de dónde a dónde va (partes del cable, desde abajo) y su grosor (dp). */
        const val GLINT_FROM = 0.3f
        const val GLINT_TO = 0.6f
        const val GLINT_DP = 0.7f
        const val SERVICE_ICON_DP = 12f
        const val TICKET_ICON_DP = 15f
        /** Al tocarla, la Taquilla crece esta parte un momento y vuelve a su tamaño. */
        const val TICKET_BOUNCE = 0.12f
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
        /** La sombra de las pistas en la nieve: lo opaca que es y dónde cae, a la derecha y abajo (dp). */
        const val SLOPE_SHADOW_ALPHA = 0.2f
        const val SLOPE_SHADOW_DX_DP = 0.8f
        const val SLOPE_SHADOW_DY_DP = 1.3f
        /** El contorno del «+5 €» (dp). */
        const val FLOATER_OUTLINE_DP = 3f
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
