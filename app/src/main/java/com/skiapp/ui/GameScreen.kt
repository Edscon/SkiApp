package com.skiapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.skiapp.engine.Fmt
import com.skiapp.render.Palette
import com.skiapp.render.Selection
import com.skiapp.ui.theme.Tabular

@Composable
fun GameScreen(vm: GameViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val eco by vm.economy.collectAsStateWithLifecycle()
    var selection by remember { mutableStateOf<Selection?>(null) }

    Box(Modifier.fillMaxSize().background(Palette.Sky)) {
        MountainView(
            state = state,
            eco = eco,
            selection = selection,
            onTicketTap = vm::tapTicket,
            onSelect = { selection = if (selection == it) null else it },
            modifier = Modifier.fillMaxSize(),
        )
        Text(
            text = Fmt.money(state.money),
            style = MaterialTheme.typography.headlineMedium.merge(Tabular),
            fontWeight = FontWeight.Bold,
            color = Palette.Ink,
            modifier = Modifier.statusBarsPadding().padding(16.dp),
        )
    }
}
