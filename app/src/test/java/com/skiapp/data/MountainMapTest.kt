package com.skiapp.data

import com.skiapp.data.MountainMap.Companion.BASE
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Los mapas son datos: estas comprobaciones valen para cualquier estación, así que una estación nueva
 * se valida sola al añadirla a [Stations.all].
 */
class MountainMapTest {

    @Test
    fun `cada mapa es coherente`() {
        for (st in Stations.all) {
            val map = st.map
            val name = "estación ${st.id}"
            assertEquals("$name: ids de remonte repetidos", map.lifts.size, map.lifts.map { it.id }.toSet().size)
            assertEquals("$name: ids de pista repetidos", map.slopes.size, map.slopes.map { it.id }.toSet().size)
            // Se empieza con una cinta en la zona 1 y su pista principal.
            val start = map.lift(map.startLift)
            assertEquals("$name: remonte inicial", 1, start.zone)
            assertEquals("$name: remonte inicial", 0, start.minType)
            assertEquals("$name: pista inicial", map.startSlope, start.mainSlope)
            for (l in map.lifts) {
                assertTrue("$name: ${l.id} fuera de zona", l.zone in 1..st.lastZone)
                assertTrue("$name: ${l.id} con tipo inexistente", l.minType in 0..st.maxLiftType)
                // Su pista principal baja desde su estación superior.
                assertEquals("$name: pista principal de ${l.id}", l.toNode, map.slope(l.mainSlope).fromNode)
                // A cada nodo superior llega un solo remonte.
                assertEquals("$name: remontes que llegan a ${l.toNode}", 1, map.lifts.count { it.toNode == l.toNode })
                val req = l.requiresLift
                if (l.fromNode == BASE) {
                    assertEquals("$name: ${l.id} sale del pueblo y no requiere nada", null, req)
                } else {
                    assertNotNull("$name: ${l.id} sale de ${l.fromNode} y debe requerir su remonte", req)
                    assertEquals("$name: ${l.id} requiere el remonte que llega a su salida", l.fromNode, map.lift(req!!).toNode)
                }
            }
            for (sl in map.slopes) {
                assertTrue("$name: ${sl.id} fuera de zona", sl.zone in 1..st.lastZone)
                assertNotNull("$name: a la salida de ${sl.id} no llega ningún remonte", map.liftReaching(sl.fromNode))
                // Al final de la pista se sigue: el pueblo, otra pista o la salida de un remonte.
                assertTrue(
                    "$name: ${sl.id} acaba en ${sl.toNode} y desde allí no se puede seguir",
                    sl.toNode == BASE || map.lifts.any { it.fromNode == sl.toNode } ||
                        map.slopes.any { it.fromNode == sl.toNode },
                )
            }
            for (z in 1..st.lastZone) {
                assertTrue("$name: la zona $z no tiene remontes", map.lifts.any { it.zone == z })
                assertTrue("$name: la zona $z no tiene pistas", map.slopes.any { it.zone == z })
            }
            for (sv in st.services) assertNotNull("$name: ${sv.id} sin sitio en el mapa", map.serviceSpots[sv.id])
        }
    }

    @Test
    fun `todo se ve en la pantalla en vertical`() {
        for (st in Stations.all) {
            val view = st.map.fullView()
            fun inside(p: P, what: String) = assertTrue(
                "estación ${st.id}: $what en (${p.x}, ${p.y}) queda fuera de la vista completa",
                p.x in view[0]..view[2] && p.y in view[1]..view[3],
            )
            for (l in st.map.lifts) {
                inside(l.bottom, l.id)
                inside(l.top, l.id)
            }
            for (sl in st.map.slopes) for (p in listOf(sl.p0, sl.c1, sl.c2, sl.p3)) inside(p, sl.id)
            for ((id, p) in st.map.serviceSpots) inside(p, id)
            // La vista completa cabe en vertical: más alta que ancha.
            assertTrue("estación ${st.id}: vista completa apaisada", view[3] - view[1] > (view[2] - view[0]) * 0.8)
        }
    }

    @Test
    fun `la Gran Estacion es mas grande y trae contenido nuevo`() {
        val great = Stations.great
        assertEquals(4, great.lastZone)
        assertTrue(great.map.lifts.size >= 10)
        assertTrue(great.map.slopes.size >= 20)
        assertTrue(great.map.slopes.any { it.difficulty == Difficulty.PARK })
        assertEquals("teleferico", great.liftTypes.last().id)
        assertEquals(Stations.first.liftTypes.size + 1, great.liftTypes.size)
        assertEquals(2, great.generators.size - Stations.first.generators.size)
        assertEquals(2, great.services.size - Stations.first.services.size)
        assertEquals(15, great.upgrades.size - Stations.first.upgrades.size)
        // Los ids no chocan con los de la primera estación.
        val firstIds = Stations.first.upgrades.map { it.id }.toSet()
        assertTrue(Balance.greatUpgrades.none { it.id in firstIds })
        // Una mejora de la Gran Estación solo pide cosas que existen allí.
        for (u in Balance.greatUpgrades) for (r in u.reqs) when (r) {
            is Req.Generator -> assertTrue(u.id, great.hasGenerator(r.id))
            is Req.Service -> assertTrue(u.id, great.hasService(r.id))
            is Req.Zone -> assertTrue(u.id, r.zone in 1..great.lastZone)
            else -> Unit
        }
    }
}
