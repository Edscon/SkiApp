package com.skiapp.render

import android.graphics.Matrix
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.LinearGradientShader
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.skiapp.data.Fill
import com.skiapp.data.MountainMap
import com.skiapp.data.P
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * El fondo de la montaña, pintado (mejora visual 3): lo que no cambia con la partida.
 *
 * - El cielo, de azul a albaricoque, con el resplandor del sol arriba a la izquierda, unas
 *   pinceladas de nube, rayos de luz muy suaves y motas de luz.
 * - La lejanía y las montañas del fondo, más azules y más claras cuanto más lejos.
 * - La montaña: la nieve al sol en degradado (melocotón en las cimas), la sombra lavanda (más cálida
 *   abajo, por la luz que rebota), el borde coral entre las dos, la luz de borde dorada en la cresta
 *   que mira al sol, pinceladas que siguen la ladera y destellos en la nieve.
 * - Los pinos, el velo de las zonas cerradas, la colina del primer plano y la plaza.
 *
 * Con la cámara quieta, todo se pinta una vez en un bitmap (un cuadro), también la plaza, y en cada
 * frame solo se dibuja el cuadro: se pinta otro si cambia el encuadre, el tamaño, la estación o la
 * zona. Mientras la cámara se mueve, el cielo y la luz van en directo (están quietos en la pantalla)
 * y la montaña son dos cuadros pintados al empezar (uno en cada uno de los primeros frames), el de
 * donde viene y el de donde se parará, movidos con la cámara y fundidos poco a poco; así no se pinta
 * nada en cada frame. Los dos llevan un margen de montaña alrededor, y el que queda encima y más
 * pequeño se desvanece en ese margen: no se ve el borde de ningún cuadro. Al parar, el cuadro entero
 * se hace con la montaña ya pintada, el cielo, la luz y la plaza. Mientras la cámara se mueve, la
 * plaza va en directo, encima: es lo que pisan las colas y no debe moverse.
 *
 * Al plegar o desplegar el panel de compras, el lienzo cambia de alto en cada frame. Entonces, igual
 * que mientras se mueve la cámara, el cielo, la luz y la plaza van en directo, y la montaña sale de un
 * cuadro aparte: la montaña sola de los dos altos del panel. Se pinta una vez, al empezar, y sirve
 * también para las veces siguientes. Al acabar, el cuadro entero se hace con esa montaña ya pintada.
 */
class Backdrop(private val density: Float) {
    private fun dp(v: Float) = v * density

    // --- Los cuadros: con la cámara quieta, el de ahora; mientras se mueve, la montaña de donde viene y
    // la de donde se parará (y, en la llegada a una estación, la de donde viene sin velo). ---
    private val layers = arrayOf(Layer(), Layer(), Layer())
    private val layerScope = CanvasDrawScope()
    private var uses = 0L
    /** Si en este frame ya se ha pintado un cuadro: mientras se mueve la cámara, se pinta uno por frame. */
    private var paintedNow = false
    private val camView = FloatArray(3)
    private val restView = FloatArray(3)
    private val startView = FloatArray(3)

    /** Cuántos cuadros se han pintado: para los tests. */
    var rebuilds = 0
        private set

    /** Mientras se mueve la cámara, el cuadro de encima, el que se desvanece en su margen: para los tests. */
    internal var fading: ImageBitmap? = null
        private set

    /** Con la cámara quieta, el cuadro entero, lo único que se dibuja en cada frame: para los tests. */
    internal var still: ImageBitmap? = null
        private set

    // --- Al cambiar de alto el lienzo (al plegar o desplegar el panel de compras) ---
    /** La montaña sola de los dos altos del panel: mientras cambia el alto, la montaña sale de aquí. */
    private val resize = Layer()
    /** El tamaño del lienzo en el frame anterior (px); -1 al principio. */
    private var lastW = -1f
    private var lastH = -1f
    /** Frames seguidos sin cambiar de tamaño, hasta [CALM_FRAMES]. */
    private var calm = CALM_FRAMES
    /** El alto con el que el lienzo empezó a cambiar (px), y si ha empezado en este frame. */
    private var resizeFrom = 0f
    private var resizeStarts = false
    private val viewA = FloatArray(3)
    private val viewB = FloatArray(3)
    private val viewC = FloatArray(3)

    /**
     * Un cuadro del fondo, pintado con un encuadre, una zona y con o sin velo: entero (con el cielo, la
     * luz y la plaza), del tamaño del lienzo; o solo la montaña, sobre transparente y con un margen
     * alrededor, que se desvanece si es el de encima.
     */
    private class Layer {
        var bitmap: ImageBitmap? = null
        var geo: Geo? = null
        /** Izquierda, arriba y escala del encuadre (del lienzo, sin el margen). */
        val view = FloatArray(3)
        var zone = 0
        var revealed = false
        var whole = false
        var feathered = false
        /** El margen alrededor del lienzo, en px del cuadro. */
        var margin = 0
        var lastUse = -1L
        /** Lo que crecían las pinceladas con el zoom al pintarlo (ver [strokeZoom]). */
        var zoom = 0f
    }

    // --- El encuadre con el que se pinta ---
    private var vLeft = 0f
    private var vTop = 0f
    private var vScale = 1f
    private fun sx(x: Float) = (x - vLeft) * vScale
    private fun sy(y: Float) = (y - vTop) * vScale

    // --- Fijo en la pantalla: depende solo del tamaño (la plaza siempre queda a la misma altura) ---
    private var screenW = -1f
    private var screenH = -1f
    private var plazaY = 0f
    private var skyBrush: Brush = SolidColor(Palette.SkyTop)
    private var glowBrush: Brush = SolidColor(Color.Transparent)
    private var rayBrush: Brush = SolidColor(Color.Transparent)
    private var washBrush: Brush = SolidColor(Color.Transparent)
    private var plazaBrush: Brush = SolidColor(Palette.Plaza)
    private var plazaLight: Brush = SolidColor(Color.Transparent)
    private var bankBrush: Brush = SolidColor(Palette.BankShadow)
    private val rays = Path()
    private val wisps = Array(WISP_TONES.size * 2) { Path() }
    private val bokehX = FloatArray(BOKEH)
    private val bokehY = FloatArray(BOKEH)
    private val bokehR = FloatArray(BOKEH)
    private val bokehBrush = arrayOfNulls<Brush>(BOKEH)
    /** El margen de los cuadros de la cámara en marcha y cómo se desvanece, lado a lado. */
    private val margin = ceil(dp(MARGIN_DP)).toInt()
    private var featherLeft: Brush = SolidColor(Color.Black)
    private var featherRight: Brush = SolidColor(Color.Black)
    private var featherTop: Brush = SolidColor(Color.Black)
    private var featherBottom: Brush = SolidColor(Color.Black)

    // --- Fijo en el mapa: depende del encuadre ---
    private var worldGeo: Geo? = null
    private val worldView = FloatArray(3)
    private val matrix = Matrix()
    private val farShader = vertical(listOf(Palette.FarRange, Palette.FarRangeLow))
    private val backShader = vertical(listOf(Palette.BackMountain, Palette.BackMountainLow))
    private val snowShader = vertical(listOf(Palette.SnowTop, Palette.SnowLit, Palette.SnowLow), listOf(0f, 0.45f, 1f))
    private val shadeShader = vertical(listOf(Palette.MountainShadow, Palette.ShadowLow))
    /** La textura de pincel, anclada al mapa: se mueve con la montaña, no con la pantalla. */
    private val grainShader = ImageShader(grain, TileMode.Repeated, TileMode.Repeated)
    private val grainBrush = ShaderBrush(grainShader)
    private val grainMatrix = Matrix()
    private val farBrush = ShaderBrush(farShader)
    private val backBrush = ShaderBrush(backShader)
    private val snowBrush = ShaderBrush(snowShader)
    private val shadeBrush = ShaderBrush(shadeShader)

