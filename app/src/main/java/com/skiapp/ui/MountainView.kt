package com.skiapp.ui

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.Canvas
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tracing.trace
import com.skiapp.R
import com.skiapp.data.Stations
import com.skiapp.engine.Economy
import com.skiapp.engine.Fmt
import com.skiapp.engine.GameState
import com.skiapp.render.Camera
import com.skiapp.render.Floater
import com.skiapp.render.MountainRenderer
import com.skiapp.render.Palette
import com.skiapp.render.SceneIcons
import com.skiapp.render.SceneUi
import com.skiapp.render.Selection
import com.skiapp.render.SkierSim

/**
 * La montaña: Canvas redibujado en cada frame (withFrameNanos). La simulación de puntos avanza
 * en el bucle de frames; Compose solo se recompone cuando cambia el estado del juego.
 * [sim] puede crearse fuera para que otras piezas (la ficha de un remonte) lean su cola.
 * Con [intro], la cámara hace la llegada a una estación recién estrenada. La leyenda de los puntos,
 * el cartel de la zona y las insignias «+k» no pisan [legendAvoid] (el chip de cuello de botella, en
 * px de la montaña). [panelRoom]: lo que crece o encoge la montaña al plegar o desplegar el panel de
 * compras; con eso, mientras el panel se mueve no se repinta el fondo.
 */
