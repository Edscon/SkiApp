package com.skiapp.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.skiapp.R
import com.skiapp.engine.Economy
import com.skiapp.engine.Fmt
import com.skiapp.engine.GameState
import com.skiapp.render.Palette
import com.skiapp.ui.theme.Tabular

/** Barra superior: dinero en grande y, debajo, €/s, esquiadores/min y reputación. */
@Composable
fun Hud(
    state: GameState,
    eco: Economy,
    modifier: Modifier = Modifier,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    val money = Fmt.money(state.money)
    val moneyCd = stringResource(R.string.hud_money_cd, money)
    val rep = Fmt.oneDecimal(state.reputation)
    Column(modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = money,
                style = MaterialTheme.typography.headlineLarge.merge(Tabular),
                fontWeight = FontWeight.Bold,
                color = Palette.Ink,
                maxLines = 1,
                modifier = Modifier.weight(1f).semantics { contentDescription = moneyCd },
            )
            trailing()
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            HudStat(Icons.Filled.Payments, stringResource(R.string.hud_income, Fmt.compact(eco.incomePerSecond)))
            HudStat(Icons.Filled.Groups, stringResource(R.string.hud_skiers, Fmt.compact(eco.served)))
            HudStat(
                Icons.Filled.Star, rep, tint = Palette.Accent,
                description = stringResource(R.string.hud_reputation_cd, rep),
            )
        }
    }
}

@Composable
private fun HudStat(icon: ImageVector, text: String, tint: Color = Palette.Muted, description: String? = null) {
    val m = if (description != null) Modifier.semantics(mergeDescendants = true) { contentDescription = description } else Modifier
    Row(m, verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text(text, style = MaterialTheme.typography.labelLarge.merge(Tabular), color = Palette.Ink)
    }
}