    private var work: Brushwork? = null
    private val farPath = Path()
    private val mountainPath = Path()
    private var behind = emptyArray<Path>()
    private var onMountain = emptyArray<Path>()
    private var front = emptyArray<Path>()
    /** Las sombras de la montaña juntas, la colina y su sombra: para el borde coral y las pinceladas. */
    private val mountainShade = Path()
    private val hillBody = Path()
    private val hillShade = Path()
    /** La cresta: lo que mira al sol (luz de borde dorada) y lo demás (un filo de luz fino). */
    private val rimLit = Path()
    private val rimShade = Path()
    /** Las pinceladas, por sitio (montaña o colina), tono y grosor. */
    private val strokePaths = Array(2 * Brushwork.TONES * 2) { Path() }
    private val sparkStar = Path()
    private val sparkGlow = Path()
    /** Cuánto crecen las pinceladas con el zoom: con la cámara cerca, algo más grandes (no tanto como la montaña). */
    private var strokeZoom = 1f
    /**
     * Los pinos, los de la colina del primer plano ([1]) y los demás ([0]): su sombra en la nieve, los
     * troncos, las copas (enteras en sombra y su lado al sol encima), la luz de borde de las copas y la
     * nieve (entera en sombra y su lado al sol).
     */
    private val pineShadows = arrayOf(Path(), Path())
    private val pineTrunks = arrayOf(Path(), Path())
    private val pineCrowns = arrayOf(Path(), Path())
    private val pineLit = arrayOf(Path(), Path())
    private val pineRims = arrayOf(Path(), Path())
    private val pineSnow = arrayOf(Path(), Path())
    private val pineSnowLit = arrayOf(Path(), Path())
    private val pineAny = BooleanArray(2)

    // --- Trazos y colores, ya hechos ---
    private val thin = Stroke(dp(2.6f), cap = StrokeCap.Round)
    private val wide = Stroke(dp(5.5f), cap = StrokeCap.Round)
    /** El borde de lo lejano, deshecho: un filo del mismo color, medio transparente, por fuera. */
    private val featherWide = Stroke(dp(7f), join = StrokeJoin.Round)
    private val featherCore = Stroke(dp(3f), join = StrokeJoin.Round)
    private val wispThin = Stroke(dp(3f), cap = StrokeCap.Round)
    private val wispWide = Stroke(dp(6f), cap = StrokeCap.Round)
    private val rimBloom = Stroke(dp(11f), cap = StrokeCap.Round, join = StrokeJoin.Round)
    private val rimGlow = Stroke(dp(4.5f), cap = StrokeCap.Round, join = StrokeJoin.Round)
    private val rimCore = Stroke(dp(1.4f), cap = StrokeCap.Round, join = StrokeJoin.Round)
    private val rimFine = Stroke(dp(1f), cap = StrokeCap.Round, join = StrokeJoin.Round)
    private val terminatorGlow = Stroke(dp(16f), join = StrokeJoin.Round)
    private val terminatorWide = Stroke(dp(7f), join = StrokeJoin.Round)
    private val terminatorCore = Stroke(dp(2.4f), join = StrokeJoin.Round)
    private val pineRim = Stroke(dp(0.8f), cap = StrokeCap.Round)
    private val lakeEdge = Stroke(dp(1.5f))
    private val iceEdge = Stroke(dp(1f))
    private val fog = Palette.SkyMid.copy(alpha = FOG_ALPHA)
    private val fogBrush = Brush.verticalGradient(listOf(fog, fog.copy(alpha = 0f)), startY = 0f, endY = dp(FOG_BAND_DP))
    private val toneColor = arrayOf(
        Palette.SnowTop, Palette.Snow, Palette.Terminator, Palette.ShadowDeep, Palette.ShadowCool, Palette.ShadowLow,
    )
    private val toneAlpha = floatArrayOf(0.5f, 0.7f, 0.22f, 0.32f, 0.3f, 0.45f)

    /**
     * Dibuja el fondo. Con la cámara quieta, su cuadro entero (y lo pinta si no está). Mientras se
     * mueve: el cielo; la montaña de donde viene y la de donde se parará, las dos con el velo de ahora
     * y donde las pone la cámara (primero la más abierta y encima la otra, con la parte que le toca);
     * en la llegada a una estación, encima, la montaña entera sin velo, que se apaga mientras baja la
     * cámara, y así el velo vuelve poco a poco; la luz y, encima, la plaza.
     *
     * Mientras cambia el alto del lienzo con la cámara quieta, como mientras se mueve, pero con un solo
     * cuadro de montaña ([resizeFrame]). [room]: lo que crece o encoge el lienzo al plegar o desplegar
     * el panel de compras (px).
     */
    fun draw(ds: DrawScope, map: MountainMap, geos: Geo, cam: Camera, zone: Int, room: Float = 0f) {
        val w = ds.size.width
        val h = ds.size.height
        if (w < 1f || h < 1f) return
        ensureScreen(w, h, cam.sy(map.plazaTop))
        uses++
        val resizing = track(w, h)
        if (!cam.animating) {
            camView[0] = cam.left
            camView[1] = cam.top
            camView[2] = cam.scale
            paintedNow = false
            if (resizing) {
                resizeFrame(ds, map, geos, cam, zone, w, h, room)
                return
            }
            val rest = layer(ds, map, geos, camView, zone, revealed = false, whole = true, feathered = false)!!
            image(ds, rest, cam, 1f)
            // Se guarda, además, el cuadro entero del otro alto del panel (el mismo encuadre, más alto o
            // más bajo): al volver a él no hay nada que pintar.
            for (l in layers) if (l !== rest && !otherHeight(l, rest)) l.bitmap = null
            fading = null
            still = rest.bitmap
        } else {
            // La montaña de los dos altos del panel ya no vale: era de donde estaba la cámara.
            resize.bitmap = null
            cam.restView(w, h, density, restView)
            cam.startView(w, h, density, startView)
            // Si la cámara se acerca, el cuadro de donde se parará es el pequeño; si se aleja, el otro.
            val closer = restView[2] > startView[2]
            // Se pinta un cuadro por frame, empezando por lo que se ve al empezar: la montaña entera sin
            // velo (en la llegada) o la de donde viene. El que falta aún no se ve: la cámara casi no se
            // ha movido.
            paintedNow = false
            val arriving = cam.arriving
            val open = if (arriving) layer(ds, map, geos, startView, zone, revealed = true, whole = false, feathered = false) else null
            val from = layer(ds, map, geos, startView, zone, revealed = false, whole = false, feathered = !closer)
            val to = layer(ds, map, geos, restView, zone, revealed = false, whole = false, feathered = closer)
            fading = (if (closer) to else from)?.bitmap
            still = null
            val reveal = if (arriving) cam.reveal else 0f
            val e = cam.blend
            ds.sky()
            if (reveal < 1f) {
                if (closer) {
                    image(ds, from, cam, 1f)
                    image(ds, to, cam, e)
                } else {
                    image(ds, to, cam, 1f)
                    image(ds, from, cam, 1f - e)
                }
            }
            image(ds, open, cam, reveal)
            ds.air()
            ds.plaza()
        }
    }

