package com.skiapp.ui

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.skiapp.R
import com.skiapp.engine.Bottleneck
import com.skiapp.engine.BuyMode
import com.skiapp.engine.Economy
import com.skiapp.engine.GameState
import com.skiapp.engine.OfflineReport
import com.skiapp.render.Palette
import com.skiapp.render.Selection
import com.skiapp.render.SkierSim

/** Pantalla conectada al ViewModel. Hasta que se lee la partida guardada solo se ve el cielo. */
@Composable
fun GameRoute(vm: GameViewModel) {
    val ready by vm.ready.collectAsStateWithLifecycle()
    if (!ready) {
        Box(Modifier.fillMaxSize().background(Palette.Sky))
        return
    }
    val state by vm.state.collectAsStateWithLifecycle()
    val eco by vm.economy.collectAsStateWithLifecycle()
    val offline by vm.offline.collectAsStateWithLifecycle()
    val generation by vm.generation.collectAsStateWithLifecycle()
    // Al reiniciar, la pantalla se crea de nuevo: simulación, cámara y pestañas desde cero.
    key(generation) {
        GameScreen(state, eco, vm, offline = offline)
    }
}

/**
 * Pantalla del juego, sin estado propio del juego: arriba el HUD, en medio la montaña (con el
 * aviso de cuello de botella) y abajo el panel de compras plegable. Tocar un remonte, una pista,
 * un edificio o el cartel de la zona siguiente abre su ficha.
 */
@Composable
fun GameScreen(
    state: GameState,
    eco: Economy,
    actions: GameActions,
    prewarmSeconds: Float = 150f,
    initialTab: ShopTab = ShopTab.FLOW,
    initialSelection: Selection? = null,
    offline: OfflineReport? = null,
) {
    var tab by rememberSaveable { mutableStateOf(initialTab) }
    var expanded by rememberSaveable { mutableStateOf(true) }
    var mode by rememberSaveable { mutableStateOf(BuyMode.ONE) }
    var selection by remember { mutableStateOf(initialSelection) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    val sim = remember { SkierSim() }
    val view = LocalView.current
    val onBought = {
        if (state.vibration) {
            val effect = if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY
            view.performHapticFeedback(effect)
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(Palette.Sky)) {
        // La lista ocupa una altura fija: cambiar de pestaña no mueve la montaña.
        val contentHeight = (maxHeight * 0.38f).coerceIn(200.dp, 340.dp)
        Column(Modifier.fillMaxSize()) {
            Hud(state, eco, Modifier.statusBarsPadding()) {
                IconButton(onClick = { showSettings = true }) {
                    Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.settings), tint = Palette.Muted)
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                MountainView(
                    state = state,
                    eco = eco,
                    selection = selection,
                    onTicketTap = actions::tapTicket,
                    onSelect = { selection = it },
                    modifier = Modifier.fillMaxSize(),
                    prewarmSeconds = prewarmSeconds,
                    sim = sim,
                )
                BottleneckChip(
                    bottleneck = eco.bottleneck,
                    onOpen = {
                        tab = it
                        expanded = true
                    },
                    modifier = Modifier.align(Alignment.TopEnd).padding(top = 4.dp, end = 8.dp),
                )
            }
            ShopPanel(
                state = state,
                eco = eco,
                tab = tab,
                onTab = { tab = it },
                expanded = expanded,
                onExpandedChange = { expanded = it },
                mode = mode,
                onMode = { mode = it },
                contentHeight = contentHeight,
                actions = actions,
                onBought = onBought,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    val shown = selection
    if (shown != null && shown != Selection.TicketOffice) {
        DetailSheet(shown, state, eco, sim, actions, onBought, onDismiss = { selection = null })
    }
    if (showSettings) {
        SettingsDialog(
            state = state,
            onVibration = actions::setVibration,
            onReset = {
                showSettings = false
                actions.resetGame()
            },
            onDismiss = { showSettings = false },
        )
    }
    if (offline != null) OfflineDialog(offline, onDismiss = actions::dismissOffline)
}

/**
 * Aviso «Cuello de botella: Remontes / Pistas» sobre la montaña, con icono y texto (no solo
 * color). Al tocarlo abre la pestaña que lo arregla.
 */
@Composable
private fun BottleneckChip(bottleneck: Bottleneck, onOpen: (ShopTab) -> Unit, modifier: Modifier = Modifier) {
    // Último aviso mostrado: mientras se desvanece, el texto no cambia.
    val last = remember { arrayOf(Bottleneck.LIFTS) }
    if (bottleneck != Bottleneck.NONE) last[0] = bottleneck
    val lifts = last[0] == Bottleneck.LIFTS
    AnimatedVisibility(
        visible = bottleneck != Bottleneck.NONE,
        enter = fadeIn(tween(200)) + scaleIn(tween(200), initialScale = 0.9f),
        exit = fadeOut(tween(200)),
        modifier = modifier,
    ) {
        AssistChip(
            onClick = { onOpen(if (lifts) ShopTab.LIFTS else ShopTab.SLOPES) },
            label = {
                Text(
                    stringResource(if (lifts) R.string.bottleneck_lifts else R.string.bottleneck_slopes),
                    fontWeight = FontWeight.SemiBold,
                )
            },
            leadingIcon = {
                Icon(
                    Icons.Filled.Warning,
                    contentDescription = null,
                    tint = Palette.Alert,
                    modifier = Modifier.size(AssistChipDefaults.IconSize),
                )
            },
            shape = CircleShape,
            colors = AssistChipDefaults.assistChipColors(containerColor = Color.White, labelColor = Palette.Ink),
            border = BorderStroke(1.dp, Palette.Alert.copy(alpha = 0.55f)),
            elevation = AssistChipDefaults.assistChipElevation(elevation = 2.dp),
        )
    }
}
