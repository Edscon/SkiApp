package com.skiapp.render

import com.skiapp.data.StationDef
import com.skiapp.data.Stations
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Cómo se ven los remontes, en cualquier estación y con cualquier zoom: dos sillas o cabinas
 * seguidas no se pisan, las torres quedan fuera de la plaza y de los cuadrados de las puntas, y la
 * insignia «+k» no tapa cables, señales ni colas. La cinta y las sillas se ven sobre la nieve, y los
 * pasajeros sobre la silla.
 */
class LiftLookTest {

    /** Pantallas de móvil en vertical (dp): la más estrecha y una grande. */
    private val screens = listOf(360f to 640f, 411f to 860f)
    private val rect = FloatArray(4)

    @Test
    fun `la cinta y las sillas se ven y los pasajeros se distinguen de la silla`() {
        // La cinta transportadora va por la nieve y por la plaza, con marcas blancas que avanzan.
        for ((name, back) in listOf("la nieve" to Palette.SnowLit, "la plaza" to Palette.Plaza)) {
            val c = contrast(Palette.Conveyor, back)
            assertTrue("cinta sobre $name a ${"%.2f".format(c)}:1", c >= 2.5f)
        }
        val marks = contrast(Palette.Snow, Palette.Conveyor)
        assertTrue("marcas sobre la cinta a ${"%.2f".format(marks)}:1", marks >= 2.5f)
        // Las sillas, más claras que el cable, se ven sobre la nieve y dejan ver a sus pasajeros.
        val chair = contrast(Palette.Chair, Palette.SnowLit)
        assertTrue("silla sobre la nieve a ${"%.2f".format(chair)}:1", chair >= 3f)
        val riders = contrast(Palette.Ink, Palette.Chair)
        assertTrue("pasajeros sobre la silla a ${"%.2f".format(riders)}:1", riders >= 3f)
        // En las cabinas, también en la ventana del lado en sombra (con su velo lavanda encima).
        val shaded = over(Palette.Window, Palette.CastShadow, MountainRenderer.CABIN_SHADE_ALPHA)
        val inShade = contrast(Palette.Ink, shaded)
        assertTrue("pasajeros en la ventana en sombra a ${"%.2f".format(inShade)}:1", inShade >= 4.5f)
        // Y el lado en sombra se nota: el blanco de la cabina, algo más oscuro.
        val side = contrast(Palette.Snow, over(Palette.Snow, Palette.CastShadow, MountainRenderer.CABIN_SHADE_ALPHA))
        assertTrue("el lado en sombra de la cabina a ${"%.2f".format(side)}:1 del blanco", side >= 1.3f)
    }

    @Test
    fun `dos sillas o cabinas seguidas no se pisan`() {
        // Con la separación mínima del cable, quedan apartadas en horizontal o en vertical, sea cual
        // sea su inclinación. La silla más ancha es la de 6 plazas, con sus pasajeros sentados.
        val dot = 2f * MountainRenderer.DOT_RADIUS_DP
        val looks = listOf(
            Triple(SkierSim.VISUAL_CHAIR, 6 * SkierSim.CHAIR_SEAT_DP + dot, dot),
            Triple(SkierSim.VISUAL_CABIN, SkierSim.CABIN_W_DP, SkierSim.CABIN_H_DP),
            Triple(SkierSim.VISUAL_TRAM, SkierSim.TRAM_W_DP, SkierSim.TRAM_H_DP),
        )
        val fails = ArrayList<String>()
        for (st in Stations.all) for (lift in Geo.of(st.map).lifts) {
            val can = visuals(st, lift)
            for ((visual, w, h) in looks) {
                if (visual !in can) continue
                val s = SkierSim.minSpacingDp(visual)
                if (s * abs(lift.dx) < w && s * abs(lift.dy) < h) fails += "${st.id}: ${lift.slot.id} (aspecto $visual)"
            }
        }
        assertTrue("Se pisan: " + fails.joinToString(), fails.isEmpty())
    }