    /**
     * Lleva la cuenta del tamaño del lienzo. Devuelve si está cambiando de alto: con el mismo ancho,
     * otro alto que en el frame anterior, y aún [CALM_FRAMES] frames después, por si el panel se queda
     * quieto un frame a medio camino.
     */
    private fun track(w: Float, h: Float): Boolean {
        resizeStarts = false
        if (w != lastW) {
            lastW = w
            lastH = h
            calm = CALM_FRAMES
            return false
        }
        if (h != lastH) {
            if (calm >= CALM_FRAMES) {
                resizeFrom = lastH
                resizeStarts = true
            }
            lastH = h
            calm = 0
        } else if (calm < CALM_FRAMES) {
            calm++
        }
        return calm < CALM_FRAMES
    }

    /**
     * Un frame mientras cambia el alto del lienzo con la cámara quieta: el cielo, la luz y la plaza en
     * directo, como mientras se mueve la cámara, y la montaña de [resize], donde la pone la cámara.
     * [resize] se pinta si no tiene lo que se ve: al empezar, con la montaña de los dos altos del panel
     * (el de antes y ese más o menos [room], hacia donde va). Así sirve hasta el final, y también para
     * volver.
     */
    private fun resizeFrame(ds: DrawScope, map: MountainMap, geos: Geo, cam: Camera, zone: Int, w: Float, h: Float, room: Float) {
        val target = if (h > resizeFrom) resizeFrom + room else resizeFrom - room
        var ready = resize.geo === geos && resize.zone == zone && covers(resize, cam, w, h)
        if (ready && resizeStarts) ready = covers(resize, cam, w, target)
        if (!ready) paintResize(map, geos, cam, zone, w, minOf(resizeFrom, target, h), maxOf(resizeFrom, target, h))
        fading = null
        still = null
        ds.sky()
        image(ds, resize, cam, 1f)
        ds.air()
        ds.plaza()
    }

    /**
     * Si [l] es un cuadro entero de la misma estación y zona que [rest] y del mismo ancho: con la
     * cámara quieta, el de otro alto del lienzo (con el panel de compras plegado o desplegado).
     */
    private fun otherHeight(l: Layer, rest: Layer): Boolean {
        val b = l.bitmap ?: return false
        val r = rest.bitmap ?: return false
        return l.whole && l.geo === rest.geo && l.zone == rest.zone && b.width == r.width
    }

    /** Si el cuadro [l] tiene todo lo que se ve con la cámara quieta en un lienzo de [w] × [h] px (con un píxel de holgura). */
    private fun covers(l: Layer, cam: Camera, w: Float, h: Float): Boolean {
        val b = l.bitmap ?: return false
        cam.restView(w, h, density, viewA)
        val s = l.view[2]
        val px = 1f / viewA[2]
        return viewA[0] >= l.view[0] - px && viewA[1] >= l.view[1] - px &&
            viewA[0] + w / viewA[2] <= l.view[0] + b.width / s + px &&
            viewA[1] + h / viewA[2] <= l.view[1] + b.height / s + px
    }

    /**
     * Pinta en [resize] la montaña sola (sin cielo, luz ni plaza) de lo que se ve con la cámara quieta
     * en un lienzo de [w] px de ancho y de [lo] a [hi] px de alto. Va con la escala más pequeña (la del
     * más bajo, que es lo más ancho) y llega hasta lo más alto que se ve (el del más alto), con
     * [RESIZE_SLACK_DP] de holgura. Si la escala no cambia con el alto (lo normal en un móvil en
     * vertical), su borde de arriba cae a píxeles enteros del encuadre con el alto de antes: así, al
     * acabar, el cuadro entero se hace con esta montaña sin interpolar.
     */
    private fun paintResize(map: MountainMap, geos: Geo, cam: Camera, zone: Int, w: Float, lo: Float, hi: Float) {
        cam.restView(w, lo, density, viewA)
        cam.restView(w, hi, density, viewB)
        cam.restView(w, resizeFrom, density, viewC)
        val s = viewA[2]
        val view = resize.view
        val slack = dp(RESIZE_SLACK_DP)
        val bh: Int
        if (viewC[2] == s) {
            val up = ceil(max(0f, (viewC[1] - viewB[1]) * s) + slack).toInt()
            view[0] = viewC[0]
            view[1] = viewC[1] - up / s
            bh = ceil(resizeFrom).toInt() + up
        } else {
            view[0] = viewA[0]
            view[1] = min(viewA[1], viewB[1]) - slack / s
            bh = ceil((viewA[1] + lo / s - view[1]) * s).toInt()
        }
        view[2] = s
        val bw = ceil(w).toInt()
        var b = resize.bitmap
        if (b == null || b.width != bw || b.height != bh) b = ImageBitmap(bw, bh).also { resize.bitmap = it }
        setView(view)
        ensureWorld(map, geos)
        layerScope.draw(Density(density), LayoutDirection.Ltr, Canvas(b), Size(bw.toFloat(), bh.toFloat())) {
            drawRect(Color.Black, blendMode = BlendMode.Clear)
            mountain(map, zone, 0f)
        }
        resize.geo = geos
        resize.zone = zone
        resize.zoom = strokeZoom
        paintedNow = true
        rebuilds++
    }

    /**
     * Dónde va la montaña de [resize] en el cuadro entero con el encuadre [view] y [bw] × [bh] px, si
     * encaja sin interpolar: con la misma escala y las mismas pinceladas, a píxeles enteros y
     * cubriéndolo entero. Si no, null.
     */
    private fun resizeAt(map: MountainMap, geos: Geo, zone: Int, view: FloatArray, bw: Int, bh: Int): Offset? {
        val b = resize.bitmap ?: return null
        val s = view[2]
        if (resize.geo !== geos || resize.zone != zone || abs(resize.view[2] - s) > s * 1e-6f) return null
        if (resize.zoom != zoomFor(map, s)) return null
        val dx = (resize.view[0] - view[0]) * s
        val dy = (resize.view[1] - view[1]) * s
        val ix = Math.round(dx)
        val iy = Math.round(dy)
        if (abs(dx - ix) > 0.01f || abs(dy - iy) > 0.01f) return null
        if (ix > 0 || iy > 0 || ix + b.width < bw || iy + b.height < bh) return null
        return Offset(ix.toFloat(), iy.toFloat())
    }

    /** Pinta el fondo entero en [ds] con el encuadre de la cámara, sin guardarlo: para los tests. */
    internal fun drawLive(ds: DrawScope, map: MountainMap, geos: Geo, cam: Camera, zone: Int) = with(ds) {
        ensureScreen(size.width, size.height, cam.sy(map.plazaTop))
        camView[0] = cam.left
        camView[1] = cam.top
        camView[2] = cam.scale
        setView(camView)
        ensureWorld(map, geos)
        paint(map, zone, cam.reveal)
        plaza()
    }

