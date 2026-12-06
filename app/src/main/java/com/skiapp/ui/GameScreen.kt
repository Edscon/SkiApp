package com.skiapp.ui

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.skiapp.engine.BuyMode
import com.skiapp.engine.Economy
import com.skiapp.engine.GameState
import com.skiapp.render.Palette
import com.skiapp.render.Selection

/** Pantalla conectada al ViewModel. */
@Composable
fun GameRoute(vm: GameViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val eco by vm.economy.collectAsStateWithLifecycle()
    GameScreen(state, eco, vm)
}

/**
 * Pantalla del juego, sin estado propio del juego: arriba el HUD, en medio la montaña y abajo
 * el panel de compras plegable.
 */
@Composable
fun GameScreen(
    state: GameState,
    eco: Economy,
    actions: GameActions,
    prewarmSeconds: Float = 150f,
    initialTab: ShopTab = ShopTab.FLOW,
) {
    var tab by rememberSaveable { mutableStateOf(initialTab) }
    var expanded by rememberSaveable { mutableStateOf(true) }
    var mode by rememberSaveable { mutableStateOf(BuyMode.ONE) }
    var selection by remember { mutableStateOf<Selection?>(null) }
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
            Hud(state, eco, Modifier.statusBarsPadding())
            MountainView(
                state = state,
                eco = eco,
                selection = selection,
                onTicketTap = actions::tapTicket,
                onSelect = { selection = if (selection == it) null else it },
                modifier = Modifier.weight(1f).fillMaxWidth(),
                prewarmSeconds = prewarmSeconds,
            )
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
}
