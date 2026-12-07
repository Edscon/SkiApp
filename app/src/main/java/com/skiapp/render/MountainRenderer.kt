package com.skiapp.render

import android.util.SparseArray
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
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

    private val selectHalo = Palette.Ink.copy(alpha = 0.16f)
    private val badgeBack = Palette.Snow.copy(alpha = 0.8f)
    private val fog = Palette.Sky.copy(alpha = 0.62f)
    private val fogClear = Palette.Sky.copy(alpha = 0f)
    /** Degradado del borde del velo, de alto fijo: se crea una vez y se dibuja desplazado. */
    private var fogBrush: Brush? = null

    private val path = Path()
    private val mountainPath = Path()
    private val glyph = Path()
    private val shape = Path()
    private val dashed = PathEffect.dashPathEffect(floatArrayOf(dp(5f), dp(4f)))
    private val dashedFine = PathEffect.dashPathEffect(floatArrayOf(dp(2.5f), dp(3.5f)))
    private val white = ColorFilter.tint(Color.White)
    private val tintReady = ColorFilter.tint(Palette.AccentText)
    private val tintLocked = ColorFilter.tint(Palette.Muted)
    /** Trazos ya creados, por grosor, discontinuidad y punta (sin cajas: no crea objetos al dibujar). */
    private val strokes = SparseArray<Stroke>()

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

    /** Aspecto de cada remonte y de la estación de cada nodo en este frame; rectángulo de trabajo. */
    private var liftVis = IntArray(0)
    private var nodeVis = IntArray(0)
    private val rect = FloatArray(4)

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
        drawRect(Palette.Sky)
        shapes(map.behind, cam)
        polygon(mountainPath, map.mountain, cam)
        drawPath(mountainPath, Palette.Snow)
        shapes(map.onMountain, cam)
        // Los pinos de la montaña van bajo el velo; los de la colina del primer plano, encima de ella.
        pines(map, geos, cam, inFront = false)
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
        pines(map, geos, cam, inFront = true)
        val wpd = density / cam.scale
        val plazaTop = cam.sy(map.plazaTop)
        drawRect(Palette.Plaza, Offset(0f, plazaTop), Size(size.width, size.height - plazaTop))
        drawLine(Palette.PlazaEdge, Offset(0f, plazaTop), Offset(size.width, plazaTop), dp(1f))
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
        nodeVisuals(s, geos)

        // --- Pistas ---
        val sel = ui.selection
        for (j in geos.slopes.indices) {
            val geo = geos.slopes[j]
            val slot = geo.slot
            val level = s.slopeLevel(slot.id)
            val visible = level > 0 || slot.zone <= s.zone + 1 || reveal > 0f
            if (!visible) continue
            if (level > 0) {
                // Una cinta del ancho por el que van los esquiadores, más estrecha en los extremos,
                // con un borde blanco fino que la separa de lo que cruza.
                val half = Layout.slopeHalfWidthDp(level)
                ribbonPath(geo, half, cam, wpd)
                if (sel is Selection.Slope && sel.id == slot.id) {
                    drawPath(path, selectHalo, style = stroke(dp(8f)))
                }
                if (sim.slopeSaturated[j]) {
                    val pulse = 0.18f + 0.22f * (0.5f + 0.5f * sin(time * 5f))
                    drawPath(path, Palette.Alert.copy(alpha = pulse), style = stroke(dp(7f)))
                }
                drawPath(path, Palette.Snow, style = stroke(dp(2f * CASING_DP)))
                drawPath(path, Palette.difficulty(slot.difficulty).copy(alpha = 0.88f))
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

        // --- Remontes ---
        for (i in geos.lifts.indices) {
            val geo = geos.lifts[i]
            val slot = geo.slot
            val level = s.liftLevel(slot.id)
            if (level <= 0 && slot.zone > s.zone + 1 && reveal <= 0f) continue
            // El cable arranca dentro de la estación del pueblo (o a ras de la plaza) o en el nodo.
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
            drawLift(i, geo, Lifts.typeDef(st, Lifts.typeIndex(slot, level)), b, tp, by, sim, cam)
        }

        // --- Estaciones y colas ---
        // Encima de los cables: las sillas y cabinas entran en ellas, y los que esperan dentro no se ven.
        for (i in geos.lifts.indices) {
            val geo = geos.lifts[i]
            val visual = liftVis[i]
            if (visual < 0 || geos.liftBottomNode[i] >= 0) continue
            maze(geo.bx, geo.slot.queueDir, plazaTop, cam)
            when {
                Layout.hides(visual) -> {
                    Layout.baseStationRect(geo.bx, visual, map.plazaTop, wpd, rect)
                    stationBuilding(cam, visual, door = true, cableY = cam.sy(Layout.cableBottomY(visual, map.plazaTop, wpd)))
                }
                visual == SkierSim.VISUAL_TBAR -> {
                    Layout.tbarBaseHut(geo.bx, sim.hutSide[i], map.plazaTop, wpd, rect)
                    hut(cam)
                }
                else -> conveyorEntrance(cam.sx(geo.bx), plazaTop)
            }
        }
        for (n in geos.nodes.indices) {
            val node = geos.nodes[n]
            val visual = nodeVis[n]
            when {
                visual < 0 -> continue
                Layout.hides(visual) -> {
                    Layout.nodeStationRect(node.x, node.y, visual, wpd, rect)
                    stationBuilding(cam, visual, door = false, cableY = cam.sy(node.y))
                }
                visual == SkierSim.VISUAL_TBAR -> {
                    Layout.tbarTopHut(node.x, node.y, wpd, rect)
                    hut(cam)
                    station(Offset(cam.sx(node.x), cam.sy(node.y)), Palette.Cable, hollow = false)
                }
                else -> station(Offset(cam.sx(node.x), cam.sy(node.y)), Palette.Cable, hollow = false)
            }
        }
        // Las señales de salida de las pistas, encima de remontes y estaciones para que ninguna cabina
        // las tape: la dificultad también se lee por la forma.
        for (j in geos.slopes.indices) {
            val geo = geos.slopes[j]
            if (s.slopeLevel(geo.slot.id) > 0) startSign(geo, cam, wpd)
        }
        // Las insignias «+k» (mejoras por encima del mejor tipo de remonte), discretas, al lado de la
        // estación de arriba. Van en una segunda pasada para que ninguna cabina vecina las tape.
        for (i in geos.lifts.indices) {
            val geo = geos.lifts[i]
            val level = s.liftLevel(geo.slot.id)
            if (level <= 0) continue
            val extra = Lifts.extra(st, Lifts.typeIndex(geo.slot, level))
            val top = geos.liftTopNode[i]
            if (extra > 0) badge(text, extra, geo, nodeVis[top], geos.badgeSide[top], cam)
        }

        // --- Edificios: casitas con tejado y el icono de lo que son en la fachada ---
        for (k in st.services.indices) {
            val def = st.services[k]
            if (s.serviceCount(def.id) <= 0) continue
            val c = serviceCenter(cam, map, def.id) ?: continue
            val selected = sel is Selection.Service && sel.id == def.id
            house(
                c, dp(Layout.BUILDING_W_DP), dp(Layout.BUILDING_H_DP), Palette.Building, Palette.HouseRoof,
                icons.services[def.id], selected,
            )
        }
        val tc = ticketCenter(cam, map)
        val sinceTap = time - ui.lastTapTime
        val bounce = if (sinceTap in 0f..0.22f) 1f + 0.12f * (1f - sinceTap / 0.22f) else 1f
        if (s.taps < 3) {
            // Pista para el primer toque: anillo que se expande.
            val p = (time * 0.9f) % 1f
            drawCircle(Palette.Accent.copy(alpha = 0.45f * (1f - p)), dp(16f) + dp(16f) * p, tc, style = stroke(dp(2f)))
        }
        house(
            tc, dp(Layout.TICKET_W_DP) * bounce, dp(Layout.TICKET_H_DP) * bounce, Palette.Accent, Palette.AccentText,
            icons.ticket, sel is Selection.TicketOffice,
        )

        // --- Esquiadores ---
        val r = dp(DOT_RADIUS_DP)
        for (d in 0 until SkierSim.N) {
            val st = sim.state[d]
            if (st == SkierSim.FREE) continue
            // Dentro de una estación o de una cabina cerrada no se ven; al aparecer o irse, con fundido.
            val a = sim.alpha[d].coerceIn(0f, 1f)
            if (a <= 0.01f) continue
            val w = sim.wait[d]
            var color = Palette.Ink
            var radius = r
            if (st == SkierSim.QUEUE || (st == SkierSim.LEAVE && sim.angry[d])) {
                if (w >= SkierSim.PATIENCE_RED || sim.angry[d]) {
                    color = Palette.Alert
                    radius = r * (1f + 0.3f * (0.5f + 0.5f * sin(time * 10f + d)))
                } else if (w >= SkierSim.PATIENCE_ORANGE) {
                    color = Palette.Accent
                }
            }
            drawCircle(color, radius, Offset(cam.sx(sim.x[d]), cam.sy(sim.y[d])), alpha = a)
        }

        // --- Rótulo de la zona siguiente ---
        zoneRectValid = false
        val label = ui.zoneLabel
        if (label != null && s.zone < st.lastZone) {
            val pos = map.zoneLabelPos(s.zone + 1)
            if (label != labelText) {
                labelText = label
                labelLayout = text.measure(label, labelStyle)
            }
            val lay = labelLayout!!
            val icon = dp(14f)
            val padH = dp(10f)
            val w = lay.size.width + icon + dp(6f) + padH * 2
            val h = max(lay.size.height.toFloat(), icon) + dp(10f)
            val cx = cam.sx(pos.x)
            val cy = cam.sy(pos.y)
            val left = cx - w / 2f
            val top = cy - h / 2f
            if (top + h > 0f && top < size.height) {
                // Si ya se puede pagar, el cartel invita a tocarlo: candado abierto y borde naranja.
                val ready = s.money >= st.zone(s.zone + 1).unlockCost
                val fill = if (ready) Palette.AccentSoft else Palette.Snow.copy(alpha = 0.92f)
                val edge = if (ready) Palette.Accent else Palette.Dashed
                drawRoundRect(fill, Offset(left, top), Size(w, h), CornerRadius(h / 2f))
                drawRoundRect(edge, Offset(left, top), Size(w, h), CornerRadius(h / 2f), style = stroke(dp(if (ready) 2f else 1f)))
                translate(left + padH, cy - icon / 2f) {
                    val painter = if (ready) icons.unlock else icons.lock
                    with(painter) { draw(Size(icon, icon), colorFilter = if (ready) tintReady else tintLocked) }
                }
                drawText(lay, topLeft = Offset(left + padH + icon + dp(6f), cy - lay.size.height / 2f))
                // El cartel mide menos de 48 dp de alto: la zona de toque se amplía, el dibujo no.
                val padX = max(0f, dp(2 * TOUCH_DP) - w) / 2f
                val padY = max(0f, dp(2 * TOUCH_DP) - h) / 2f
                zoneRect[0] = left - padX; zoneRect[1] = top - padY
                zoneRect[2] = left + w + padX; zoneRect[3] = top + h + padY
                zoneRectValid = true
            }
        }

        // --- Leyenda de la escala de puntos ---
        if (sim.scale > 1.0) {
            if (sim.scale != cachedLegendScale) {
                cachedLegendScale = sim.scale
                legendLayout = text.measure(ui.legend(sim.scale), legendStyle)
            }
            val lay = legendLayout!!
            val x0 = dp(14f)
            val y0 = dp(10f)
            drawRoundRect(
                Palette.Snow.copy(alpha = 0.85f), Offset(x0 - dp(6f), y0 - dp(3f)),
                Size(lay.size.width + dp(22f), lay.size.height + dp(6f)), CornerRadius(dp(8f)),
            )
            drawCircle(Palette.Ink, r, Offset(x0 + dp(2f), y0 + lay.size.height / 2f))
            drawText(lay, topLeft = Offset(x0 + dp(10f), y0))
        }

        // --- Destello de la llegada a una estación ---
        val flash = cam.flash
        if (flash > 0f) drawRect(Color.White, alpha = flash)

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
     * Un remonte con sus sillas o cabinas, una a una tal y como las lleva la simulación (así sus
     * pasajeros van siempre en ellas). [by] es la altura a la que arranca el cable abajo.
     */
    private fun DrawScope.drawLift(
        i: Int, geo: Geo.LiftGeo, type: LiftTypeDef, b: Offset, tp: Offset, by: Float, sim: SkierSim, cam: Camera,
    ) {
        val count = sim.chairCount[i]
        when (SkierSim.visualOf(type)) {
            SkierSim.VISUAL_CONVEYOR -> {
                // Cinta: banda ancha con marcas blancas que avanzan.
                drawLine(Palette.Conveyor, b, tp, dp(5f), StrokeCap.Round)
                val n = Offset(geo.nx, geo.ny) * dp(2f)
                for (k in 0 until count) {
                    val t = sim.chairT(i, k)
                    val c = Offset(cam.sx(geo.x(t)), cam.sy(by + (geo.ty - by) * t))
                    drawLine(Color.White, c - n, c + n, dp(1.2f))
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
                for (k in 0 until count) {
                    val t = sim.chairT(i, k)
                    val cx = cam.sx(geo.x(t))
                    val cy = cam.sy(by + (geo.ty - by) * t)
                    drawLine(Palette.Cable, Offset(cx, cy), Offset(cx, cy + hang), dp(1f))
                    drawLine(Palette.Cable, Offset(cx - half, cy + hang), Offset(cx + half, cy + hang), dp(1.8f), StrokeCap.Round)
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
                // Teleférico: doble cable y cabinas grandes, rojas, con su franja de ventanas.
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
                    drawRoundRect(Palette.Tram, tl, Size(w, h), corner)
                    windowBand(tl.x + dp(1.6f), tl.y + dp(2f), w - dp(3.2f), h * 0.4f, Palette.Snow, sim.chairLoad(i, k), TRAM_HEADS)
                    drawRoundRect(Palette.Cable, tl, Size(w, h), corner, style = stroke(dp(1.1f)))
                }
            }
        }
    }

    /**
     * Torres de un remonte (las reparte [Layout.towerAtDp]): postes bajo el cable con su brazo,
     * apartados de las estaciones. Van debajo del cable y de las sillas, que pasan por delante.
     */
    private fun DrawScope.towers(b: Offset, tp: Offset, heightDp: Float) {
        val len = (tp - b).getDistance()
        val lenDp = len / density
        val n = Layout.towerCount(lenDp)
        val h = dp(heightDp)
        val arm = dp(TOWER_ARM_DP)
        for (k in 0 until n) {
            val p = b + (tp - b) * (Layout.towerAtDp(k, n, lenDp) / lenDp)
            drawLine(Palette.Post, p, Offset(p.x, p.y + h), dp(1.4f))
            drawLine(Palette.Post, Offset(p.x - arm, p.y), Offset(p.x + arm, p.y), dp(1.2f), StrokeCap.Round)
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
            drawLine(Color.White, c - n, c + n, dp(2.6f), StrokeCap.Round)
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
        Fill.SNOW -> Palette.Snow
        Fill.SHADOW -> Palette.Shadow
        Fill.ICE -> Palette.Ice
        Fill.LAKE -> Palette.Lake
    }

    /**
     * Edificio de una estación en [rect] (unidades de mapa), todo dentro de él: tejado a dos aguas y,
     * según el tipo, la polea de la telesilla, donde da la vuelta el cable ([cableY], en pantalla), o
     * las ventanas de la telecabina y el teleférico (este, con una franja roja como sus cabinas). En
     * el pueblo, la entrada va abajo, mirando a la plaza: por ahí entra la cola; la de la telecabina
     * y el teleférico es más grande y tiene marquesina.
     */
    private fun DrawScope.stationBuilding(cam: Camera, visual: Int, door: Boolean, cableY: Float) {
        val l = cam.sx(rect[0])
        val t = cam.sy(rect[1])
        val r = cam.sx(rect[2])
        val b = cam.sy(rect[3])
        val cx = (l + r) / 2f
        val roof = dp(ROOF_DP)
        val eave = dp(1f)
        drawRect(Palette.Station, Offset(l + eave, t + roof), Size(r - l - 2f * eave, b - t - roof))
        shape.reset()
        shape.moveTo(l, t + roof)
        shape.lineTo(l + dp(3f), t)
        shape.lineTo(r - dp(3f), t)
        shape.lineTo(r, t + roof)
        shape.close()
        drawPath(shape, Palette.StationRoof)
        val big = visual >= SkierSim.VISUAL_CABIN
        if (visual == SkierSim.VISUAL_TRAM) {
            drawRect(Palette.Tram, Offset(l + eave, t + roof), Size(r - l - 2f * eave, dp(2f)))
        }
        if (big) {
            val ws = dp(3f)
            val wy = t + roof + dp(if (visual == SkierSim.VISUAL_TRAM) 3.5f else 2.5f)
            drawRect(Palette.Window, Offset(l + eave + dp(2f), wy), Size(ws, ws))
            drawRect(Palette.Window, Offset(r - eave - dp(2f) - ws, wy), Size(ws, ws))
        } else {
            drawCircle(Palette.Window, dp(WHEEL_DP), Offset(cx, cableY), style = stroke(dp(1.3f)))
            drawCircle(Palette.Window, dp(0.9f), Offset(cx, cableY))
        }
        if (door) {
            val dw = dp(if (big) 7f else DOOR_W_DP)
            val dh = dp(if (big) 6.5f else 3.4f)
            drawRect(Palette.Doorway, Offset(cx - dw / 2f, b - dh), Size(dw, dh))
            if (big) drawRect(Palette.StationRoof, Offset(cx - dw / 2f - dp(1.5f), b - dh - dp(1.5f)), Size(dw + dp(3f), dp(1.5f)))
        }
    }

    /** Caseta del telesquí ([rect], en unidades de mapa): tejado a dos aguas y una puerta. */
    private fun DrawScope.hut(cam: Camera) {
        val l = cam.sx(rect[0])
        val t = cam.sy(rect[1])
        val r = cam.sx(rect[2])
        val b = cam.sy(rect[3])
        val cx = (l + r) / 2f
        val roof = dp(3f)
        drawRect(Palette.Station, Offset(l + dp(0.8f), t + roof), Size(r - l - dp(1.6f), b - t - roof))
        shape.reset()
        shape.moveTo(l, t + roof)
        shape.lineTo(cx, t)
        shape.lineTo(r, t + roof)
        shape.close()
        drawPath(shape, Palette.StationRoof)
        drawRect(Palette.Doorway, Offset(cx - dp(1.25f), b - dp(3.2f)), Size(dp(2.5f), dp(3.2f)))
    }

    /**
     * Arranque de la cinta en la plaza (x e y en pantalla): una caseta baja con un arco de entrada
     * oscuro, de donde sale la alfombra. Encima del pasillo de la cola, un arco o un pórtico sueltos
     * parecían un candado o el asa de una maleta.
     */
    private fun DrawScope.conveyorEntrance(x: Float, plazaTop: Float) {
        val hw = dp(ARCH_HALF_DP)
        val h = dp(ARCH_H_DP)
        drawRect(Palette.Station, Offset(x - hw, plazaTop - h), Size(2f * hw, h))
        drawRoundRect(Palette.StationRoof, Offset(x - hw - dp(1f), plazaTop - h - dp(1.5f)), Size(2f * hw + dp(2f), dp(2.5f)), CornerRadius(dp(1f)))
        // El arco: medio círculo sobre un rectángulo, del ancho de la alfombra y algo más.
        val r = dp(ARCH_DOOR_DP / 2f)
        drawRect(Palette.Doorway, Offset(x - r, plazaTop - r), Size(2f * r, r))
        drawCircle(Palette.Doorway, r, Offset(x, plazaTop - r))
    }

    /**
     * Zigzag vallado de la cola de un remonte del pueblo, bajo su estación: tres carriles de ida y
     * vuelta con la entrada arriba (la puerta) y la salida al paseo abajo, por el lado de la cola.
     */
    private fun DrawScope.maze(bx: Float, dir: Int, plazaTop: Float, cam: Camera) {
        val x0 = cam.sx(bx)
        // El suelo del pasillo, del color del paseo al que sale: se lee como un camino.
        val half = dp(Layout.FENCE_HALF_DP)
        val top = plazaTop + dp(Layout.FENCE_TOP_DP)
        drawRect(Palette.Walkway, Offset(x0 - half, top), Size(2f * half, dp(Layout.FENCE_BOTTOM_DP - Layout.FENCE_TOP_DP)))
        val w = dp(1.3f)
        for (m in 0 until MAZE.size / 4) {
            val k = 4 * m
            drawLine(
                Palette.Fence,
                Offset(x0 + dir * dp(MAZE[k]), plazaTop + dp(MAZE[k + 1])),
                Offset(x0 + dir * dp(MAZE[k + 2]), plazaTop + dp(MAZE[k + 3])),
                w, StrokeCap.Round,
            )
        }
        // Los postes, en las puntas de cada valla.
        val post = dp(1.1f)
        for (m in 0 until MAZE.size / 2) {
            drawCircle(Palette.Post, post, Offset(x0 + dir * dp(MAZE[2 * m]), plazaTop + dp(MAZE[2 * m + 1])))
        }
    }

    /** Aspecto de cada remonte construido (-1 si no) y de la estación de cada nodo (el mayor que llega o sale). */
    private fun nodeVisuals(s: GameState, geos: Geo) {
        if (liftVis.size != geos.lifts.size) liftVis = IntArray(geos.lifts.size)
        if (nodeVis.size != geos.nodes.size) nodeVis = IntArray(geos.nodes.size)
        nodeVis.fill(-1)
        for (i in geos.lifts.indices) {
            val g = geos.lifts[i]
            val level = s.liftLevel(g.slot.id)
            if (level <= 0) {
                liftVis[i] = -1
                continue
            }
            val v = SkierSim.visualOf(Lifts.typeDef(s.station, Lifts.typeIndex(g.slot, level)))
            liftVis[i] = v
            val top = geos.liftTopNode[i]
            nodeVis[top] = max(nodeVis[top], v)
            val bottom = geos.liftBottomNode[i]
            if (bottom >= 0) nodeVis[bottom] = max(nodeVis[bottom], v)
        }
    }

    /** Donde arranca el cable del remonte construido [i] (unidades de mapa). */
    private fun cableBottomY(i: Int, geos: Geo, map: MountainMap, wpd: Float): Float =
        if (geos.liftBottomNode[i] >= 0) geos.lifts[i].by else Layout.cableBottomY(liftVis[i], map.plazaTop, wpd)

    private fun DrawScope.station(c: Offset, color: Color, hollow: Boolean) {
        val s = dp(STATION_DP)
        if (hollow) {
            drawRoundRect(color, Offset(c.x - s / 2, c.y - s / 2), Size(s, s), CornerRadius(dp(1.5f)), style = stroke(dp(1.2f)))
        } else {
            drawRoundRect(color, Offset(c.x - s / 2, c.y - s / 2), Size(s, s), CornerRadius(dp(1.5f)))
        }
    }

    /**
     * Casita plana, toda dentro de su rectángulo ([w] × [h] centrado en [c]): tejado a dos aguas que
     * sobresale por los lados y, en la fachada, el icono en blanco de lo que es.
     */
    private fun DrawScope.house(c: Offset, w: Float, h: Float, wall: Color, roof: Color, icon: Painter?, selected: Boolean) {
        val l = c.x - w / 2f
        val t = c.y - h / 2f
        if (selected) {
            drawRoundRect(selectHalo, Offset(l - dp(4f), t - dp(4f)), Size(w + dp(8f), h + dp(8f)), CornerRadius(dp(7f)))
        }
        val roofH = h * HOUSE_ROOF
        val eave = w * HOUSE_EAVE
        val wallH = h - roofH
        drawRect(wall, Offset(l + eave, t + roofH), Size(w - 2f * eave, wallH))
        shape.reset()
        shape.moveTo(l, t + roofH)
        shape.lineTo(c.x, t)
        shape.lineTo(l + w, t + roofH)
        shape.close()
        drawPath(shape, roof)
        if (icon != null) {
            val size = wallH - dp(1f)
            translate(c.x - size / 2f, t + roofH + (wallH - size) / 2f) {
                with(icon) { draw(Size(size, size), colorFilter = white) }
            }
        }
    }

    /**
     * Pinos del mapa ([inFront]: los de la colina del primer plano o los demás): dos pisos de copa
     * y un tronco corto, con el pie en su punto. Todas las copas van en un solo trazado.
     */
    private fun DrawScope.pines(map: MountainMap, geos: Geo, cam: Camera, inFront: Boolean) {
        val pines = map.pines
        if (pines.isEmpty()) return
        shape.reset()
        var any = false
        for (k in pines.indices) {
            if (geos.pineInFront[k] != inFront) continue
            any = true
            val p = pines[k]
            val x = cam.sx(p.x)
            val y = cam.sy(p.y)
            val sc = Layout.pineScale(k)
            val hw = dp(Layout.PINE_W_DP / 2f) * sc
            val h = dp(Layout.PINE_H_DP) * sc
            val trunk = h * PINE_TRUNK
            drawRect(Palette.Trunk, Offset(x - dp(0.7f) * sc, y - trunk - dp(0.5f)), Size(dp(1.4f) * sc, trunk + dp(0.5f)))
            shape.moveTo(x - hw, y - trunk)
            shape.lineTo(x + hw, y - trunk)
            shape.lineTo(x, y - h * PINE_LOW_TOP)
            shape.close()
            shape.moveTo(x - hw * PINE_UP_W, y - h * PINE_UP_BASE)
            shape.lineTo(x + hw * PINE_UP_W, y - h * PINE_UP_BASE)
            shape.lineTo(x, y - h)
            shape.close()
        }
        if (any) drawPath(shape, Palette.Pine)
    }

    /**
     * Insignia «+k» de un remonte: texto pequeño y gris sobre una pastilla blanca suave, arriba a un
     * lado de su estación de arriba ([side]; al otro si en ese no cabe en la pantalla).
     */
    private fun DrawScope.badge(text: TextMeasurer, extra: Int, geo: Geo.LiftGeo, visual: Int, side: Int, cam: Camera) {
        val lay = badgeLayouts.get(extra) ?: text.measure("+$extra", badgeStyle).also { badgeLayouts.put(extra, it) }
        val w = lay.size.width + 2f * dp(BADGE_PAD_DP)
        val h = lay.size.height.toFloat()
        // Junto al edificio de la estación (o al cuadrado del nodo), alineada con su tejado.
        val half = dp(max(Layout.stationHalfW(visual), STATION_DP / 2f))
        val up = dp(max(Layout.stationH(visual), STATION_DP) / 2f)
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
     * Contorno de una pista construida: los dos bordes de la cinta (el ancho de los esquiadores, que
     * se estrecha en los extremos) y dos puntas redondas. Un solo contorno, así que se rellena de una
     * vez y su borde se traza alrededor.
     */
    private fun ribbonPath(geo: Geo.SlopeGeo, halfDp: Float, cam: Camera, wpd: Float) {
        val n = Geo.RIBBON_SAMPLES
        val lenDp = geo.length / wpd
        path.reset()
        for (k in 0..n) {
            val h = dp(halfDp * Layout.slopeTaper(k * lenDp / n, lenDp))
            val x = cam.sx(geo.px[k]) + geo.pnx[k] * h
            val y = cam.sy(geo.py[k]) + geo.pny[k] * h
            if (k == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        val endR = dp(halfDp * Layout.TAPER_MIN)
        roundEnd(cam.sx(geo.px[n]), cam.sy(geo.py[n]), geo.pny[n], -geo.pnx[n], geo.pnx[n], geo.pny[n], endR)
        for (k in n downTo 0) {
            val h = dp(halfDp * Layout.slopeTaper(k * lenDp / n, lenDp))
            path.lineTo(cam.sx(geo.px[k]) - geo.pnx[k] * h, cam.sy(geo.py[k]) - geo.pny[k] * h)
        }
        roundEnd(cam.sx(geo.px[0]), cam.sy(geo.py[0]), -geo.pny[0], geo.pnx[0], -geo.pnx[0], -geo.pny[0], endR)
        path.close()
    }

    /**
     * Media vuelta de radio [r] alrededor de (cx, cy): de c + n·r a c − n·r pasando por c + u·r, con
     * dos cuartos de círculo.
     */
    private fun roundEnd(cx: Float, cy: Float, ux: Float, uy: Float, nx: Float, ny: Float, r: Float) {
        val k = ARC_K * r
        val mx = cx + ux * r
        val my = cy + uy * r
        path.cubicTo(cx + nx * r + ux * k, cy + ny * r + uy * k, mx + nx * k, my + ny * k, mx, my)
        path.cubicTo(mx - nx * k, my - ny * k, cx - nx * r + ux * k, cy - ny * r + uy * k, cx - nx * r, cy - ny * r)
    }

    /**
     * Señal de salida de una pista, sobre la pista pasada la estación de arriba (y lo bastante lejos
     * para que no la tapen los remontes de esa estación): un disco blanco con el símbolo de su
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

    /** Centro de la Taquilla en pantalla: en la fila de edificios de la plaza. */
    fun ticketCenter(cam: Camera, map: MountainMap): Offset =
        Offset(cam.sx(map.ticketOffice.x), cam.sy(map.plazaTop) + dp(Layout.ROW_DP))

    /** Centro del edificio de un servicio en pantalla (en la plaza, en su fila), o null si no tiene sitio. */
    fun serviceCenter(cam: Camera, map: MountainMap, id: String): Offset? {
        val spot = map.serviceSpots[id] ?: return null
        val y = if (spot.y > map.plazaTop) cam.sy(map.plazaTop) + dp(Layout.ROW_DP) else cam.sy(spot.y)
        return Offset(cam.sx(spot.x), y)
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
            val c = serviceCenter(cam, map, def.id) ?: continue
            val d = dist(px, py, c.x, c.y)
            if (d < bestD) {
                bestD = d
                best = Selection.Service(def.id)
            }
        }
        if (best != null) return best
        // Un remonte se toca en su línea, en su estación del pueblo o en el zigzag de su cola.
        val plazaTop = cam.sy(map.plazaTop)
        for ((i, geo) in geos.lifts.withIndex()) {
            val slot = geo.slot
            val level = s.liftLevel(slot.id)
            if (slot.zone > s.zone && level <= 0) continue
            var d = segDist(px, py, cam.sx(geo.bx), cam.sy(geo.by), cam.sx(geo.tx), cam.sy(geo.ty))
            if (level > 0 && geos.liftBottomNode[i] < 0) {
                val hx = dp(Layout.FENCE_HALF_DP)
                val inMaze = px in cam.sx(geo.bx) - hx..cam.sx(geo.bx) + hx &&
                    py in plazaTop - dp(MAZE_TOUCH_ABOVE_DP)..plazaTop + dp(Layout.FENCE_BOTTOM_DP)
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
        /** Grosor del paseo de la plaza y ancho de la puerta de las estaciones (dp). */
        const val WALKWAY_DP = 7f
        const val DOOR_W_DP = 5f
        /** La estación del pueblo también se toca: hasta este alto sobre la plaza (dp). */
        const val MAZE_TOUCH_ABOVE_DP = 15f
        /**
         * Vallas del zigzag (dp desde la puerta; x hacia el lado de la cola): arriba con la entrada,
         * los lados, abajo con la salida al paseo y los dos separadores entre carriles.
         */
        private val MAZE = floatArrayOf(
            -12.5f, 1f, -3f, 1f,
            3f, 1f, 12.5f, 1f,
            -12.5f, 1f, -12.5f, 17.5f,
            12.5f, 1f, 12.5f, 17.5f,
            -12.5f, 17.5f, 7f, 17.5f,
            -12.5f, 6.5f, 6.5f, 6.5f,
            -6.5f, 12f, 12.5f, 12f,
        )
        const val TICKET_TOUCH_DP = 32f
        /** Radio de toque de edificios, remontes, pistas y cartel: 48 dp de lado, el mínimo de Material. */
        const val TOUCH_DP = 24f
        const val FLOAT_SECONDS = 0.9f
        /** Dónde van los saltos a lo largo de una pista de snowpark. */
        private val KICKERS = floatArrayOf(0.3f, 0.55f, 0.8f)
        /** Tejado de las estaciones y radio de la polea de la telesilla (dp). */
        const val ROOF_DP = 4f
        const val WHEEL_DP = 2.4f
        /** Caseta de la cinta: medio ancho, alto y ancho de su arco de entrada (dp). */
        const val ARCH_HALF_DP = 6.5f
        const val ARCH_H_DP = 8f
        const val ARCH_DOOR_DP = 7f
        /** Lado del cuadrado de una estación sin edificio (la de la cinta) o aún sin construir (dp). */
        const val STATION_DP = 6f
        /** Ancho de los caminos que bajan del final de las pistas al paseo (dp). */
        const val PATH_DP = 5f
        /** Casitas: alto del tejado (parte del alto) y alero a cada lado (parte del ancho). */
        const val HOUSE_ROOF = 0.28f
        const val HOUSE_EAVE = 0.1f
        /**
         * Pinos, en partes de su alto: el tronco; el piso de abajo, de la base del tronco a su punta;
         * el de arriba, de su base (con su ancho, en partes del de abajo) a la punta del pino.
         */
        private const val PINE_TRUNK = 0.15f
        private const val PINE_LOW_TOP = 0.68f
        private const val PINE_UP_BASE = 0.45f
        private const val PINE_UP_W = 0.75f
        /** Insignias «+k»: margen del texto y separación de la estación (dp). */
        const val BADGE_PAD_DP = 2.5f
        const val BADGE_GAP_DP = 1.5f
        /** Medio brazo de las torres de los remontes (dp). */
        const val TOWER_ARM_DP = 2.5f
        /** Alto de las torres bajo el cable (dp): las del telesquí, bajas; las de cabinas, más altas. */
        const val TBAR_TOWER_DP = 5f
        const val CHAIR_TOWER_DP = 7f
        const val CABIN_TOWER_DP = 9f
        /** Cabezas que caben en la ventana de una cabina y en la del teleférico, y su radio (dp). */
        const val CABIN_HEADS = 3
        const val TRAM_HEADS = 4
        const val HEAD_DP = 0.85f
        /** Borde blanco de las pistas, por fuera de la cinta (dp). */
        const val CASING_DP = 1f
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