    /**
     * El cuadro con el encuadre [view], la zona [zone], con o sin velo, entero o solo la montaña y con
     * el margen desvanecido o no: el que ya está o, si no, uno nuevo, pintado en el que lleva más sin
     * usarse (mejor si ya tiene el tamaño, para no crear otro bitmap), nunca en uno de los que se usan
     * en este frame. Si en este frame ya se ha pintado uno, nada: se pinta en el siguiente. Un cuadro
     * entero se hace, si se puede, con la montaña ya pintada para ese encuadre, el cielo y la luz.
     */
    private fun layer(
        ds: DrawScope, map: MountainMap, geos: Geo, view: FloatArray, zone: Int,
        revealed: Boolean, whole: Boolean, feathered: Boolean,
    ): Layer? {
        val m = if (whole) 0 else margin
        val bw = ceil(ds.size.width).toInt() + 2 * m
        val bh = ceil(ds.size.height).toInt() + 2 * m
        var pick: Layer? = null
        var pickFits = false
        for (l in layers) {
            val b = l.bitmap
            val fits = b != null && b.width == bw && b.height == bh
            if (fits && l.geo === geos && l.revealed == revealed && l.whole == whole && l.feathered == feathered &&
                l.zone == zone && sameView(l.view, view)
            ) {
                l.lastUse = uses
                return l
            }
        }
        if (paintedNow) return null
        paintedNow = true
        // La montaña de este encuadre, si ya está pintada: al parar, la de donde se ha parado; al acabar
        // de cambiar de alto, la de los dos altos del panel. [readyAt]: dónde va en el cuadro entero.
        var ready: ImageBitmap? = null
        var readyAt = Offset.Zero
        if (whole) {
            for (l in layers) {
                val b = l.bitmap ?: continue
                if (!l.whole && !l.revealed && l.geo === geos && l.zone == zone && sameView(l.view, view) &&
                    b.width == bw + 2 * margin && b.height == bh + 2 * margin
                ) {
                    ready = b
                    readyAt = Offset(-margin.toFloat(), -margin.toFloat())
                    l.lastUse = uses
                }
            }
            if (ready == null) {
                resizeAt(map, geos, zone, view, bw, bh)?.let {
                    ready = resize.bitmap
                    readyAt = it
                }
            }
        }
        for (l in layers) {
            val b = l.bitmap
            val fits = b != null && b.width == bw && b.height == bh
            if (l.lastUse == uses) continue
            if (pick == null || (fits && !pickFits) || (fits == pickFits && l.lastUse < pick.lastUse)) {
                pick = l
                pickFits = fits
            }
        }
        val l = pick!!
        var b = l.bitmap
        if (b == null || !pickFits) b = ImageBitmap(bw, bh).also { l.bitmap = it }
        val mountain = ready
        if (mountain == null) {
            setView(view, m)
            ensureWorld(map, geos)
        }
        layerScope.draw(Density(density), LayoutDirection.Ltr, Canvas(b), Size(bw.toFloat(), bh.toFloat())) {
            if (mountain != null) {
                sky()
                drawImage(mountain, topLeft = readyAt)
                air()
                plaza()
            } else if (whole) {
                paint(map, zone, if (revealed) 1f else 0f)
                plaza()
            } else {
                drawRect(Color.Black, blendMode = BlendMode.Clear)
                mountain(map, zone, if (revealed) 1f else 0f)
                if (feathered) feather()
            }
        }
        l.geo = geos
        view.copyInto(l.view)
        l.zone = zone
        l.revealed = revealed
        l.whole = whole
        l.feathered = feathered
        l.margin = m
        l.lastUse = uses
        l.zoom = strokeZoom
        rebuilds++
        return l
    }

    /** Si dos encuadres son el mismo, a menos de una décima de píxel. */
    private fun sameView(a: FloatArray, b: FloatArray): Boolean =
        abs(a[2] - b[2]) <= b[2] * 1e-5f && abs(a[0] - b[0]) * b[2] < 0.1f && abs(a[1] - b[1]) * b[2] < 0.1f

    /**
     * Dibuja el cuadro [l] (si ya está) donde lo pone ahora la cámara, con su opacidad [alpha]. Con la
     * misma escala y a píxeles enteros (a menos de una décima), tal cual, sin interpolar.
     */
    private fun image(ds: DrawScope, l: Layer?, cam: Camera, alpha: Float) {
        if (l == null || alpha <= 0f) return
        val b = l.bitmap!!
        val k = cam.scale / l.view[2]
        val dx = (l.view[0] - cam.left) * cam.scale - l.margin * k
        val dy = (l.view[1] - cam.top) * cam.scale - l.margin * k
        val ix = Math.round(dx).toFloat()
        val iy = Math.round(dy).toFloat()
        if (abs(k - 1f) < 1e-5f && abs(dx - ix) < 0.1f && abs(dy - iy) < 0.1f) {
            ds.drawImage(b, topLeft = Offset(ix, iy), alpha = alpha)
        } else {
            ds.withTransform({
                translate(dx, dy)
                scale(k, k, Offset.Zero)
            }) { drawImage(b, alpha = alpha) }
        }
    }

    /** Pinta con el encuadre [view], corrido [m] px para dejar un margen arriba y a la izquierda. */
    private fun setView(view: FloatArray, m: Int = 0) {
        vLeft = view[0] - m / view[2]
        vTop = view[1] - m / view[2]
        vScale = view[2]
    }

    /** Desvanece el margen del cuadro: transparente en el borde, entero donde empieza el lienzo. */
    private fun DrawScope.feather() {
        val m = margin.toFloat()
        drawRect(featherLeft, Offset.Zero, Size(m, size.height), blendMode = BlendMode.DstIn)
        drawRect(featherRight, Offset(size.width - m, 0f), Size(m, size.height), blendMode = BlendMode.DstIn)
        drawRect(featherTop, Offset.Zero, Size(size.width, m), blendMode = BlendMode.DstIn)
        drawRect(featherBottom, Offset(0f, size.height - m), Size(size.width, m), blendMode = BlendMode.DstIn)
    }

    /**
     * Todo el fondo menos la plaza, de atrás adelante, con el encuadre puesto. [reveal]: cuánto se
     * levanta el velo (en la llegada a una estación).
     */
    private fun DrawScope.paint(map: MountainMap, zone: Int, reveal: Float) {
        sky()
        mountain(map, zone, reveal)
        air()
    }

    /** El cielo, quieto en la pantalla: el degradado, el sol y unas pinceladas de nube. */
    private fun DrawScope.sky() {
        drawRect(skyBrush)
        drawRect(glowBrush)
        for (k in wisps.indices) {
            drawPath(wisps[k], WISP_TONES[k / 2], alpha = WISP_ALPHA[k / 2], style = if (k % 2 == 0) wispThin else wispWide)
        }
    }

    /** La luz en el aire, quieta en la pantalla y sin tocar la plaza: el sol lo baña todo un poco. */
    private fun DrawScope.air() {
        clipRect(bottom = plazaY) {
            drawRect(washBrush)
            drawPath(rays, rayBrush)
            for (k in 0 until BOKEH) drawCircle(bokehBrush[k]!!, bokehR[k], Offset(bokehX[k], bokehY[k]))
        }
    }

