package com.skiapp.render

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
import com.skiapp.data.Balance
import com.skiapp.data.MountainMap
import com.skiapp.data.P
import com.skiapp.engine.Economy
import com.skiapp.engine.GameState
import com.skiapp.engine.Lifts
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

/** Iconos vectoriales de los edificios. */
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
 * Dibuja la estación en un Canvas. Estilo plano: colores lisos y formas simples. Reutiliza
 * paths y trazos para no crear objetos en cada frame.
 */
class MountainRenderer(private val density: Float) {
    private fun dp(v: Float) = v * density

    private val selectHalo = Palette.Ink.copy(alpha = 0.16f)
    private val fog = Palette.Sky.copy(alpha = 0.62f)
    private val fogClear = Palette.Sky.copy(alpha = 0f)
    private var fogBrush: Brush? = null
    private var fogBrushBottom = Float.NaN

    private val path = Path()
    private val mountainPath = Path()
    private val dashed = PathEffect.dashPathEffect(floatArrayOf(dp(5f), dp(4f)))
    private val dashedFine = PathEffect.dashPathEffect(floatArrayOf(dp(2.5f), dp(3.5f)))
    private val white = ColorFilter.tint(Color.White)
    private val strokes = HashMap<Int, Stroke>()

    private val labelStyle = TextStyle(fontSize = 12.sp, color = Palette.Ink, fontWeight = FontWeight.Medium)
    private val legendStyle = TextStyle(fontSize = 11.sp, color = Palette.Muted)
    private val badgeStyle = TextStyle(fontSize = 9.sp, color = Palette.Cable, fontWeight = FontWeight.Bold)

    /** Último rectángulo del rótulo de zona, para el toque (izq, arriba, der, abajo). */
    private val zoneRect = FloatArray(4)
    private var zoneRectValid = false

    private var cachedLegendScale = -1.0
    private var cachedLegend = ""