@Composable
fun MountainView(
    state: GameState,
    eco: Economy,
    selection: Selection?,
    onTicketTap: () -> Double,
    onSelect: (Selection) -> Unit,
    modifier: Modifier = Modifier,
    prewarmSeconds: Float = 150f,
    sim: SkierSim = remember { SkierSim(state.station) },
    intro: Boolean = false,
    legendAvoid: Rect = Rect.Zero,
    panelRoom: Dp = 0.dp,
) {
    val density = LocalDensity.current.density
    val renderer = remember(density) { MountainRenderer(density) }
    val camera = remember { Camera(state.station.map, state.zone, intro) }
    val ui = remember { SceneUi() }
    val floaters = remember { Array(16) { Floater() } }
    // La letra de la montaña (la leyenda de los puntos, el cartel de la zona, las insignias «+k» y el
    // «+5 €») llega como mucho a 1,15×, como la del HUD: más grande, tapa la escena.
    val textMeasurer = rememberCappedTextMeasurer(cacheSize = 48)
    val icons = rememberSceneIcons()
    val view = LocalView.current
    val resources = LocalResources.current
    val currentOnTicketTap by rememberUpdatedState(onTicketTap)
    val currentOnSelect by rememberUpdatedState(onSelect)

    val st = state.station
    val nextZone = state.zone + 1
    val zoneLabel = if (nextZone <= st.lastZone) {
        stringResource(
            R.string.zone_label,
            stringResource(ContentNames.zone(st, nextZone)),
            Fmt.money(st.zone(nextZone).unlockCost),
        )
    } else null
    ui.state = state
    ui.eco = eco
    ui.selection = selection
    ui.zoneLabel = zoneLabel
    ui.avoid = legendAvoid
    ui.room = panelRoom.value * density
    ui.legend = remember(resources) {
        { scale: Double ->
            val n = if (scale > Int.MAX_VALUE) Int.MAX_VALUE else scale.toInt()
            resources.getQuantityString(R.plurals.legend_dot, n, Fmt.whole(scale))
        }
    }
    val floatStyle = remember {
        TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Palette.AccentText)
    }
    val sellLabel = stringResource(R.string.a11y_sell)
    val mountainDescription = stringResource(R.string.a11y_mountain)

    // Tamaño del lienzo en un contenedor recordado: lo leen el bucle de frames y los toques.
    val canvasSize = remember { IntArray(2) }
    var frame by remember { mutableLongStateOf(0L) }

    fun worldPerDp(): Float {
        if (canvasSize[0] == 0 || canvasSize[1] == 0) return 0f
        camera.fit(canvasSize[0].toFloat(), canvasSize[1].toFloat(), density)
        return density / camera.scale
    }

    fun sell(screen: Offset?) {
        val value = currentOnTicketTap()
        val s = ui.state
        if (s != null && s.vibration) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        sim.spawnFromTap()
        ui.lastTapTime = sim.time
        val f = floaters.firstOrNull { !it.active } ?: floaters.minBy { it.start }
        val ticket = renderer.ticketCenter(camera, state.station.map)
        val at = screen ?: ticket
        f.active = true
        f.x = at.x
        f.y = ticket.y
        f.start = sim.time
        f.layout = textMeasurer.measure(resources.getString(R.string.floating_income, Fmt.money(value)), floatStyle)
    }

    LaunchedEffect(Unit) {
        var last = -1L
        var prewarmed = false
        while (true) {
            // Bucle de animación infinito (withFrameNanos con política de animaciones infinitas,
            // para que los tests puedan controlar el reloj).
            withInfiniteAnimationFrameNanos { now ->
                val s = ui.state
                val e = ui.eco
                if (s != null && e != null) {
                    sim.sync(s, e)
                    camera.target(s.zone)
                    val dt = if (last < 0) 0f else ((now - last) / 1e9f).coerceIn(0f, 0.1f)
                    camera.update(dt)
                    val wpd = worldPerDp()
                    if (wpd > 0f) {
                        // Las secciones de traza se ven en Perfetto o en el System Trace de Android
                        // Studio (ver «Rendimiento» en el README).
                        if (!prewarmed) {
                            trace("prewarm") { sim.prewarm(prewarmSeconds, wpd) }
                            prewarmed = true
                        }
                        trace("sim.step") { sim.step(dt, wpd) }
                    }
                }
                last = now
                frame = now
            }
        }
    }

    Canvas(
        modifier
            .clipToBounds()
            .onSizeChanged {
                canvasSize[0] = it.width
                canvasSize[1] = it.height
            }
            .semantics {
                contentDescription = mountainDescription
                customActions = listOf(CustomAccessibilityAction(sellLabel) { sell(null); true })
            }
            .pointerInput(Unit) {
                val downs = HashMap<PointerId, Pair<Offset, Long>>()
                val slop = 12f * density
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val s = ui.state ?: continue
                        for (c in event.changes) {
                            if (c.changedToDown()) {
                                // La Taquilla vende al apoyar el dedo: respuesta inmediata y multitáctil.
                                if (renderer.hitTest(c.position.x, c.position.y, camera, s) == Selection.TicketOffice) {
                                    c.consume()
                                    sell(c.position)
                                } else {
                                    downs[c.id] = c.position to c.uptimeMillis
                                }
                            } else if (c.changedToUp()) {
                                val d = downs.remove(c.id) ?: continue
                                val moved = (c.position - d.first).getDistance()
                                if (moved < slop && c.uptimeMillis - d.second < 600) {
                                    renderer.hitTest(c.position.x, c.position.y, camera, s)
                                        ?.takeIf { it != Selection.TicketOffice }
                                        ?.let { currentOnSelect(it) }
                                }
                            }
                        }
                    }
                }
            },
    ) {
        @Suppress("UNUSED_EXPRESSION")
        frame // Leer el frame invalida el dibujo en cada frame sin recomponer.
        trace("renderer.draw") { renderer.draw(this, camera, sim, ui, icons, textMeasurer, floaters) }
    }
}

@Composable
private fun rememberSceneIcons(): SceneIcons {
    val ticket = rememberVectorPainter(Icons.Filled.ConfirmationNumber)
    val lock = rememberVectorPainter(Icons.Filled.Lock)
    val unlock = rememberVectorPainter(Icons.Filled.LockOpen)
    // Los iconos de todas las estaciones (los ids no se repiten entre ellas).
    val services = Stations.all.flatMap { it.services }.distinctBy { it.id }
        .associate { it.id to rememberVectorPainter(ContentNames.serviceIcon(it.id)) }
    return remember(ticket, lock, unlock) { SceneIcons(ticket, lock, unlock, services) }
}