    /** Lo que va con el mapa, de la lejanía a la colina del primer plano, con [reveal] como en [paint]. */
    private fun DrawScope.mountain(map: MountainMap, zone: Int, reveal: Float) {
        // La lejanía, con el borde deshecho: lo lejano no tiene filo.
        feathered(farPath, farBrush)
        for (k in behind.indices) {
            if (map.behind[k].fill == Fill.BACK) feathered(behind[k], backBrush) else shape(behind[k], map.behind[k].fill)
        }
        // La montaña: nieve, sombras, borde coral, pinceladas, luz de borde y destellos.
        drawPath(mountainPath, snowBrush)
        for (k in onMountain.indices) shape(onMountain[k], map.onMountain[k].fill)
        drawPath(mountainPath, grainBrush)
        terminator(mountainPath, mountainShade)
        // Las pinceladas, en lo abierto: bajo el velo la montaña queda lisa, como lo lejano (en la
        // llegada a una estación, mientras se levanta el velo, se ven también arriba).
        val fogY = map.fogLimitY(zone)
        if (fogY > 0f) {
            val edge = sy(fogY) - dp(FOG_BAND_DP) / 2f
            clipRect(top = edge) { brushStrokes(0, mountainPath, mountainShade, 1f) }
            if (reveal > 0f) clipRect(bottom = edge) { brushStrokes(0, mountainPath, mountainShade, reveal) }
        } else {
            brushStrokes(0, mountainPath, mountainShade, 1f)
        }
        drawPath(rimLit, Palette.SunGlow, alpha = 0.28f, style = rimBloom)
        drawPath(rimLit, Palette.Rim, alpha = 0.5f, style = rimGlow)
        drawPath(rimLit, Palette.Rim, style = rimCore)
        drawPath(rimShade, Palette.Snow, alpha = 0.55f, style = rimFine)
        drawPath(sparkGlow, Palette.Rim, alpha = 0.35f)
        drawPath(sparkStar, Palette.Sparkle)
        pines(0)
        fog(map, zone, reveal)
        // La colina del primer plano, que el velo nunca cubre.
        for (k in front.indices) shape(front[k], map.front[k].fill)
        drawPath(hillBody, grainBrush)
        terminator(hillBody, hillShade)
        brushStrokes(1, hillBody, hillShade, 1f)
        pines(1)
    }

    /**
     * La plaza, más cálida del lado del sol, con el borde de nieve (y su filo al sol) y su sombra suave,
     * y el paseo.
     */
    private fun DrawScope.plaza() {
        val below = Size(size.width, size.height - plazaY)
        drawRect(plazaBrush, Offset(0f, plazaY), below)
        drawRect(plazaLight, Offset(0f, plazaY), below)
        drawRect(bankBrush, Offset(0f, plazaY + dp(1f)), Size(size.width, dp(BANK_SHADOW_DP)))
        drawRect(Palette.SnowLow, Offset(0f, plazaY - dp(2f)), Size(size.width, dp(4f)))
        drawLine(Palette.Rim, Offset(0f, plazaY - dp(1.5f)), Offset(size.width, plazaY - dp(1.5f)), dp(1f), alpha = BANK_RIM_ALPHA)
        val walk = plazaY + dp(Layout.WALK_DP)
        drawLine(Palette.Walkway, Offset(0f, walk), Offset(size.width, walk), dp(MountainRenderer.WALKWAY_DP))
    }

    /** Una forma del relieve con su relleno (el lago y el glaciar, con su orilla). */
    private fun DrawScope.shape(path: Path, fill: Fill) {
        when (fill) {
            Fill.BACK -> drawPath(path, backBrush)
            Fill.SNOW -> drawPath(path, snowBrush)
            Fill.SHADOW -> drawPath(path, shadeBrush)
            Fill.ICE -> {
                drawPath(path, Palette.Ice)
                drawPath(path, Palette.LakeEdge, alpha = 0.6f, style = iceEdge)
            }
            Fill.LAKE -> {
                drawPath(path, Palette.Lake)
                drawPath(path, Palette.LakeEdge, style = lakeEdge)
            }
        }
    }

    /** Una forma lejana, rellena con su degradado y con el borde deshecho hacia fuera. */
    private fun DrawScope.feathered(path: Path, brush: Brush) {
        drawPath(path, brush, alpha = 0.25f, style = featherWide)
        drawPath(path, brush, alpha = 0.5f, style = featherCore)
        drawPath(path, brush)
    }

    /**
     * El borde coral entre la luz y la sombra, por fuera de la sombra, sobre la nieve al sol: un
     * resplandor ancho y suave y, en el mismo borde, una línea más viva.
     */
    private fun DrawScope.terminator(body: Path, shade: Path) {
        if (shade.isEmpty) return
        clipPath(body) {
            clipPath(shade, ClipOp.Difference) {
                drawPath(shade, Palette.Terminator, alpha = 0.16f, style = terminatorGlow)
                drawPath(shade, Palette.Terminator, alpha = 0.26f, style = terminatorWide)
                drawPath(shade, Palette.Terminator, alpha = 0.55f, style = terminatorCore)
            }
        }
    }

    /**
     * Las pinceladas de la montaña ([at] 0) o de la colina (1): las cálidas al sol y las frías en la
     * sombra, con [fade] de su opacidad.
     */
    private fun DrawScope.brushStrokes(at: Int, body: Path, shade: Path, fade: Float) {
        clipPath(body) {
            clipPath(shade, ClipOp.Difference) {
                for (t in 0 until Brushwork.TONE_SHADE_DEEP) strokeTone(at, t, fade)
            }
            if (!shade.isEmpty) {
                clipPath(shade) {
                    for (t in Brushwork.TONE_SHADE_DEEP until Brushwork.TONES) strokeTone(at, t, fade)
                }
            }
        }
    }

    private fun DrawScope.strokeTone(at: Int, t: Int, fade: Float) {
        val a = toneAlpha[t] * fade
        drawPath(strokePaths[strokeIndex(at, t, false)], toneColor[t], alpha = a, style = thin)
        drawPath(strokePaths[strokeIndex(at, t, true)], toneColor[t], alpha = a, style = wide)
    }

    private fun strokeIndex(at: Int, tone: Int, isWide: Boolean) = (at * Brushwork.TONES + tone) * 2 + if (isWide) 1 else 0

    /** Velo sobre la parte de la montaña que aún no está abierta, con el borde de abajo difuminado. */
    private fun DrawScope.fog(map: MountainMap, zone: Int, reveal: Float) {
        val fogY = map.fogLimitY(zone)
        if (fogY <= 0f || reveal >= 1f) return
        val bottom = sy(fogY)
        val band = dp(FOG_BAND_DP)
        val alpha = 1f - reveal
        clipPath(mountainPath) {
            val solid = (bottom - band).coerceIn(0f, size.height)
            if (solid > 0f) drawRect(fog, Offset.Zero, Size(size.width, solid), alpha = alpha)
            if (bottom - band < size.height && bottom > 0f) {
                translate(0f, bottom - band) { drawRect(fogBrush, Offset.Zero, Size(size.width, band), alpha = alpha) }
            }
        }
    }

    /**
     * Los pinos de la colina ([f] 1) o los demás (0), a dos tonos: el lado del sol (a la izquierda)
     * más claro, con luz de borde, y su sombra en la nieve, abajo a la derecha.
     */
    private fun DrawScope.pines(f: Int) {
        if (!pineAny[f]) return
        drawPath(pineShadows[f], Palette.CastShadow, alpha = PINE_SHADOW_ALPHA)
        drawPath(pineTrunks[f], Palette.Trunk)
        drawPath(pineCrowns[f], Palette.PineShade)
        drawPath(pineLit[f], Palette.Pine)
        drawPath(pineRims[f], Palette.Rim, alpha = PINE_RIM_ALPHA, style = pineRim)
        drawPath(pineSnow[f], Palette.PineSnowShade)
        drawPath(pineSnowLit[f], Palette.PineSnow)
    }