    private fun stroke(widthPx: Float, dash: Int = 0, round: Boolean = true): Stroke {
        val key = (widthPx * 4f).toInt() * 8 + dash * 2 + if (round) 1 else 0
        return strokes.getOrPut(key) {
            Stroke(
                width = widthPx,
                cap = if (round) StrokeCap.Round else StrokeCap.Butt,
                pathEffect = when (dash) {
                    1 -> dashed
                    2 -> dashedFine
                    else -> null
                },
            )
        }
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
        cam.fit(size.width, size.height)
        val time = sim.time

        // --- Fondo ---
        drawRect(Palette.Sky)
        for (poly in MountainMap.backgroundMountains) {
            polygon(path, poly, cam)
            drawPath(path, Palette.BackMountain)
        }
        polygon(mountainPath, MountainMap.mainMountain, cam)
        drawPath(mountainPath, Palette.Snow)
        polygon(path, MountainMap.mainShadow, cam)
        drawPath(path, Palette.Shadow)
        // Velo sobre la parte de montaña que aún no está abierta.
        val fogY = MountainMap.fogLimitY(s.zone)
        if (fogY > 0f) {
            val bottom = cam.sy(fogY)
            val band = dp(FOG_BAND_DP)
            clipPath(mountainPath) {
                val solid = (bottom - band).coerceIn(0f, size.height)
                if (solid > 0f) drawRect(fog, Offset.Zero, Size(size.width, solid))
                if (bottom - band < size.height && bottom > 0f) {
                    if (bottom != fogBrushBottom) {
                        fogBrushBottom = bottom
                        fogBrush = Brush.verticalGradient(listOf(fog, fogClear), startY = bottom - band, endY = bottom)
                    }
                    drawRect(fogBrush!!, Offset(0f, bottom - band), Size(size.width, band))
                }
            }
        }
        polygon(path, MountainMap.hill, cam)
        drawPath(path, Palette.Snow)
        polygon(path, MountainMap.hillShadow, cam)
        drawPath(path, Palette.Shadow)
        val plazaTop = cam.sy(MountainMap.PLAZA_TOP)
        drawRect(Palette.Plaza, Offset(0f, plazaTop), Size(size.width, size.height - plazaTop))
        drawLine(Palette.PlazaEdge, Offset(0f, plazaTop), Offset(size.width, plazaTop), dp(1f))

        // --- Pistas ---
        val sel = ui.selection
        for ((j, geo) in Geo.slopes.withIndex()) {
            val slot = geo.slot
            val level = s.slopeLevel(slot.id)
            val visible = level > 0 || slot.zone <= s.zone + 1
            if (!visible) continue
            slopePath(geo, cam)
            when {
                level > 0 -> {
                    val w = dp(SkierSim.slopeWidthDp(level))
                    if (sel is Selection.Slope && sel.id == slot.id) {
                        drawPath(path, selectHalo, style = stroke(w + dp(8f)))
                    }
                    if (sim.slopeSaturated[j]) {
                        val pulse = 0.18f + 0.22f * (0.5f + 0.5f * sin(time * 5f))
                        drawPath(path, Palette.Alert.copy(alpha = pulse), style = stroke(w + dp(7f)))
                    }
                    drawPath(path, Palette.difficulty(slot.difficulty).copy(alpha = 0.88f), style = stroke(w))
                }
                slot.zone <= s.zone -> {
                    if (sel is Selection.Slope && sel.id == slot.id) {
                        drawPath(path, selectHalo, style = stroke(dp(9f)))
                    }
                    drawPath(path, Palette.Dashed, style = stroke(dp(2f), dash = 1))
                }
                else -> drawPath(path, Palette.DashedFaint, style = stroke(dp(1.5f), dash = 2))
            }
        }

        // --- Remontes ---
        for ((i, geo) in Geo.lifts.withIndex()) {
            val slot = geo.slot
            val level = s.liftLevel(slot.id)
            if (level <= 0 && slot.zone > s.zone + 1) continue
            val b = Offset(cam.sx(geo.bx), cam.sy(geo.by))
            val tp = Offset(cam.sx(geo.tx), cam.sy(geo.ty))
            val selected = sel is Selection.Lift && sel.id == slot.id
            if (selected) drawLine(selectHalo, b, tp, dp(9f), StrokeCap.Round)
            if (level <= 0) {
                val faint = slot.zone > s.zone
                drawLine(
                    if (faint) Palette.DashedFaint else Palette.Dashed, b, tp,
                    dp(if (faint) 1.2f else 1.6f), pathEffect = if (faint) dashedFine else dashed,
                )
                if (!faint) {
                    station(b, Palette.Dashed, hollow = true)
                    station(tp, Palette.Dashed, hollow = true)
                }
                continue
            }
            val typeIndex = Lifts.typeIndex(slot, level)
            drawLift(i, geo, typeIndex, b, tp, sim, cam)
            station(b, Palette.Cable, hollow = false)
            station(tp, Palette.Cable, hollow = false)
        }
        // Las insignias «+k» van en una segunda pasada para que ninguna cabina vecina las tape.
        for (geo in Geo.lifts) {
            val level = s.liftLevel(geo.slot.id)
            if (level <= 0) continue
            val extra = Lifts.extra(Lifts.typeIndex(geo.slot, level))
            if (extra <= 0) continue
            val tp = Offset(cam.sx(geo.tx), cam.sy(geo.ty))
            val lay = text.measure("+$extra", badgeStyle)
            val pad = dp(3f)
            val topLeft = Offset(tp.x + dp(6f), tp.y - lay.size.height - dp(2f))
            drawRoundRect(
                Palette.Snow.copy(alpha = 0.9f), topLeft - Offset(pad, 0f),
                Size(lay.size.width + pad * 2, lay.size.height.toFloat()), CornerRadius(dp(4f)),
            )
            drawText(lay, topLeft = topLeft)
        }

        // --- Edificios ---
        for (def in Balance.services) {
            if (s.serviceCount(def.id) <= 0) continue
            val spot = MountainMap.serviceSpots[def.id] ?: continue
            val c = Offset(cam.sx(spot.x), cam.sy(spot.y))
            val selected = sel is Selection.Service && sel.id == def.id
            building(c, dp(18f), dp(14f), Palette.Building, icons.services[def.id], dp(11f), selected)
        }
        val tc = ticketCenter(cam)
        val sinceTap = time - ui.lastTapTime
        val bounce = if (sinceTap in 0f..0.22f) 1f + 0.18f * (1f - sinceTap / 0.22f) else 1f
        if (s.taps < 3) {
            // Pista para el primer toque: anillo que se expande.
            val p = (time * 0.9f) % 1f
            drawCircle(Palette.Accent.copy(alpha = 0.45f * (1f - p)), dp(16f) + dp(16f) * p, tc, style = stroke(dp(2f)))
        }
        building(
            tc, dp(26f) * bounce, dp(20f) * bounce, Palette.Accent, icons.ticket, dp(15f) * bounce,
            sel is Selection.TicketOffice,
        )

        // --- Esquiadores ---
        val r = dp(DOT_RADIUS_DP)
        for (d in 0 until SkierSim.N) {
            val st = sim.state[d]
            if (st == SkierSim.FREE) continue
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
            val a = if (st == SkierSim.LEAVE) sim.alpha[d].coerceIn(0f, 1f) else 1f
            drawCircle(color.copy(alpha = a), radius, Offset(cam.sx(sim.x[d]), cam.sy(sim.y[d])))
        }

        // --- Rótulo de la zona siguiente ---
        zoneRectValid = false
        val label = ui.zoneLabel
        if (label != null && s.zone < Balance.zones.size) {
            val pos = MountainMap.zoneLabelPos(s.zone + 1)
            val lay = text.measure(label, labelStyle)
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
                val ready = s.money >= Balance.zone(s.zone + 1).unlockCost
                val fill = if (ready) Palette.AccentSoft else Palette.Snow.copy(alpha = 0.92f)
                val edge = if (ready) Palette.Accent else Palette.Dashed
                drawRoundRect(fill, Offset(left, top), Size(w, h), CornerRadius(h / 2f))
                drawRoundRect(edge, Offset(left, top), Size(w, h), CornerRadius(h / 2f), style = stroke(dp(if (ready) 2f else 1f)))
                translate(left + padH, cy - icon / 2f) {
                    val painter = if (ready) icons.unlock else icons.lock
                    val tint = if (ready) Palette.AccentText else Palette.Muted
                    with(painter) { draw(Size(icon, icon), colorFilter = ColorFilter.tint(tint)) }
                }
                drawText(lay, topLeft = Offset(left + padH + icon + dp(6f), cy - lay.size.height / 2f))
                zoneRect[0] = left; zoneRect[1] = top; zoneRect[2] = left + w; zoneRect[3] = top + h
                zoneRectValid = true
            }
        }

