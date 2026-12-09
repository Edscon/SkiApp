package com.skiapp.render

import com.skiapp.data.Fill
import com.skiapp.data.Stations
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.hypot

/**
 * Las pinceladas y los destellos del fondo pintado (mejora visual 3): siempre los mismos, cada mancha
 * en la nieve de su sitio y con el tono de su luz (cálido al sol, frío en la sombra), siguiendo la
 * ladera, y los destellos en la nieve al sol cerca de la cresta.
 */
class BrushworkTest {

    @Test
    fun `siempre salen las mismas pinceladas`() {
        for (st in Stations.all) {
            val a = Brushwork(st.map)
            val b = Brushwork(st.map)
            assertEquals(a.count, b.count)
            assertArrayEquals(a.x, b.x, 0f)
            assertArrayEquals(a.dy, b.dy, 0f)
            assertArrayEquals(a.angle, b.angle, 0f)
            assertArrayEquals(a.tone, b.tone)
            assertArrayEquals(a.sparkY, b.sparkY, 0f)
            assertSame(Brushwork.of(st.map), Brushwork.of(st.map))
            // Bastantes manchas para que se vea el pincel, y con sus trazos.
            assertTrue("${st.id}: ${a.patches} manchas", a.patches >= MIN_PATCHES)
            assertTrue(a.count >= a.patches * Brushwork.MIN_STROKES && a.count <= a.patches * Brushwork.MAX_STROKES)
        }
    }

    @Test
    fun `cada mancha va en la nieve de su sitio y con el tono de su luz`() {
        for (st in Stations.all) {
            val map = st.map
            val w = Brushwork.of(map)
            val hill = map.front.filter { it.fill == Fill.SNOW }
            val hillShade = map.front.filter { it.fill == Fill.SHADOW }
            val shade = map.onMountain.filter { it.fill == Fill.SHADOW }
            val water = map.onMountain.filter { it.fill == Fill.ICE || it.fill == Fill.LAKE }
            var lit = 0
            var dark = 0
            for (i in 0 until w.count) {
                val x = w.x[i]
                val y = w.y[i]
                val where = "${st.id}, trazo $i en ($x, $y)"
                if (w.onHill[i]) {
                    assertTrue("$where: fuera de la colina", hill.any { Brushwork.inside(it.points, x, y) })
                } else {
                    assertTrue("$where: fuera de la montaña", Brushwork.inside(map.mountain, x, y))
                    assertTrue("$where: en el glaciar o el lago", water.none { Brushwork.inside(it.points, x, y) })
                    assertTrue("$where: en la colina sin ser de ella", hill.none { Brushwork.inside(it.points, x, y) })
                }
                val inShade = (if (w.onHill[i]) hillShade else shade).any { Brushwork.inside(it.points, x, y) }
                assertEquals("$where: el tono no es el de su luz", !inShade, Brushwork.isLit(w.tone[i]))
                if (inShade) dark++ else lit++
                // Cada trazo, cerca del centro de su mancha y de su largo.
                val reach = (Brushwork.MAX_STROKES - 1) / 2f * Brushwork.MAX_GAP_DP + Brushwork.MAX_LEN_DP * 0.225f
                assertTrue("$where: lejos de su mancha", hypot(w.dx[i], w.dy[i]) <= reach + 1e-3f)
                assertTrue(w.lengthDp[i] in Brushwork.MIN_LEN_DP * 0.55f..Brushwork.MAX_LEN_DP * 1.05f)
            }
            // Hay de las dos: al sol y en la sombra.
            assertTrue("${st.id}: $lit al sol", lit > 0)
            assertTrue("${st.id}: $dark en la sombra", dark > 0)
        }
    }

    @Test
    fun `las pinceladas siguen la ladera`() {
        for (st in Stations.all) {
            val map = st.map
            val w = Brushwork.of(map)
            val hill = map.front.filter { it.fill == Fill.SNOW }
            for (i in 0 until w.count) {
                val x = w.x[i]
                val y = w.y[i]
                val body = if (w.onHill[i]) hill.first { Brushwork.inside(it.points, x, y) }.points else map.mountain
                val crest = Brushwork.crestY(body, x)
                val depth = ((y - crest) / (map.plazaTop - crest)).coerceIn(0f, 1f)
                val slope = atan(Brushwork.crestSlope(body, x)) * (1f - 0.75f * depth)
                val off = abs(w.angle[i] - slope)
                assertTrue(
                    "${st.id}, trazo $i: se tuerce $off rad de la ladera",
                    off <= Brushwork.JITTER + Brushwork.STROKE_JITTER + 1e-4f,
                )
            }
        }
    }

    @Test
    fun `los destellos van en la nieve al sol, cerca de la cresta`() {
        for (st in Stations.all) {
            val map = st.map
            val w = Brushwork.of(map)
            assertTrue("${st.id}: sin destellos", w.sparkles > 0)
            val shade = map.onMountain.filter { it.fill == Fill.SHADOW || it.fill == Fill.ICE || it.fill == Fill.LAKE }
            for (i in 0 until w.sparkles) {
                val x = w.sparkX[i]
                val y = w.sparkY[i]
                assertTrue(Brushwork.inside(map.mountain, x, y))
                assertTrue("${st.id}: destello $i en la sombra", shade.none { Brushwork.inside(it.points, x, y) })
                assertTrue("${st.id}: destello $i en la colina", map.front.none { Brushwork.inside(it.points, x, y) })
                val below = y - Brushwork.crestY(map.mountain, x)
                assertTrue(below in Brushwork.SPARKLE_MIN_DEPTH - 1e-4f..Brushwork.SPARKLE_MAX_DEPTH + 1e-4f)
                assertTrue(w.sparkSize[i] in 0.6f..1f)
            }
        }
    }

    private companion object {
        const val MIN_PATCHES = 40
    }
}