    /** Lo que solo depende del tamaño del lienzo: el cielo, el sol, sus rayos y motas, y la plaza. */
    private fun ensureScreen(w: Float, h: Float, plazaTop: Float) {
        if (w == screenW && h == screenH && plazaTop == plazaY) return
        screenW = w
        screenH = h
        plazaY = plazaTop
        worldGeo = null
        skyBrush = Brush.verticalGradient(
            *Array(Palette.SKY_STOPS) { k ->
                val t = k / (Palette.SKY_STOPS - 1f)
                t to Palette.skyAt(t)
            },
            startY = 0f, endY = plazaTop,
        )
        val sun = Offset(w * SUN_X, -h * SUN_Y)
        val big = max(w, h)
        glowBrush = Brush.radialGradient(
            0f to Palette.SunGlow.copy(alpha = 0.9f), 0.4f to Palette.SunGlow.copy(alpha = 0.38f),
            1f to Palette.SunGlow.copy(alpha = 0f),
            center = sun, radius = w * 0.95f,
        )
        rayBrush = Brush.radialGradient(
            0f to Palette.SunGlow.copy(alpha = 0.16f), 0.3f to Palette.SunGlow.copy(alpha = 0.06f),
            0.6f to Palette.SunGlow.copy(alpha = 0f),
            center = sun, radius = big * 1.1f,
        )
        washBrush = Brush.radialGradient(
            0f to Palette.SunGlow.copy(alpha = 0.32f), 0.45f to Palette.SunGlow.copy(alpha = 0.12f),
            1f to Palette.SunGlow.copy(alpha = 0f),
            center = sun, radius = w * 0.85f,
        )
        rays.reset()
        for (k in RAY_ANGLES.indices) {
            val a = Math.toRadians(RAY_ANGLES[k].toDouble())
            val hw = Math.toRadians(RAY_HALF_WIDTHS[k].toDouble())
            val r = big * 1.5f
            rays.moveTo(sun.x, sun.y)
            rays.lineTo(sun.x + r * cos(a - hw).toFloat(), sun.y + r * sin(a - hw).toFloat())
            rays.lineTo(sun.x + r * cos(a + hw).toFloat(), sun.y + r * sin(a + hw).toFloat())
            rays.close()
        }
        val rnd = Random(Brushwork.SEED)
        for (p in wisps) p.reset()
        repeat(WISPS) {
            val tone = rnd.nextInt(WISP_TONES.size)
            val isWide = rnd.nextFloat() < 0.4f
            val p = wisps[tone * 2 + if (isWide) 1 else 0]
            val x0 = w * (-0.1f + rnd.nextFloat())
            val y0 = plazaTop * (0.28f + 0.5f * rnd.nextFloat())
            val len = dp(50f + 70f * rnd.nextFloat())
            val tilt = -0.07f + 0.1f * rnd.nextFloat()
            val bow = dp(-3f + 6f * rnd.nextFloat())
            p.moveTo(x0, y0)
            p.quadraticTo(x0 + len / 2f, y0 + len * tilt / 2f + bow, x0 + len, y0 + len * tilt)
        }
        for (k in 0 until BOKEH) {
            val u = rnd.nextFloat()
            val v = rnd.nextFloat()
            bokehX[k] = w * 0.6f * u * u
            bokehY[k] = plazaTop * 0.42f * v * v + dp(4f)
            bokehR[k] = dp(1.5f + 5f * rnd.nextFloat())
            val a = 0.3f + 0.7f * rnd.nextFloat()
            bokehBrush[k] = Brush.radialGradient(
                0f to Palette.Sparkle.copy(alpha = 0.42f * a), 0.6f to Palette.Sparkle.copy(alpha = 0.22f * a),
                1f to Palette.Sparkle.copy(alpha = 0f),
                center = Offset(bokehX[k], bokehY[k]), radius = bokehR[k],
            )
        }
        plazaBrush = Brush.verticalGradient(
            listOf(Palette.SnowLow, Palette.Plaza), startY = plazaTop, endY = plazaTop + dp(Layout.WALK_DP),
        )
        plazaLight = Brush.horizontalGradient(
            0f to Palette.Rim.copy(alpha = PLAZA_LIGHT_ALPHA), 0.7f to Palette.Rim.copy(alpha = 0f), startX = 0f, endX = w,
        )
        val m = margin.toFloat()
        val fw = ceil(w) + 2f * m
        val fh = ceil(h) + 2f * m
        val fade = listOf(Color.Transparent, Color.Black)
        featherLeft = Brush.horizontalGradient(fade, startX = 0f, endX = m)
        featherRight = Brush.horizontalGradient(fade, startX = fw, endX = fw - m)
        featherTop = Brush.verticalGradient(fade, startY = 0f, endY = m)
        featherBottom = Brush.verticalGradient(fade, startY = fh, endY = fh - m)
        bankBrush = Brush.verticalGradient(
            0f to Palette.BankShadow, 0.35f to Palette.BankShade, 1f to Palette.Plaza.copy(alpha = 0f),
            startY = plazaTop + dp(1f), endY = plazaTop + dp(1f + BANK_SHADOW_DP),
        )
    }

    /**
     * Cuánto crecen las pinceladas con la escala [scale] en este lienzo: según el zoom respecto a la
     * montaña entera en este lienzo (como en [Camera.fit]).
     */
    private fun zoomFor(map: MountainMap, scale: Float): Float {
        val full = map.fullView()
        val plazaPx = min(Layout.PLAZA_DP * density, screenH / 2f)
        val fullScale = min(screenW / (full[2] - full[0]), (screenH - plazaPx) / (map.plazaTop - full[1]))
        return sqrt(scale / fullScale).coerceIn(1f, MAX_STROKE_ZOOM)
    }

    /**
     * Lo que depende de la cámara: los trazados del relieve, la cresta, las pinceladas, los destellos y
     * los pinos, y dónde van los degradados. Solo si se ha movido la cámara o ha cambiado la estación.
     */
    private fun ensureWorld(map: MountainMap, geos: Geo) {
        if (geos === worldGeo && vLeft == worldView[0] && vTop == worldView[1] && vScale == worldView[2]) return
        if (geos !== worldGeo) {
            behind = Array(map.behind.size) { Path() }
            onMountain = Array(map.onMountain.size) { Path() }
            front = Array(map.front.size) { Path() }
            work = Brushwork.of(map)
        }
        worldGeo = geos
        worldView[0] = vLeft
        worldView[1] = vTop
        worldView[2] = vScale
        strokeZoom = zoomFor(map, vScale)
        farPath.reset()
        for (k in 0 until FAR_RANGE.size / 2) {
            val x = sx(FAR_RANGE[2 * k])
            val y = sy(FAR_RANGE[2 * k + 1])
            if (k == 0) farPath.moveTo(x, y) else farPath.lineTo(x, y)
        }
        farPath.close()
        polygon(mountainPath, map.mountain)
        for (k in behind.indices) polygon(behind[k], map.behind[k].points)
        for (k in onMountain.indices) polygon(onMountain[k], map.onMountain[k].points)
        for (k in front.indices) polygon(front[k], map.front[k].points)
        mountainShade.reset()
        for (k in onMountain.indices) if (map.onMountain[k].fill == Fill.SHADOW) mountainShade.addPath(onMountain[k])
        hillBody.reset()
        hillShade.reset()
        for (k in front.indices) {
            when (map.front[k].fill) {
                Fill.SHADOW -> hillShade.addPath(front[k])
                Fill.SNOW -> hillBody.addPath(front[k])
                else -> Unit
            }
        }
        crest(map.mountain)
        strokes()
        sparkles()
        pinePaths(map, geos)
        // Los degradados, de lo más alto de cada cosa a la plaza.
        val plaza = sy(map.plazaTop)
        place(farShader, sy(FAR_TOP), plaza)
        place(backShader, sy(map.behind.minOfOrNull { s -> s.points.minOf { it.y } } ?: 0f), plaza)
        val top = sy(map.mountain.minOf { it.y })
        place(snowShader, top, plaza)
        place(shadeShader, top, plaza)
        // En píxeles enteros: así no hay que interpolar la textura, que cuesta el triple.
        grainMatrix.setTranslate(Math.round(sx(0f)).toFloat(), Math.round(sy(0f)).toFloat())
        grainShader.setLocalMatrix(grainMatrix)
    }

