package com.skiapp.ui

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.skiapp.R
import com.skiapp.data.Balance
import com.skiapp.engine.Fmt
import com.skiapp.engine.GameEngine
import com.skiapp.engine.GameState
import com.skiapp.render.Palette
import com.skiapp.ui.theme.Tabular

/**
 * Botón Turbo del HUD. Con el Turbo en marcha enseña la cuenta atrás (h:mm); si no, «×2» para
 * invitar a verlo. Abre [TurboDialog].
 */
@Composable
fun TurboButton(seconds: Double, onClick: () -> Unit) {
    val mult = Fmt.compact(Balance.TURBO_MULT)
    val active = seconds > 0.0
    val text = if (active) Fmt.clock(seconds) else stringResource(R.string.turbo_offer, mult)
    val cd = if (active) stringResource(R.string.turbo_active_cd, mult, Fmt.duration(seconds)) else stringResource(R.string.turbo_offer_cd, mult)
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = Palette.AccentSoft,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clearAndSetSemantics {
                contentDescription = cd
                role = Role.Button
            },
    ) {
        Row(Modifier.padding(start = 8.dp, end = 10.dp, top = 5.dp, bottom = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Bolt, contentDescription = null, tint = Palette.Accent, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(2.dp))
            Text(
                text,
                style = MaterialTheme.typography.labelLarge.merge(Tabular),
                fontWeight = FontWeight.Bold,
                color = Palette.AccentText,
                maxLines = 1,
            )
        }
    }
}

/**
 * Qué es el Turbo, cuánto queda y, si hay anuncio cargado y cabe otra hora, el botón para verlo.
 * El premio llega por [onWatch] solo si el anuncio se ve entero.
 */
@Composable
fun TurboDialog(state: GameState, adReady: Boolean, onWatch: () -> Unit, onDismiss: () -> Unit) {
    val mult = Fmt.compact(Balance.TURBO_MULT)
    val left = state.progress.turboSeconds
    val canGrant = GameEngine.canGrantTurbo(state)
    val canWatch = adReady && canGrant
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        icon = { Icon(Icons.Filled.Bolt, contentDescription = null, tint = Palette.Accent) },
        title = { Text(stringResource(R.string.turbo_title, mult), color = Palette.Ink) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    stringResource(
                        R.string.turbo_body, mult, Fmt.duration(Balance.TURBO_SECONDS), Fmt.duration(Balance.TURBO_MAX_SECONDS),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Palette.Ink,
                )
                if (left > 0.0) {
                    Text(
                        stringResource(R.string.turbo_left, Fmt.duration(left)),
                        style = MaterialTheme.typography.titleMedium.merge(Tabular),
                        fontWeight = FontWeight.Bold,
                        color = Palette.AccentText,
                    )
                }
                val hint = when {
                    canWatch -> null
                    !canGrant -> stringResource(R.string.turbo_full, Fmt.duration(Balance.TURBO_MAX_SECONDS - Balance.TURBO_SECONDS))
                    else -> stringResource(R.string.turbo_no_ad)
                }
                if (hint != null) Text(hint, style = MaterialTheme.typography.bodySmall, color = Palette.Muted)
            }
        },
        confirmButton = {
            if (canWatch) {
                AdButton(stringResource(R.string.turbo_watch, Fmt.duration(Balance.TURBO_SECONDS)), onWatch, filled = true)
            } else {
                TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.close), color = Palette.Blue)
                }
            }
        },
        dismissButton = if (canWatch) {
            {
                TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.not_now), color = Palette.Blue)
                }
            }
        } else null,
    )
}

/**
 * Botón de «ver anuncio», siempre con el mismo icono para que se reconozca: relleno naranja si es
 * la acción principal del diálogo y con borde si va al lado de otra.
 */
@Composable
fun AdButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, filled: Boolean = false) {
    val content: @Composable () -> Unit = {
        Icon(Icons.Filled.SmartDisplay, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, fontWeight = FontWeight.Bold)
    }
    if (filled) {
        Button(
            onClick = onClick,
            colors = ButtonDefaults.buttonColors(containerColor = Palette.Accent, contentColor = Palette.Ink),
            modifier = modifier.heightIn(min = 48.dp),
        ) { content() }
    } else {
        OutlinedButton(
            onClick = onClick,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Palette.AccentText),
            modifier = modifier.heightIn(min = 48.dp),
        ) { content() }
    }
}

/** Botón de anuncio a lo ancho, para meterlo en el texto de un diálogo. */
@Composable
fun WideAdButton(text: String, onClick: () -> Unit) {
    AdButton(text, onClick, Modifier.fillMaxWidth().padding(top = 12.dp))
}