        // --- Leyenda de la escala de puntos ---
        if (sim.scale > 1.0) {
            if (sim.scale != cachedLegendScale) {
                cachedLegendScale = sim.scale
                cachedLegend = ui.legend(sim.scale)
            }
            val lay = text.measure(cachedLegend, legendStyle)
            val x0 = dp(14f)
            val y0 = dp(10f)
            drawRoundRect(
                Palette.Snow.copy(alpha = 0.85f), Offset(x0 - dp(6f), y0 - dp(3f)),
                Size(lay.size.width + dp(22f), lay.size.height + dp(6f)), CornerRadius(dp(8f)),
            )
            drawCircle(Palette.Ink, r, Offset(x0 + dp(2f), y0 + lay.size.height / 2f))
            drawText(lay, topLeft = Offset(x0 + dp(10f), y0))
        }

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

    private fun DrawScope.drawLift(i: Int, geo: Geo.LiftGeo, typeIndex: Int, b: Offset, tp: Offset, sim: SkierSim, cam: Camera) {
        val spacing = sim.chairSpacing[i]
        val phase = sim.chairPhase[i]
        when (SkierSim.liftVisual(typeIndex)) {
            SkierSim.VISUAL_CONVEYOR -> {
                // Cinta: banda ancha con marcas blancas que avanzan.
                drawLine(Palette.Conveyor, b, tp, dp(5f), StrokeCap.Round)
                val n = Offset(geo.nx, geo.ny) * dp(2f)
                forEachChair(spacing, phase) { t ->
                    val c = Offset(cam.sx(geo.x(t)), cam.sy(geo.y(t)))
                    drawLine(Color.White, c - n, c + n, dp(1.2f))
                }
            }
            SkierSim.VISUAL_TBAR -> {
                // Telesquí: cable fino con perchas en T colgando.
                drawLine(Palette.Cable, b, tp, dp(1.2f))
                val hang = dp(SkierSim.TBAR_HANG_DP)
                val half = dp(1.8f)
                forEachChair(spacing, phase) { t ->
                    val cx = cam.sx(geo.x(t))
                    val cy = cam.sy(geo.y(t))
                    drawLine(Palette.Cable, Offset(cx, cy), Offset(cx, cy + hang), dp(1f))
                    drawLine(Palette.Cable, Offset(cx - half, cy + hang), Offset(cx + half, cy + hang), dp(1.4f), StrokeCap.Round)
                }
            }
            SkierSim.VISUAL_CHAIR -> {
                // Telesillas: sillas colgadas, tan anchas como sus plazas (2, 4 o 6).
                val seats = Lifts.typeDef(typeIndex).seats
                drawLine(Palette.Cable, b, tp, dp(1.6f + 0.1f * seats))
                val hang = dp(SkierSim.CHAIR_HANG_DP)
                val half = dp(seats * SkierSim.CHAIR_SEAT_DP / 2f + 0.8f)
                forEachChair(spacing, phase) { t ->
                    val cx = cam.sx(geo.x(t))
                    val cy = cam.sy(geo.y(t))
                    drawLine(Palette.Cable, Offset(cx, cy), Offset(cx, cy + hang), dp(1f))
                    drawLine(Palette.Cable, Offset(cx - half, cy + hang), Offset(cx + half, cy + hang), dp(1.8f), StrokeCap.Round)
                }
            }
            else -> {
                // Telecabina: cabinas redondeadas colgadas (los pasajeros van dentro).
                drawLine(Palette.Cable, b, tp, dp(2.4f))
                val hang = dp(SkierSim.CABIN_HANG_DP)
                val w = dp(SkierSim.CABIN_W_DP)
                val h = dp(SkierSim.CABIN_H_DP)
                val corner = CornerRadius(dp(2.5f))
                forEachChair(spacing, phase) { t ->
                    val cx = cam.sx(geo.x(t))
                    val cy = cam.sy(geo.y(t))
                    drawLine(Palette.Cable, Offset(cx, cy), Offset(cx, cy + hang), dp(1f))
                    val tl = Offset(cx - w / 2f, cy + hang)
                    drawRoundRect(Palette.Snow, tl, Size(w, h), corner)
                    drawRoundRect(Palette.Cable, tl, Size(w, h), corner, style = stroke(dp(1.3f)))
                }
            }
        }
    }