    /** Coloca un degradado vertical hecho de 0 a 1 entre [y0] y [y1] (px). */
    private fun place(shader: Shader, y0: Float, y1: Float) {
        matrix.setScale(1f, max(1f, y1 - y0))
        matrix.postTranslate(0f, y0)
        shader.setLocalMatrix(matrix)
    }

    /**
     * La cresta de la montaña (sin sus dos lados de abajo), por tramos: los que miran al sol, con la
     * luz de borde; los demás, con un filo de luz fino.
     */
    private fun crest(pts: List<P>) {
        rimLit.reset()
        rimShade.reset()
        var litOpen = false
        var shadeOpen = false
        for (k in 1 until pts.size - 2) {
            val a = pts[k]
            val b = pts[k + 1]
            val dx = b.x - a.x
            val dy = b.y - a.y
            val len = sqrt(dx * dx + dy * dy)
            if (len < 1e-6f) continue
            // La normal de fuera (hacia arriba) contra la dirección del sol (arriba a la izquierda).
            val facing = (dy * LIGHT_X - dx * LIGHT_Y) / len
            val ax = sx(a.x)
            val ay = sy(a.y)
            val bx = sx(b.x)
            val by = sy(b.y)
            if (facing > LIT_FACING) {
                if (!litOpen) rimLit.moveTo(ax, ay)
                rimLit.lineTo(bx, by)
                litOpen = true
                shadeOpen = false
            } else {
                if (!shadeOpen) rimShade.moveTo(ax, ay)
                rimShade.lineTo(bx, by)
                shadeOpen = true
                litOpen = false
            }
        }
    }

    /** Las pinceladas en píxeles, cada una en el trazado de su sitio, su tono y su grosor. */
    private fun strokes() {
        for (p in strokePaths) p.reset()
        val w = work ?: return
        val z = dp(strokeZoom)
        for (i in 0 until w.count) {
            val cx = sx(w.x[i]) + w.dx[i] * z
            val cy = sy(w.y[i]) + w.dy[i] * z
            val half = w.lengthDp[i] * z / 2f
            val ux = cos(w.angle[i]) * half
            val uy = sin(w.angle[i]) * half
            val p = strokePaths[strokeIndex(if (w.onHill[i]) 1 else 0, w.tone[i], w.wide[i])]
            p.moveTo(cx - ux, cy - uy)
            p.lineTo(cx + ux, cy + uy)
        }
    }

    /** Los destellos: una estrella de cuatro puntas finas, más alta que ancha, con un halo dorado. */
    private fun sparkles() {
        sparkStar.reset()
        sparkGlow.reset()
        val w = work ?: return
        for (i in 0 until w.sparkles) {
            val cx = sx(w.sparkX[i])
            val cy = sy(w.sparkY[i])
            val s = w.sparkSize[i] * dp(1f)
            val r = 2.2f * s
            sparkGlow.asAndroidPath().addOval(cx - r, cy - r, cx + r, cy + r, android.graphics.Path.Direction.CW)
            val waist = 0.55f * s
            sparkStar.moveTo(cx, cy - 4.2f * s)
            sparkStar.lineTo(cx + waist, cy - waist)
            sparkStar.lineTo(cx + 3f * s, cy)
            sparkStar.lineTo(cx + waist, cy + waist)
            sparkStar.lineTo(cx, cy + 4.2f * s)
            sparkStar.lineTo(cx - waist, cy + waist)
            sparkStar.lineTo(cx - 3f * s, cy)
            sparkStar.lineTo(cx - waist, cy - waist)
            sparkStar.close()
        }
    }

    /**
     * Los pinos: un tronco corto, dos pisos de copa y nieve en la punta y bajo el piso de arriba, con
     * el pie en su punto, y su sombra. En siete trazados por grupo (ver [pines]).
     */
    private fun pinePaths(map: MountainMap, geos: Geo) {
        for (f in 0..1) {
            pineShadows[f].reset()
            pineTrunks[f].reset()
            pineCrowns[f].reset()
            pineLit[f].reset()
            pineRims[f].reset()
            pineSnow[f].reset()
            pineSnowLit[f].reset()
            pineAny[f] = false
        }
        val pines = map.pines
        for (k in pines.indices) {
            val f = if (geos.pineInFront[k]) 1 else 0
            pineAny[f] = true
            val x = sx(pines[k].x)
            val y = sy(pines[k].y)
            val sc = Layout.pineScale(k)
            val hw = dp(Layout.PINE_W_DP / 2f) * sc
            val h = dp(Layout.PINE_H_DP) * sc
            val trunk = h * Layout.PINE_TRUNK
            val tw = dp(0.7f) * sc
            val trunkTop = y - trunk - dp(0.5f)
            // La sombra, en la nieve: el sol está arriba a la izquierda. No sale de lo que ocupa el pino.
            pineShadows[f].asAndroidPath().addOval(
                x - hw * Layout.PINE_SHADOW_LEFT, y - h * Layout.PINE_SHADOW_DOWN, x + hw, y + h * Layout.PINE_SHADOW_DOWN,
                android.graphics.Path.Direction.CW,
            )
            pineTrunks[f].apply {
                moveTo(x - tw, trunkTop)
                lineTo(x + tw, trunkTop)
                lineTo(x + tw, y)
                lineTo(x - tw, y)
                close()
            }
            crown(f, x, y - h * Layout.PINE_LOW_TOP, hw, y - trunk)
            crown(f, x, y - h, hw * Layout.PINE_UP_W, y - h * Layout.PINE_UP_BASE)
            for (c in 0..1) {
                val top = y - h * Layout.pineSnowTop(c)
                val half = hw * Layout.pineSnowHalf(c)
                val base = top + h * Layout.pineSnowHeight(c)
                triangle(pineSnow[f], x, top, half, base)
                litSide(pineSnowLit[f], x, top, half, base)
            }
        }
    }

    /**
     * Un piso de copa: el triángulo entero (en sombra), su lado al sol y, en el borde de la izquierda,
     * de un tercio de la altura a la punta, la luz de borde.
     */
    private fun crown(f: Int, x: Float, top: Float, half: Float, baseY: Float) {
        triangle(pineCrowns[f], x, top, half, baseY)
        litSide(pineLit[f], x, top, half, baseY)
        pineRims[f].moveTo(x - half * 0.67f, baseY - (baseY - top) * 0.33f)
        pineRims[f].lineTo(x - half * 0.06f, top + (baseY - top) * 0.06f)
    }

