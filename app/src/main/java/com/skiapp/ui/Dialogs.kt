package com.skiapp.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.skiapp.BuildConfig
import com.skiapp.R
import com.skiapp.engine.Fmt
import com.skiapp.engine.GameState
import com.skiapp.engine.OfflineReport
import com.skiapp.render.Palette
import com.skiapp.ui.theme.Tabular

/**
 * «Mientras no estabas…»: lo ganado con la app cerrada, en grande. Con [onDouble] (hay anuncio
 * cargado y aún no se ha doblado), el botón «Doblar (ver anuncio)».
 */
@Composable
fun OfflineDialog(report: OfflineReport, onDouble: (() -> Unit)?, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Palette.Card,
        icon = { Icon(Icons.Filled.NightsStay, contentDescription = null, tint = Palette.Blue) },
        title = { Text(stringResource(R.string.offline_title), color = Palette.Ink) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Text(
                    stringResource(R.string.floating_income, Fmt.money(report.earned)),
                    style = MaterialTheme.typography.displaySmall.merge(Tabular),
                    fontWeight = FontWeight.Bold,
                    color = Palette.AccentText,
                )
                if (report.doubled) {
                    Text(
                        stringResource(R.string.offline_doubled),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = Palette.AccentText,
                    )
                }
                Spacer(Modifier.height(12.dp))
                val skiers = report.skiers
                Text(
                    pluralStringResource(
                        R.plurals.offline_skiers,
                        skiers.toInt().coerceAtLeast(0),
                        Fmt.duration(report.elapsedSeconds),
                        Fmt.whole(skiers),
                    ),
                    style = MaterialTheme.typography.bodyLarge,
                    color = Palette.Ink,
                )
                if (report.capped) {
                    Text(
                        stringResource(R.string.offline_capped, Fmt.duration(report.capSeconds)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Palette.Muted,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                if (onDouble != null) WideAdButton(stringResource(R.string.offline_double), onDouble)
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = Palette.Accent, contentColor = Palette.Ink),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.offline_ok), fontWeight = FontWeight.Bold)
            }
        },
    )
}

/**
 * Ajustes: música, efectos de sonido, vibración, aviso de estación a tope ([notify]: encendido y
 * con permiso), estadísticas, versión y reinicio (con confirmación). Con [onPrivacy], la entrada
 * «Privacidad de anuncios» para cambiar el consentimiento. Con [onInfiniteMoney], el interruptor
 * del dinero infinito (en la versión de pruebas; en la de la tienda, solo para apagarlo).
 */
@Composable
fun SettingsDialog(
    state: GameState,
    onMusic: (Boolean) -> Unit,
    onEffects: (Boolean) -> Unit,
    onVibration: (Boolean) -> Unit,
    notify: Boolean,
    onNotify: (Boolean) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
    onPrivacy: (() -> Unit)? = null,
    onInfiniteMoney: ((Boolean) -> Unit)? = null,
) {
    var confirmReset by rememberSaveable { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Palette.Card,
        icon = { Icon(Icons.Filled.Settings, contentDescription = null, tint = Palette.Muted) },
        title = { Text(stringResource(R.string.settings_title), color = Palette.Ink) },
        text = {
            // Con la letra grande no cabe: se desplaza, para llegar a Privacidad de anuncios y a Reiniciar.
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                SwitchRow(stringResource(R.string.settings_music), state.music, onMusic)
                SwitchRow(stringResource(R.string.settings_effects), state.effects, onEffects)
                SwitchRow(stringResource(R.string.settings_vibration), state.vibration, onVibration)
                SwitchRow(stringResource(R.string.settings_notify), notify, onNotify)
                if (onInfiniteMoney != null) {
                    SwitchRow(stringResource(R.string.settings_infinite_money), state.infiniteMoney, onInfiniteMoney)
                }
                Text(
                    stringResource(R.string.settings_stats),
                    style = MaterialTheme.typography.labelLarge,
                    color = Palette.Muted,
                    modifier = Modifier.padding(top = 12.dp, bottom = 2.dp),
                )
                InfoRow(stringResource(R.string.stats_skiers), Fmt.whole(state.lifetimeSkiers))
                InfoRow(stringResource(R.string.stats_earned), Fmt.money(state.lifetimeEarned))
                InfoRow(stringResource(R.string.stats_time), Fmt.duration(state.lifetimeSeconds))
                InfoRow(stringResource(R.string.stats_taps), Fmt.whole(state.lifetimeTaps.toDouble()))
                InfoRow(stringResource(R.string.stats_seasons), state.progress.seasons.toString())
                if (onPrivacy != null) {
                    OutlinedButton(
                        onClick = onPrivacy,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Palette.Blue),
                        modifier = Modifier.fillMaxWidth().padding(top = 16.dp).heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Filled.PrivacyTip, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(8.dp))
                        Text(stringResource(R.string.settings_ad_privacy))
                    }
                }
                OutlinedButton(
                    onClick = { confirmReset = true },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Palette.Alert),
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp).heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                    Text(stringResource(R.string.settings_reset))
                }
                Text(
                    stringResource(R.string.settings_version, BuildConfig.VERSION_NAME),
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.Muted,
                    modifier = Modifier.padding(top = 12.dp).align(Alignment.CenterHorizontally),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.close), color = Palette.Blue)
            }
        },
    )
    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            containerColor = Palette.Card,
            title = { Text(stringResource(R.string.reset_title), color = Palette.Ink) },
            // Lo comprado con dinero real se queda: el ×2, y los Cristales comprados vuelven todos.
            text = {
                val bought = state.purchases.doubleIncome || state.purchases.crystalsBought > 0
                Text(stringResource(if (bought) R.string.reset_body_bought else R.string.reset_body), color = Palette.Ink)
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmReset = false
                        onReset()
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.reset_confirm), color = Palette.Alert, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.cancel), color = Palette.Blue)
                }
            },
        )
    }
}

/** Un ajuste que se enciende y se apaga: se puede tocar toda la fila. */
@Composable
private fun SwitchRow(text: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge,
            color = Palette.Ink,
            modifier = Modifier.weight(1f).padding(end = 12.dp),
        )
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(checkedTrackColor = Palette.Blue),
        )
    }
}