    private inline fun forEachChair(spacing: Float, phase: Float, block: (Float) -> Unit) {
        if (spacing <= 0f) return
        var t = phase
        var n = 0
        while (t <= 1f && n < 80) {
            block(t)
            t += spacing
            n++
        }
    }

    private fun DrawScope.station(c: Offset, color: Color, hollow: Boolean) {
        val s = dp(6f)
        if (hollow) {
            drawRoundRect(color, Offset(c.x - s / 2, c.y - s / 2), Size(s, s), CornerRadius(dp(1.5f)), style = stroke(dp(1.2f)))
        } else {
            drawRoundRect(color, Offset(c.x - s / 2, c.y - s / 2), Size(s, s), CornerRadius(dp(1.5f)))
        }
    }

    private fun DrawScope.building(c: Offset, w: Float, h: Float, color: Color, icon: Painter?, iconSize: Float, selected: Boolean) {
        if (selected) {
            drawRoundRect(
                selectHalo, Offset(c.x - w / 2 - dp(4f), c.y - h / 2 - dp(4f)),
                Size(w + dp(8f), h + dp(8f)), CornerRadius(dp(7f)),
            )
        }
        drawRoundRect(color, Offset(c.x - w / 2, c.y - h / 2), Size(w, h), CornerRadius(dp(4f)))
        if (icon != null) {
            translate(c.x - iconSize / 2, c.y - iconSize / 2) {
                with(icon) { draw(Size(iconSize, iconSize), colorFilter = white) }
            }
        }
    }

    private fun polygon(p: Path, pts: List<P>, cam: Camera) {
        p.reset()
        for ((k, pt) in pts.withIndex()) {
            val x = cam.sx(pt.x)
            val y = cam.sy(pt.y)
            if (k == 0) p.moveTo(x, y) else p.lineTo(x, y)
        }
        p.close()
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

    fun ticketCenter(cam: Camera): Offset =
        Offset(cam.sx(MountainMap.ticketOffice.x), cam.sy(MountainMap.ticketOffice.y))

    /** ¿Qué hay bajo el dedo? (coordenadas de pantalla). */
    fun hitTest(px: Float, py: Float, cam: Camera, s: GameState): Selection? {
        val tc = ticketCenter(cam)
        if (dist(px, py, tc.x, tc.y) <= dp(TICKET_TOUCH_DP)) return Selection.TicketOffice
        if (zoneRectValid && px in zoneRect[0]..zoneRect[2] && py in zoneRect[1]..zoneRect[3]) {
            return Selection.Zone(s.zone + 1)
        }
        for (def in Balance.services) {
            if (s.serviceCount(def.id) <= 0) continue
            val spot = MountainMap.serviceSpots[def.id] ?: continue
            if (dist(px, py, cam.sx(spot.x), cam.sy(spot.y)) <= dp(18f)) return Selection.Service(def.id)
        }
        var best: Selection? = null
        var bestD = dp(16f)
        for (geo in Geo.lifts) {
            val slot = geo.slot
            if (slot.zone > s.zone && s.liftLevel(slot.id) <= 0) continue
            val d = segDist(px, py, cam.sx(geo.bx), cam.sy(geo.by), cam.sx(geo.tx), cam.sy(geo.ty))
            if (d < bestD) {
                bestD = d
                best = Selection.Lift(slot.id)
            }
        }
        for (geo in Geo.slopes) {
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
        const val TICKET_TOUCH_DP = 32f
        const val FLOAT_SECONDS = 0.9f
    }
}