    /** El lado al sol de un triángulo como el de [triangle]: de la punta a la base, algo más de la mitad. */
    private fun litSide(p: Path, x: Float, top: Float, half: Float, baseY: Float) {
        p.moveTo(x - half, baseY)
        p.lineTo(x + half * PINE_LIT_SPLIT, baseY)
        p.lineTo(x, top)
        p.close()
    }

    /** Un triángulo con la punta en ([x], [top]) y la base horizontal en [baseY], de medio ancho [half]. */
    private fun triangle(p: Path, x: Float, top: Float, half: Float, baseY: Float) {
        p.moveTo(x - half, baseY)
        p.lineTo(x + half, baseY)
        p.lineTo(x, top)
        p.close()
    }

    private fun polygon(p: Path, pts: List<P>) {
        p.reset()
        for (k in pts.indices) {
            val pt = pts[k]
            val x = sx(pt.x)
            val y = sy(pt.y)
            if (k == 0) p.moveTo(x, y) else p.lineTo(x, y)
        }
        p.close()
    }

    companion object {
        const val FOG_BAND_DP = 40f
        /** Lo opaco del velo de las zonas cerradas. */
        const val FOG_ALPHA = 0.62f
        /** Alto de la sombra suave del borde de nieve sobre la plaza (dp). */
        const val BANK_SHADOW_DP = 9f
        /** Lo que se ve el filo al sol del borde de nieve y la luz cálida de la plaza, del lado del sol. */
        private const val BANK_RIM_ALPHA = 0.6f
        private const val PLAZA_LIGHT_ALPHA = 0.2f
        /** El sol, arriba a la izquierda y algo por encima del lienzo (partes del ancho y del alto). */
        const val SUN_X = 0.08f
        const val SUN_Y = 0.04f
        /** De dónde viene la luz (hacia el sol): arriba a la izquierda. */
        const val LIGHT_X = -0.6f
        const val LIGHT_Y = -0.8f
        /** Un tramo de cresta mira al sol si su normal se acerca a él más que esto. */
        const val LIT_FACING = 0.3f
        /** Rayos de luz: su dirección (grados desde la horizontal, hacia abajo) y su medio ancho. */
        private val RAY_ANGLES = floatArrayOf(24f, 37f, 50f, 63f, 76f)
        private val RAY_HALF_WIDTHS = floatArrayOf(2.2f, 3.4f, 1.6f, 2.8f, 1.8f)
        /** Pinceladas de nube en el cielo: cuántas, sus tonos y lo opacas que son. */
        private const val WISPS = 9
        private val WISP_TONES = arrayOf(Palette.SunGlow, Palette.Snow, Palette.SkyLow)
        private val WISP_ALPHA = floatArrayOf(0.32f, 0.22f, 0.35f)
        /** El margen de montaña alrededor de los cuadros de la cámara en marcha, en dp. */
        const val MARGIN_DP = 32f
        /** Frames con el mismo tamaño para dar por acabado un cambio de alto del lienzo. */
        const val CALM_FRAMES = 3
        /** Lo que la montaña de los dos altos del panel llega más arriba de lo justo (dp): por el redondeo. */
        const val RESIZE_SLACK_DP = 2f
        /** Lo más que crecen las pinceladas con el zoom. */
        const val MAX_STROKE_ZOOM = 1.6f
        /** Los pinos: hasta dónde llega su lado al sol en la base (de -1 a 1), su luz de borde y su sombra. */
        const val PINE_LIT_SPLIT = 0.12f
        private const val PINE_RIM_ALPHA = 0.8f
        private const val PINE_SHADOW_ALPHA = 0.26f
        /** Motas de luz cerca del sol. */
        const val BOKEH = 10

        /**
         * La cordillera lejana, en coordenadas del mapa (x, y): las mismas en las dos estaciones,
         * más ancha que el mapa por los lados y hasta debajo de la plaza.
         */
        private val FAR_RANGE = floatArrayOf(
            -0.4f, 1.3f, -0.4f, 0.42f, -0.15f, 0.30f, 0.05f, 0.38f, 0.2f, 0.25f, 0.36f, 0.34f, 0.5f, 0.2f,
            0.64f, 0.31f, 0.78f, 0.19f, 0.92f, 0.30f, 1.1f, 0.22f, 1.4f, 0.36f, 1.4f, 1.3f,
        )
        private const val FAR_TOP = 0.19f

        /** La textura de pincel: su lado (px), sus dos rejillas de ruido y lo opaca que llega a ser. */
        private const val GRAIN_PX = 128
        private const val GRAIN_COLS = 6
        private const val GRAIN_ROWS = 24
        private const val GRAIN_FINE = 24
        private const val GRAIN_ALPHA = 0.22f

        /**
         * La textura de pincel: [GRAIN_PX] × [GRAIN_PX] px que se repiten, de un ruido de valor de
         * semilla fija (siempre la misma): trazos horizontales largos y un grano fino, en el tono de la
         * sombra y casi transparentes. Se hace una vez.
         */
        private val grain: ImageBitmap by lazy {
            val n = GRAIN_PX
            val rnd = Random(Brushwork.SEED + 1)
            val long = FloatArray(GRAIN_COLS * GRAIN_ROWS) { rnd.nextFloat() }
            val fine = FloatArray(GRAIN_FINE * GRAIN_FINE) { rnd.nextFloat() }
            val c = Palette.MountainShadow
            val rgb = ((c.red * 255).toInt() shl 16) or ((c.green * 255).toInt() shl 8) or (c.blue * 255).toInt()
            val px = IntArray(n * n)
            for (y in 0 until n) {
                for (x in 0 until n) {
                    val stroke = noise(long, GRAIN_COLS, GRAIN_ROWS, x * GRAIN_COLS / n.toFloat(), y * GRAIN_ROWS / n.toFloat())
                    val f = noise(fine, GRAIN_FINE, GRAIN_FINE, x * GRAIN_FINE / n.toFloat(), y * GRAIN_FINE / n.toFloat())
                    val v = (0.55f * stroke + 0.3f * f + 0.15f * rnd.nextFloat() - 0.45f).coerceIn(0f, 1f)
                    val a = (v * GRAIN_ALPHA * 255).toInt().coerceIn(0, 255)
                    px[y * n + x] = (a shl 24) or rgb
                }
            }
            ImageBitmap(n, n).also { it.asAndroidBitmap().setPixels(px, 0, n, 0, 0, n, n) }
        }

        /** Ruido de valor suave en [u], [v] sobre una rejilla [g] de [w] × [h] que se repite. */
        private fun noise(g: FloatArray, w: Int, h: Int, u: Float, v: Float): Float {
            val x0 = u.toInt()
            val y0 = v.toInt()
            val fx = u - x0
            val fy = v - y0
            val sx = fx * fx * (3 - 2 * fx)
            val sy = fy * fy * (3 - 2 * fy)
            fun at(x: Int, y: Int) = g[(y % h) * w + (x % w)]
            val a = at(x0, y0) + (at(x0 + 1, y0) - at(x0, y0)) * sx
            val b = at(x0, y0 + 1) + (at(x0 + 1, y0 + 1) - at(x0, y0 + 1)) * sx
            return a + (b - a) * sy
        }

        /** Un degradado vertical de 0 a 1 (luego se coloca con su matriz). */
        private fun vertical(colors: List<Color>, stops: List<Float>? = null): Shader =
            LinearGradientShader(Offset.Zero, Offset(0f, 1f), colors, stops)
    }
}
