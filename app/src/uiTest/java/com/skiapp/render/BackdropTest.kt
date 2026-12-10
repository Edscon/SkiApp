package com.skiapp.render

import android.graphics.Bitmap
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.skiapp.data.MountainMap
import com.skiapp.data.Stations
import android.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * El fondo pintado (mejora visual 3) se guarda en cuadros (bitmaps): lo que se ve con la cámara
 * quieta es lo mismo que pintado en directo, y es solo su cuadro, con la plaza dentro (nada en
 * directo); no se pinta otro mientras nada cambia; se pinta uno al cambiar la zona, el tamaño o la
 * estación; mientras la cámara se mueve no se pinta ninguno (al empezar, uno por frame: la montaña
 * de donde viene y la de donde se parará y, al llegar a una estación, también la montaña entera sin
 * velo; al parar, el cuadro entero, con la montaña ya pintada); al moverse no se ve el borde de
 * ningún cuadro; y al plegar o desplegar el panel de compras no se pinta nada mientras cambia el alto
 * (solo la primera vez: al empezar, la montaña de los dos altos; al acabar, el cuadro entero). Solo
 * con `./gradlew test -PuiTests`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class BackdropTest {

    @Test
    fun `el fondo guardado es el mismo que pintado en directo`() {
        for (st in Stations.all) {
            for (zone in 1..st.lastZone) {
                val map = st.map
                val geos = Geo.of(map)
                val cam = Camera(map, zone).apply { fit(W, H, DENSITY) }
                val cached = bitmap()
                val live = bitmap()
                paint(cached) { Backdrop(DENSITY).draw(this, map, geos, cam, zone) }
                paint(live) { Backdrop(DENSITY).drawLive(this, map, geos, cam, zone) }
                val differ = differing(cached, live)
                assertTrue("estación ${st.id}, zona $zone: $differ píxeles distintos", differ == 0)
                // Y es un fondo pintado, no un color liso: por encima de la plaza, miles de tonos.
                val plaza = cam.sy(map.plazaTop).toInt()
                val tones = HashSet<Int>()
                for (y in 0 until plaza step 2) for (x in 0 until W.toInt() step 2) tones += live.getPixel(x, y)
                assertTrue("estación ${st.id}, zona $zone: ${tones.size} tonos", tones.size > MIN_TONES)
            }
        }
    }

    @Test
    fun `con la camara quieta no se rehace el fondo`() {
        val map = Stations.great.map
        val geos = Geo.of(map)
        val cam = Camera(map, 2).apply { fit(W, H, DENSITY) }
        val backdrop = Backdrop(DENSITY)
        val out = bitmap()
        repeat(30) { paint(out) { backdrop.draw(this, map, geos, cam, 2) } }
        assertEquals(1, backdrop.rebuilds)
        // Otra zona abierta con el mismo encuadre: cambia el velo, así que se rehace, una vez.
        repeat(5) { paint(out) { backdrop.draw(this, map, geos, cam, 3) } }
        assertEquals(2, backdrop.rebuilds)
        // Otro tamaño (al girar la pantalla): otra vez.
        val wide = Bitmap.createBitmap(H.toInt(), W.toInt(), Bitmap.Config.ARGB_8888)
        cam.fit(H, W, DENSITY)
        repeat(5) { paint(wide, Size(H, W)) { backdrop.draw(this, map, geos, cam, 3) } }
        assertEquals(3, backdrop.rebuilds)
        // Otra estación.
        val first = Stations.first.map
        val firstCam = Camera(first, 1).apply { fit(W, H, DENSITY) }
        repeat(5) { paint(out) { backdrop.draw(this, first, Geo.of(first), firstCam, 1) } }
        assertEquals(4, backdrop.rebuilds)
    }

    @Test
    fun `con la camara quieta cada frame es solo su cuadro, con la plaza dentro`() {
        for (st in Stations.all) {
            val map = st.map
            val geos = Geo.of(map)
            val cam = Camera(map, st.lastZone).apply { fit(W, H, DENSITY) }
            val backdrop = Backdrop(DENSITY)
            val frame = bitmap()
            paint(frame) { backdrop.draw(this, map, geos, cam, st.lastZone) }
            val still = backdrop.still
            assertNotNull("estación ${st.id}: sin cuadro", still)
            // El cuadro solo, sin nada encima: si algo (la plaza) se pintara en directo, cambiaría.
            val only = bitmap()
            paint(only) { drawImage(still!!) }
            assertEquals("estación ${st.id}: píxeles distintos", 0, differing(frame, only, tolerance = 0))
        }
    }

    @Test
    fun `al abrir una zona se pintan dos cuadros al empezar, uno por frame, y uno al parar`() {
        val map = Stations.first.map
        val geos = Geo.of(map)
        val cam = Camera(map, 1).apply { fit(W, H, DENSITY) }
        val backdrop = Backdrop(DENSITY)
        val out = bitmap()
        paint(out) { backdrop.draw(this, map, geos, cam, 1) }
        assertEquals(1, backdrop.rebuilds)
        // Se abre la zona media: la cámara se aleja poco a poco. Al empezar se pintan la montaña de
        // donde viene y la de donde se parará, las dos ya sin el velo de la zona media: una en el
        // primer frame y otra en el segundo.
        cam.target(2)
        var frames = 0
        while (true) {
            cam.update(DT)
            cam.fit(W, H, DENSITY)
            if (!cam.animating) break
            paint(out) { backdrop.draw(this, map, geos, cam, 2) }
            assertEquals("frame $frames", if (frames == 0) 2 else 3, backdrop.rebuilds)
            frames++
        }
        assertTrue("$frames frames moviéndose", frames > 30)
        // Quieta otra vez: se hace el cuadro entero, una vez, con la montaña ya pintada.
        repeat(10) { paint(out) { backdrop.draw(this, map, geos, cam, 2) } }
        assertEquals(4, backdrop.rebuilds)
        // Y se ve igual que pintado en directo (salvo el redondeo de juntar la montaña con el cielo).
        val live = bitmap()
        paint(live) { Backdrop(DENSITY).drawLive(this, map, geos, cam, 2) }
        assertEquals(0, differing(out, live, ROUNDING))
    }

    @Test
    fun `al llegar a una estacion se pintan tres cuadros al empezar, uno por frame, y uno al parar`() {
        val map = Stations.great.map
        val geos = Geo.of(map)
        val cam = Camera(map, 1, intro = true).apply { fit(W, H, DENSITY) }
        val backdrop = Backdrop(DENSITY)
        val out = bitmap()
        var frames = 0
        while (cam.animating) {
            paint(out) { backdrop.draw(this, map, geos, cam, 1) }
            assertEquals("frame $frames", min(frames + 1, 3), backdrop.rebuilds)
            if (frames == 0) {
                // Al principio, la montaña entera sin velo, igual que pintada en directo (salvo el
                // redondeo: un cuadro con transparencias guarda sus colores con 8 bits).
                val live = bitmap()
                paint(live) { Backdrop(DENSITY).drawLive(this, map, geos, cam, 1) }
                assertEquals(0, differing(out, live, ROUNDING))
            }
            cam.update(DT)
            cam.fit(W, H, DENSITY)
            frames++
        }
        assertTrue("$frames frames de llegada", frames > 200)
        repeat(5) { paint(out) { backdrop.draw(this, map, geos, cam, 1) } }
        assertEquals(4, backdrop.rebuilds)
        val live = bitmap()
        paint(live) { Backdrop(DENSITY).drawLive(this, map, geos, cam, 1) }
        assertEquals(0, differing(out, live, ROUNDING))
    }

    @Test
    fun `el cuadro de encima se desvanece en su margen`() {
        val map = Stations.first.map
        val geos = Geo.of(map)
        val cam = Camera(map, 1).apply { fit(W, H, DENSITY) }
        val backdrop = Backdrop(DENSITY)
        val out = bitmap()
        paint(out) { backdrop.draw(this, map, geos, cam, 1) }
        assertNull(backdrop.fading)
        // Se abre la zona media: encima va el cuadro de donde viene, más pequeño cada vez.
        cam.target(2)
        cam.update(DT)
        cam.fit(W, H, DENSITY)
        paint(out) { backdrop.draw(this, map, geos, cam, 2) }
        val b = backdrop.fading!!.asAndroidBitmap()
        val m = ceil(Backdrop.MARGIN_DP * DENSITY).toInt()
        assertEquals(W.toInt() + 2 * m, b.width)
        // Transparente en todo su borde...
        val edge = 255 / m + 1
        for (x in 0 until b.width) {
            assertTrue("arriba, x $x", Color.alpha(b.getPixel(x, 0)) <= edge)
            assertTrue("abajo, x $x", Color.alpha(b.getPixel(x, b.height - 1)) <= edge)
        }
        for (y in 0 until b.height) {
            assertTrue("izquierda, y $y", Color.alpha(b.getPixel(0, y)) <= edge)
            assertTrue("derecha, y $y", Color.alpha(b.getPixel(b.width - 1, y)) <= edge)
        }
        // ...y entero donde empieza el lienzo, poco a poco: en la montaña, a media altura.
        val y = m + H.toInt() / 2
        assertEquals(255, Color.alpha(b.getPixel(m, y)))
        assertEquals(255, Color.alpha(b.getPixel(b.width - 1 - m, y)))
        assertTrue(Color.alpha(b.getPixel(m / 2, y)) in 96..160)
        // Quieta otra vez, ya no hay cuadro de encima.
        while (cam.animating) {
            cam.update(DT)
            cam.fit(W, H, DENSITY)
        }
        paint(out) { backdrop.draw(this, map, geos, cam, 2) }
        assertNull(backdrop.fading)
    }

    @Test
    fun `al moverse la camara no se ve el borde de ningun cuadro`() {
        // La llegada a la gran estación (la cámara se acerca) y abrir la zona media de la primera (se aleja).
        val great = Stations.great.map
        val first = Stations.first.map
        val arrival = seams(great, Camera(great, 1, intro = true), 1)
        val opening = seams(first, Camera(first, 1).apply { fit(W, H, DENSITY); target(2) }, 2)
        assertTrue("llegada: un filo de ${arrival[0]} niveles", arrival[0] < SEAM_MAX)
        assertTrue("llegada: el velo cambia ${arrival[1]} niveles", arrival[1] < SEAM_MAX)
        assertTrue("abrir una zona: un filo de ${opening[0]} niveles", opening[0] < SEAM_MAX)
        assertTrue("abrir una zona: el velo cambia ${opening[1]} niveles", opening[1] < SEAM_MAX)
    }

    @Test
    fun `al plegar y desplegar el panel no se pinta nada mientras cambia el alto`() {
        // Un móvil de 392 × 850 dp: al plegar el panel, el lienzo pasa de 425 a 681 dp de alto, con la
        // misma escala. Mientras cambia el alto, también se ve igual que pintado en directo.
        fold(Stations.first.map, 1, PHONE_W, PHONE_OPEN, PHONE_FOLDED, live = true)
    }

    @Test
    fun `en una pantalla baja plegar el panel acaba igual que en directo aunque cambie la escala`() {
        // 360 × 640 dp: el lienzo pasa de 280 a 473 dp y, en la cumbre de la primera estación, la cámara
        // se acerca. Mientras cambia el alto, la montaña sale del cuadro de la escala más pequeña (los
        // pinos y las pinceladas, algo más grandes que en directo); al acabar, igual que en directo.
        val map = Stations.first.map
        val open = FloatArray(3)
        val folded = FloatArray(3)
        Camera(map, 3).restView(W, H, DENSITY, open)
        Camera(map, 3).restView(W, SHORT_FOLDED, DENSITY, folded)
        assertTrue("la escala no cambia: ${open[2]} y ${folded[2]}", folded[2] > open[2] * 1.1f)
        fold(map, 3, W, H, SHORT_FOLDED, live = false)
    }

    /**
     * Con la cámara quieta en la zona [zone], pliega el panel (el lienzo pasa de [open] a [folded] px
     * de alto, como en la animación del panel, en [FOLD_FRAMES] frames), lo despliega y lo vuelve a
     * plegar. Solo se pintan dos cuadros, la primera vez: al empezar, la montaña de los dos altos; al
     * acabar, el cuadro entero plegado. Mientras cambia el alto no hay cuadro entero; quieta otra vez,
     * sí, y se ve igual que pintado en directo. Con [live], también mientras cambia el alto.
     */
    private fun fold(map: MountainMap, zone: Int, w: Float, open: Float, folded: Float, live: Boolean) {
        val geos = Geo.of(map)
        val cam = Camera(map, zone)
        val backdrop = Backdrop(DENSITY)
        fun frame(h: Float): Bitmap {
            cam.fit(w, h, DENSITY)
            val out = Bitmap.createBitmap(w.toInt(), h.toInt(), Bitmap.Config.ARGB_8888)
            paint(out, Size(w, h)) { backdrop.draw(this, map, geos, cam, zone, folded - open) }
            return out
        }
        fun assertLive(what: String, out: Bitmap) {
            val ref = Bitmap.createBitmap(out.width, out.height, Bitmap.Config.ARGB_8888)
            paint(ref, Size(w, out.height.toFloat())) { Backdrop(DENSITY).drawLive(this, map, geos, cam, zone) }
            assertEquals("$what: píxeles distintos", 0, differing(out, ref, ROUNDING))
        }
        frame(open)
        assertEquals(1, backdrop.rebuilds)
        var from = open
        for ((step, to) in listOf(folded, open, folded).withIndex()) {
            val name = listOf("plegando", "desplegando", "plegando otra vez")[step]
            for (f in 1..FOLD_FRAMES) {
                val h = (from + (to - from) * FastOutSlowInEasing.transform(f / FOLD_FRAMES.toFloat())).roundToInt()
                val out = frame(h.toFloat())
                assertEquals("$name, frame $f: cuadros pintados", if (step == 0) 2 else 3, backdrop.rebuilds)
                assertNull("$name, frame $f: cuadro entero", backdrop.still)
                if (live && f % 7 == 1) assertLive("$name, frame $f", out)
            }
            // Quieta otra vez: la primera vez se hace el cuadro entero plegado; luego ya están los dos.
            var out = frame(to)
            repeat(Backdrop.CALM_FRAMES - 1) { out = frame(to) }
            assertEquals("$name, quieta: cuadros pintados", 3, backdrop.rebuilds)
            assertNotNull("$name, quieta: cuadro entero", backdrop.still)
            assertLive("$name, quieta", out)
            from = to
        }
    }

    /**
     * Mientras se mueve [cam], lo peor que se ve en el borde de un cuadro (el de donde viene o el de
     * donde se parará), en niveles de 0 a 255 y de media a lo largo del borde, sin contar lo que
     * también tiene el fondo pintado en directo: [0], el salto entre dos píxeles a cada lado del borde
     * del lienzo del cuadro o del de su margen (un hueco o un cuadro fuera de sitio); [1], cuánto
     * cambia el velo de dentro a fuera del cuadro, en sus lados (los cuadros juntados en mal orden).
     * Sin contar los pinos: van en dp, así que en un cuadro movido se ven más grandes o más pequeños
     * que en directo, y eso no es un borde.
     */
    private fun seams(map: MountainMap, cam: Camera, zone: Int): FloatArray {
        val geos = Geo.of(map)
        val backdrop = Backdrop(DENSITY)
        val reference = Backdrop(DENSITY)
        val out = bitmap()
        val live = bitmap()
        val po = IntArray(out.width * out.height)
        val pl = IntArray(po.size)
        val pines = BooleanArray(po.size)
        val view = FloatArray(3)
        val worst = FloatArray(2)
        var frame = 0
        cam.fit(W, H, DENSITY)
        while (cam.animating) {
            paint(out) { backdrop.draw(this, map, geos, cam, zone) }
            if (frame % 4 == 0 && cam.blend in 0.05f..0.95f) {
                paint(live) { reference.drawLive(this, map, geos, cam, zone) }
                out.getPixels(po, 0, out.width, 0, 0, out.width, out.height)
                live.getPixels(pl, 0, live.width, 0, 0, live.width, live.height)
                cam.startView(W, H, DENSITY, view)
                val big = cam.scale / view[2]
                cam.restView(W, H, DENSITY, view)
                mask(map, cam, max(1f, max(big, cam.scale / view[2])), pines)
                // La plaza va en directo, encima: lo que cae en ella no se ve.
                val bottom = (cam.sy(map.plazaTop) - 3f * DENSITY).toInt()
                val veil = (cam.sy(map.fogLimitY(zone)) - Backdrop.FOG_BAND_DP * DENSITY).toInt()
                for (start in booleanArrayOf(true, false)) {
                    if (start) cam.startView(W, H, DENSITY, view) else cam.restView(W, H, DENSITY, view)
                    val k = cam.scale / view[2]
                    val l = (view[0] - cam.left) * cam.scale
                    val t = (view[1] - cam.top) * cam.scale
                    val r = l + W * k
                    val m = ceil(Backdrop.MARGIN_DP * DENSITY) * k
                    val edge = max(sharp(po, pl, pines, l, t, r, bottom), sharp(po, pl, pines, l - m, t - m, r + m, bottom))
                    val fog = fogJump(po, pl, pines, l, t, r, min(veil, bottom), m.roundToInt())
                    worst[0] = max(worst[0], edge)
                    worst[1] = max(worst[1], fog)
                }
            }
            cam.update(DT)
            cam.fit(W, H, DENSITY)
            frame++
        }
        return worst
    }

    /**
     * El mayor salto entre el píxel de antes y el de después de cruzar los lados (izquierda, derecha y
     * arriba) del rectángulo que caen en el lienzo, por encima de [bottom], a ±2 px de cada lado.
     */
    private fun sharp(po: IntArray, pl: IntArray, skip: BooleanArray, l: Float, t: Float, r: Float, bottom: Int): Float {
        var worst = 0f
        val w = W.toInt()
        val y0 = max(t, 0f).roundToInt()
        val x0 = max(l, 0f).roundToInt()
        val x1 = min(r, W).roundToInt()
        for (d in -2..2) {
            if (bottom - y0 >= MIN_EDGE_PX) {
                for (x in intArrayOf(l.roundToInt() + d, r.roundToInt() + d)) {
                    if (x - 1 < 0 || x + 1 >= w) continue
                    worst = max(worst, step(po, pl, skip, x - 1, y0, x + 1, y0, 0, 1, bottom - y0))
                }
            }
            val y = t.roundToInt() + d
            if (x1 - x0 >= MIN_EDGE_PX && y - 1 >= 0 && y + 1 < bottom) {
                worst = max(worst, step(po, pl, skip, x0, y - 1, x0, y + 1, 1, 0, x1 - x0))
            }
        }
        return worst
    }

    /**
     * El salto medio de [po] entre los píxeles (ax, ay) y (bx, by), a lo largo de [n] pasos de
     * (sx, sy), menos el de [pl], sin los píxeles de [skip]: el canal que más salta.
     */
    private fun step(
        po: IntArray, pl: IntArray, skip: BooleanArray, ax: Int, ay: Int, bx: Int, by: Int, sx: Int, sy: Int, n: Int,
    ): Float {
        val w = W.toInt()
        val sum = IntArray(3)
        var count = 0
        for (i in 0 until n) {
            val a = (ay + sy * i) * w + ax + sx * i
            val b = (by + sy * i) * w + bx + sx * i
            if (skip[a] || skip[b]) continue
            count++
            for (c in 0..2) {
                val shift = c * 8
                sum[c] += ((po[a] shr shift) and 0xFF) - ((po[b] shr shift) and 0xFF) -
                    ((pl[a] shr shift) and 0xFF) + ((pl[b] shr shift) and 0xFF)
            }
        }
        return if (count < MIN_EDGE_PX) 0f else sum.maxOf { abs(it) }.toFloat() / count
    }

    /**
     * En los lados izquierdo y derecho del rectángulo, por encima de [veil] (donde el velo es
     * entero): cuánto cambia [po] menos [pl] de una franja de dentro a otra de fuera, pasado el
     * margen [m].
     */
    private fun fogJump(po: IntArray, pl: IntArray, skip: BooleanArray, l: Float, t: Float, r: Float, veil: Int, m: Int): Float {
        val y0 = max(t, 0f).roundToInt()
        if (veil - y0 < MIN_EDGE_PX) return 0f
        var worst = 0f
        for ((x, dir) in listOf(l.roundToInt() to 1, r.roundToInt() to -1)) {
            val inside = x + dir * BAND_GAP_PX
            val outside = x - dir * (m + BAND_GAP_PX)
            val a = bandMean(po, pl, skip, inside, inside + dir * BAND_PX, y0, veil) ?: continue
            val b = bandMean(po, pl, skip, outside, outside - dir * BAND_PX, y0, veil) ?: continue
            worst = max(worst, (0..2).maxOf { abs(a[it] - b[it]) })
        }
        return worst
    }

    /**
     * La media de [po] menos [pl] entre las columnas [xa] y [xb] y las filas [y0] y [y1], sin los
     * píxeles de [skip], o nada si se sale del lienzo.
     */
    private fun bandMean(po: IntArray, pl: IntArray, skip: BooleanArray, xa: Int, xb: Int, y0: Int, y1: Int): FloatArray? {
        val w = W.toInt()
        val x0 = min(xa, xb)
        val x1 = max(xa, xb)
        if (x0 < 0 || x1 >= w) return null
        val sum = LongArray(3)
        var n = 0
        for (y in y0 until y1) {
            for (x in x0 until x1) {
                val i = y * w + x
                if (skip[i]) continue
                n++
                for (c in 0..2) {
                    val shift = c * 8
                    sum[c] += (((po[i] shr shift) and 0xFF) - ((pl[i] shr shift) and 0xFF)).toLong()
                }
            }
        }
        if (n == 0) return null
        return FloatArray(3) { sum[it].toFloat() / n }
    }

    /**
     * Marca en [into] los píxeles que puede tapar un pino, en directo o en un cuadro movido (que lo
     * enseña hasta [grow] veces más grande).
     */
    private fun mask(map: MountainMap, cam: Camera, grow: Float, into: BooleanArray) {
        into.fill(false)
        val w = W.toInt()
        val h = H.toInt()
        val half = ceil(Layout.PINE_W_DP / 2f * Layout.PINE_MAX_SCALE * DENSITY * grow).toInt() + 2
        val tall = ceil(Layout.PINE_H_DP * Layout.PINE_MAX_SCALE * DENSITY * grow).toInt() + 3
        for (p in map.pines) {
            val x = cam.sx(p.x).roundToInt()
            val y = cam.sy(p.y).roundToInt()
            for (yy in max(0, y - tall) until min(h, y + 3)) {
                for (xx in max(0, x - half) until min(w, x + half + 1)) into[yy * w + xx] = true
            }
        }
    }

    private fun bitmap() = Bitmap.createBitmap(W.toInt(), H.toInt(), Bitmap.Config.ARGB_8888)

    private fun paint(into: Bitmap, size: Size = Size(W, H), block: DrawScope.() -> Unit) {
        CanvasDrawScope().draw(Density(DENSITY), LayoutDirection.Ltr, Canvas(android.graphics.Canvas(into)), size, block)
    }

    /** Cuántos píxeles cambian en algún canal más de [tolerance] (lo que da el redondeo). */
    private fun differing(a: Bitmap, b: Bitmap, tolerance: Int = 1): Int {
        val n = a.width * a.height
        val pa = IntArray(n)
        val pb = IntArray(n)
        a.getPixels(pa, 0, a.width, 0, 0, a.width, a.height)
        b.getPixels(pb, 0, b.width, 0, 0, b.width, b.height)
        var count = 0
        for (i in 0 until n) {
            val x = pa[i]
            val y = pb[i]
            if (x == y) continue
            for (shift in intArrayOf(0, 8, 16, 24)) {
                if (abs(((x shr shift) and 0xFF) - ((y shr shift) and 0xFF)) > tolerance) {
                    count++
                    break
                }
            }
        }
        return count
    }

    private companion object {
        /** El lienzo de la montaña en un móvil de 360 dp, entre el HUD y el panel. */
        const val DENSITY = 2f
        const val W = 360f * DENSITY
        const val H = 280f * DENSITY
        const val DT = 1f / 60f
        /** El lienzo de 360 × 280 dp ([W] × [H]) con el panel de compras plegado (en una pantalla de 360 × 640 dp). */
        const val SHORT_FOLDED = 473f * DENSITY
        /** El lienzo de la montaña en un móvil de 392 × 850 dp, con el panel desplegado y plegado. */
        const val PHONE_W = 392f * DENSITY
        const val PHONE_OPEN = 425f * DENSITY
        const val PHONE_FOLDED = 681f * DENSITY
        /** Lo que dura la animación del panel al plegarlo o desplegarlo (250 ms), en frames a 60 Hz. */
        const val FOLD_FRAMES = 15
        const val MIN_TONES = 2000
        /** Lo que da el redondeo al juntar un cuadro con transparencias, en niveles de 0 a 255. */
        const val ROUNDING = 8
        /** En el borde de un cuadro, al moverse: un salto medio de menos de esto (de 0 a 255). */
        const val SEAM_MAX = 3f
        /** Los bordes se miran si miden al menos esto; el velo, en franjas así de anchas y de lejos del borde. */
        const val MIN_EDGE_PX = 40
        const val BAND_PX = 16
        const val BAND_GAP_PX = 8
    }
}