    @Test
    fun `las torres quedan fuera de la plaza y de los cuadrados de las puntas`() {
        val fails = ArrayList<String>()
        for (st in Stations.all) {
            val map = st.map
            val geos = Geo.of(map)
            for (zone in 1..st.lastZone) for ((w, h) in screens) {
                val cam = Camera(map, zone).apply { fit(w, h) }
                val wpd = 1f / cam.scale
                val where = "${st.id}, zona $zone, $w×$h dp"
                for ((i, lift) in geos.lifts.withIndex()) for (visual in visuals(st, lift)) {
                    if (visual == SkierSim.VISUAL_CONVEYOR) continue
                    // En el pueblo el cable arranca en su pie: más alto cuanto más cuelga lo que lleva.
                    val by = if (geos.liftBottomNode[i] < 0) Layout.cableBottomY(visual, map.plazaTop, wpd) else lift.by
                    val lenDp = hypot(lift.tx - lift.bx, lift.ty - by) / wpd
                    val n = Layout.towerCount(lenDp)
                    for (k in 0 until n) {
                        val f = Layout.towerAtDp(k, n, lenDp) / lenDp
                        val x = lift.bx + (lift.tx - lift.bx) * f
                        val top = by + (lift.ty - by) * f
                        val foot = top + MountainRenderer.CABIN_TOWER_DP * wpd
                        val arm = MountainRenderer.TOWER_ARM_DP * wpd
                        val tower = "$where: torre ${k + 1} de ${lift.slot.id}"
                        if (foot >= map.plazaTop) fails += "$tower en la plaza"
                        // Los cuadrados del pueblo, en el pie de su cable (el suyo, con su tipo; los
                        // demás, con el que más lo sube), y los de los nodos.
                        val half = MountainRenderer.STATION_DP / 2f * wpd
                        for ((j, other) in geos.lifts.withIndex()) {
                            if (geos.liftBottomNode[j] >= 0) continue
                            val raise = if (j == i) Layout.footDp(visual) else visuals(st, other).maxOf { Layout.footDp(it) }
                            rect[0] = other.bx - half
                            rect[1] = map.plazaTop - raise * wpd - half
                            rect[2] = other.bx + half
                            rect[3] = map.plazaTop + half
                            if (hits(x, top, foot, arm)) fails += "$tower en el pie de ${other.slot.id}"
                        }
                        for (node in geos.nodes) {
                            rect[0] = node.x - half
                            rect[1] = node.y - half
                            rect[2] = node.x + half
                            rect[3] = node.y + half
                            if (hits(x, top, foot, arm)) fails += "$tower en el cuadrado de ${node.id}"
                        }
                    }
                }
            }
        }
        assertTrue(fails.distinct().joinToString("\n"), fails.isEmpty())
    }

    @Test
    fun `la insignia de mejoras no tapa cables, senales ni colas`() {
        // La «+k» sale cuando el remonte ya tiene el mejor tipo de su estación: va al lado de su
        // punta de arriba que elige Geo.badgeSide (la más ancha que puede haber, «+99»).
        val fails = ArrayList<String>()
        for (st in Stations.all) {
            val map = st.map
            val geos = Geo.of(map)
            val half = MountainRenderer.BADGE_SIDE_DP + MountainRenderer.BADGE_GAP_DP
            val up = MountainRenderer.BADGE_UP_DP
            for (zone in 1..st.lastZone) for ((w, h) in screens) {
                val cam = Camera(map, zone).apply { fit(w, h) }
                val wpd = 1f / cam.scale
                for (n in geos.nodes.indices) {
                    if (geos.liftTopNode.none { it == n }) continue
                    val node = geos.nodes[n]
                    val side = geos.badgeSide[n]
                    val near = node.x + side * half * wpd
                    val far = node.x + side * (half + BADGE_W_DP) * wpd
                    rect[0] = minOf(near, far)
                    rect[2] = maxOf(near, far)
                    rect[1] = node.y - up * wpd
                    rect[3] = rect[1] + BADGE_H_DP * wpd
                    val where = "${st.id}, zona $zone, $w×$h dp: la insignia de ${node.id}"
                    for (lift in geos.lifts) {
                        val k = (lift.length / wpd).toInt() + 1
                        val hit = (0..k).any { i -> inRect(lift.x(i / k.toFloat()), lift.y(i / k.toFloat()), CABLE_DP * wpd) }
                        if (hit) fails += "$where tapa el cable de ${lift.slot.id}"
                    }
                    // Ni la fila de la cola de los remontes que salen del nodo, a su altura.
                    for ((i, lift) in geos.lifts.withIndex()) {
                        if (geos.liftBottomNode[i] != n) continue
                        val k = DotRules.NODE_LINE_DP.toInt()
                        val dot = MountainRenderer.DOT_RADIUS_DP * wpd
                        val hit = (0..k).any { s -> inRect(node.x + lift.slot.queueDir * s * wpd, node.y, dot) }
                        if (hit) fails += "$where tapa la cola de ${lift.slot.id}"
                    }
                    // Que roce la salida de una pista no estorba: la pastilla deja leer el número.
                    for (g in geos.slopes) {
                        val t = g.tAt(Layout.signAtDp(g.length / wpd) * wpd)
                        if (inRect(g.x(t), g.y(t), Layout.SIGN_DP / 2f * wpd)) fails += "$where tapa la señal de ${g.slot.id}"
                    }
                }
            }
        }
        assertTrue(fails.distinct().joinToString("\n"), fails.isEmpty())
    }

    /** Si un círculo de radio [r] en (x, y) toca el rectángulo de trabajo. */
    private fun inRect(x: Float, y: Float, r: Float): Boolean =
        x + r > rect[0] && x - r < rect[2] && y + r > rect[1] && y - r < rect[3]

    /** Los aspectos que puede tener un remonte, de su tipo mínimo al máximo de su estación. */
    private fun visuals(st: StationDef, lift: Geo.LiftGeo): Set<Int> =
        (lift.slot.minType..st.maxLiftType).map { SkierSim.visualOf(st.liftTypes[it]) }.toSet()

    private companion object {
        /** La insignia «+k» más ancha («+99») y su alto (dp). */
        const val BADGE_W_DP = 20f
        const val BADGE_H_DP = 11f
        /** Medio grueso del cable más grueso (el doble del teleférico, dp). */
        const val CABLE_DP = 2.1f
    }

    /** Si una torre (poste de [top] a [foot] en x, con su brazo) toca el rectángulo de trabajo. */
    private fun hits(x: Float, top: Float, foot: Float, arm: Float): Boolean =
        x + arm > rect[0] && x - arm < rect[2] && foot > rect[1] && top < rect[3]
}
