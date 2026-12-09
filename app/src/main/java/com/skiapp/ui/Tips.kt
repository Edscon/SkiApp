package com.skiapp.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Landscape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.skiapp.R
import com.skiapp.data.Balance
import com.skiapp.engine.Fmt
import com.skiapp.render.Palette
import com.skiapp.ui.theme.Tabular

/*
 * Los dos mensajes de ayuda, uno por partida: el de inicio (el objetivo) y el de la Cumbre (cerrar
 * la temporada). Se guarda que ya se han visto (GameState.introSeen y summitTipSeen).
 */

/**
 * Mensaje de inicio: una tarjeta sobre la montaña con el objetivo de la partida. No oscurece nada:
 * se puede jugar con ella abierta. Se cierra con su botón.
 */
@Composable
fun IntroCard(visible: Boolean, onDone: () -> Unit, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(250)) + slideInVertically(tween(250)) { -it / 4 },
        exit = fadeOut(tween(250)),
        modifier = modifier,
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Palette.Card,
            shadowElevation = 6.dp,
            border = BorderStroke(1.dp, Palette.Blue.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(16.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                ) {
                    Icon(Icons.Filled.Landscape, contentDescription = null, tint = Palette.Blue, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(12.dp))
                    Text(
                        stringResource(R.string.intro_goal),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Palette.Ink,
                    )
                }
                Button(
                    onClick = onDone,
                    colors = ButtonDefaults.buttonColors(containerColor = Palette.Accent, contentColor = Palette.Ink),
                    modifier = Modifier.align(Alignment.End).padding(top = 10.dp).heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.intro_ok), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/**
 * Mensaje de la Cumbre, la primera vez que se puede cerrar la temporada: qué es cerrarla, qué dan
 * los Cristales y cuántos harían falta para la Gran Estación. [crystals]: los que daría cerrarla
 * ahora. Las cifras salen de [Balance].
 */
@Composable
fun SummitTipDialog(crystals: Long, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Palette.Card,
        icon = { Icon(Icons.Filled.Flag, contentDescription = null, tint = Palette.Blue) },
        title = { Text(stringResource(R.string.summit_tip_title), color = Palette.Ink, textAlign = TextAlign.Center) },
        text = {
            Column {
                TipRow(Icons.Filled.Flag, stringResource(R.string.summit_tip_close))
                TipRow(null, stringResource(R.string.summit_tip_bonus, Fmt.percent(Balance.CRYSTAL_BONUS)))
                TipRow(Icons.AutoMirrored.Filled.TrendingUp, stringResource(R.string.summit_tip_more, crystals))
                TipRow(
                    Icons.Filled.Landscape,
                    stringResource(R.string.summit_tip_goal, Balance.GREAT_STATION_CRYSTALS),
                    bold = true,
                    tint = Palette.AccentText,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = Palette.Accent, contentColor = Palette.Ink),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.summit_tip_ok), fontWeight = FontWeight.Bold)
            }
        },
    )
}

/** Una línea del mensaje con su icono (sin icono, el Cristal). */
@Composable
private fun TipRow(icon: ImageVector?, text: String, bold: Boolean = false, tint: Color = Palette.Blue) {
    Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(Palette.Blue.copy(alpha = 0.1f)),
            contentAlignment = Alignment.Center,
        ) {
            if (icon == null) {
                Icon(SkiIcons.Crystal, contentDescription = null, tint = Color.Unspecified, modifier = Modifier.size(20.dp))
            } else {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            }
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium.merge(Tabular),
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            color = Palette.Ink,
        )
    }
}
