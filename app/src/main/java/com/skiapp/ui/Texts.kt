package com.skiapp.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.DownhillSkiing
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.skiapp.R
import com.skiapp.data.Effect
import com.skiapp.data.PerkDef
import com.skiapp.data.PerkEffect
import com.skiapp.data.StationDef
import com.skiapp.data.UpgradeDef
import com.skiapp.engine.Fmt
import com.skiapp.engine.Lifts

/** Nombre del tipo de remonte, con los niveles por encima del último tipo («Telecabina +2»). */
@Composable
fun liftTypeName(st: StationDef, typeIndex: Int): String {
    val name = stringResource(ContentNames.liftType(Lifts.typeDef(st, typeIndex).id))
    val extra = Lifts.extra(st, typeIndex)
    return if (extra > 0) stringResource(R.string.lift_type_extra, name, extra) else name
}

/** Frase con el efecto de una mejora: «Cada toque vale ×2», «Afluencia +25 %»… */
@Composable
fun upgradeEffect(def: UpgradeDef): String = when (val e = def.effect) {
    is Effect.ClickMult -> stringResource(R.string.eff_click_mult, Fmt.compact(e.mult))
    is Effect.ClickIncomeShare -> stringResource(R.string.eff_click_share, Fmt.percent(e.add))
    is Effect.DemandMult -> stringResource(R.string.eff_demand, Fmt.percent(e.mult - 1.0))
    is Effect.GeneratorMult ->
        stringResource(R.string.eff_generator, stringResource(ContentNames.generator(e.id)), Fmt.compact(e.mult))
    is Effect.ServiceMult ->
        stringResource(R.string.eff_service, stringResource(ContentNames.service(e.id)), Fmt.compact(e.mult))
    is Effect.LiftCapacityMult -> stringResource(R.string.eff_lift_cap, Fmt.percent(e.mult - 1.0))
    is Effect.SlopeCapacityMult -> stringResource(R.string.eff_slope_cap, Fmt.percent(e.mult - 1.0))
    is Effect.TicketMult -> stringResource(R.string.eff_ticket, Fmt.compact(e.mult))
    is Effect.SatisfactionFloor -> stringResource(R.string.eff_sat_floor, Fmt.percent(e.min))
    is Effect.QueueTolerance -> stringResource(R.string.eff_queue, Fmt.percent(e.mult - 1.0))
    is Effect.OfflineHours -> stringResource(R.string.eff_offline, Fmt.compact(e.add))
}

/** Frase con el efecto de una ventaja de la tienda de Cristales (en la estación [st]). */
@Composable
fun perkEffect(def: PerkDef, st: StationDef): String = when (val e = def.effect) {
    is PerkEffect.StartMoney -> stringResource(R.string.perk_capital_desc, Fmt.money(e.amount))
    is PerkEffect.StartGenerators -> pluralStringResource(R.plurals.perk_plantilla_desc, e.count, e.count)
    is PerkEffect.StartLiftLevels -> pluralStringResource(R.plurals.perk_telesilla_desc, e.levels, e.levels)
    is PerkEffect.OfflineHours -> stringResource(R.string.perk_vigilantes_desc, Fmt.compact(e.add))
    is PerkEffect.UpgradeDiscount -> stringResource(R.string.perk_ofertas_desc, Fmt.percent(1.0 - e.mult))
    is PerkEffect.CrystalMult -> stringResource(R.string.perk_prensa_desc, Fmt.percent(e.mult - 1.0))
    is PerkEffect.StartZone -> stringResource(R.string.perk_zona2_desc, stringResource(ContentNames.zone(st, e.zone)))
    is PerkEffect.CloudFrequency -> stringResource(R.string.perk_nevadas_desc, Fmt.compact(e.mult))
}

/** Icono de una mejora según lo que mejora. */
fun upgradeIcon(def: UpgradeDef): ImageVector = when (val e = def.effect) {
    is Effect.ClickMult -> Icons.Filled.TouchApp
    is Effect.ClickIncomeShare -> Icons.Filled.Payments
    is Effect.DemandMult -> Icons.Filled.Groups
    is Effect.GeneratorMult -> ContentNames.generatorIcon(e.id)
    is Effect.ServiceMult -> ContentNames.serviceIcon(e.id)
    is Effect.LiftCapacityMult -> SkiIcons.Lift
    is Effect.SlopeCapacityMult -> Icons.Filled.DownhillSkiing
    is Effect.TicketMult -> Icons.Filled.ConfirmationNumber
    is Effect.SatisfactionFloor -> Icons.Filled.AcUnit
    is Effect.QueueTolerance -> Icons.Filled.Campaign
    is Effect.OfflineHours -> Icons.Filled.NightsStay
}
