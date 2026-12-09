package com.skiapp.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.skiapp.R
import com.skiapp.billing.FakeOutcome
import com.skiapp.billing.FakeStore
import com.skiapp.billing.StoreProduct
import com.skiapp.data.ProductDef
import com.skiapp.data.Products
import com.skiapp.engine.Fmt
import com.skiapp.engine.GameState
import com.skiapp.engine.Grant
import com.skiapp.engine.Shop
import com.skiapp.render.Palette
import com.skiapp.ui.theme.Tabular
import kotlin.math.roundToLong

/** Lo que la sección «Comprar» necesita de la tienda: los precios de Play, la última línea y el día de hoy. */
data class ShopUi(
    val products: Map<String, StoreProduct> = emptyMap(),
    val status: ShopStatus? = null,
    /** Día del calendario del móvil (días desde 1970), para la oferta de hoy. */
    val today: Long = Long.MIN_VALUE,
)

/**
 * Sección «Comprar» de Progreso, tras la tienda de ventajas: la oferta de hoy (si ha salido), el ×2,
 * los packs de Cristales mientras queden ventajas por comprar, qué ha pasado con la última compra y
 * «Restaurar compras». Los precios son los de Play; sin ellos no se ofrece nada.
 */
@Composable
fun BuySection(state: GameState, shop: ShopUi, onBuy: (String) -> Unit, onRestore: () -> Unit) {
    val products = shop.products
    val offer = products[Products.OFFER]
    if (offer != null && Shop.offerActive(state, shop.today)) DailyOfferCard(offer, onBuy = { onBuy(Products.OFFER) })
    val owned = state.purchases.doubleIncome
    val double = products[Products.DOUBLE]
    if (owned || double != null) DoubleRow(double, owned, onBuy = { onBuy(Products.DOUBLE) })
    val sells = Shop.sellsCrystals(state)
    val packs = if (sells) Products.packs.mapNotNull { def -> products[def.id]?.let { def to it } } else emptyList()
    if (packs.isNotEmpty()) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), modifier = Modifier.padding(vertical = 4.dp))
        val base = packs.first()
        for ((def, p) in packs) PackRow(def, p, base, onBuy = { onBuy(def.id) })
        SmallNote(stringResource(R.string.buy_note))
    }
    when {
        products.isEmpty() -> SmallNote(stringResource(R.string.buy_unavailable))
        !sells -> SmallNote(stringResource(R.string.buy_all_perks))
    }
    shop.status?.let { StatusLine(it) }
    TextButton(onClick = onRestore, modifier = Modifier.heightIn(min = 48.dp)) {
        Text(stringResource(R.string.buy_restore), color = Palette.Blue, fontWeight = FontWeight.SemiBold)
    }
}

/** Lo que se ha dado, para las líneas y los avisos: «+80 Cristales», «ingresos ×2 para siempre» o los dos. */
@Composable
fun grantText(g: Grant): String {
    val crystals = Fmt.whole(g.crystals.toDouble())
    return when {
        g.crystals > 0 && g.doubleIncome -> stringResource(R.string.grant_both, crystals)
        g.doubleIncome -> stringResource(R.string.grant_double)
        else -> stringResource(R.string.grant_crystals, crystals)
    }
}

/** Cuánto más da la oferta que el Saco, al mismo precio: «50 %». */
fun offerMore(): String = Fmt.percent(Products.offer.crystals.toDouble() / Products.packs.first { it.id == Products.OFFER_BASE }.crystals - 1.0)

@Composable
private fun StatusLine(status: ShopStatus) {
    val text = when (status) {
        is ShopStatus.Granted -> stringResource(R.string.buy_thanks, grantText(status.grant))
        ShopStatus.Pending -> stringResource(R.string.buy_pending)
        ShopStatus.Failed -> stringResource(R.string.buy_failed)
        is ShopStatus.Restored -> when {
            !status.grant.isEmpty -> stringResource(R.string.buy_restored, grantText(status.grant))
            status.pending -> stringResource(R.string.buy_pending)
            else -> stringResource(R.string.buy_restored_none)
        }
        ShopStatus.Offline -> stringResource(R.string.buy_offline)
    }
    val good = status is ShopStatus.Granted || (status is ShopStatus.Restored && !status.grant.isEmpty)
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.SemiBold,
        color = if (good) Palette.Green else Palette.Ink,
        // El lector de pantalla lo lee en cuanto aparece.
        modifier = Modifier.padding(top = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
    )
}

@Composable
private fun SmallNote(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = Palette.Muted, modifier = Modifier.padding(top = 4.dp))
}

/** La oferta de hoy, arriba de la sección: lo que da de más y el botón naranja con su precio. */
@Composable
private fun DailyOfferCard(offer: StoreProduct, onBuy: () -> Unit) {
    val crystals = Fmt.whole(Products.offer.crystals.toDouble())
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Palette.AccentSoft.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, Palette.Accent.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box {
                // Blanco cálido: el azul claro de los packs se ve gris sobre el naranja.
                CrystalBadge(background = Palette.Card)
                Icon(
                    Icons.Filled.LocalOffer, contentDescription = null, tint = Palette.AccentText,
                    modifier = Modifier.align(Alignment.TopEnd).offset(x = 6.dp, y = (-6).dp).size(18.dp)
                        .background(Palette.Card, CircleShape).padding(2.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
                Text(stringResource(R.string.offer_today), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = Palette.AccentText)
                Text(
                    stringResource(R.string.buy_pack_title, crystals),
                    style = MaterialTheme.typography.titleSmall.merge(Tabular),
                    fontWeight = FontWeight.Bold,
                    color = Palette.Ink,
                )
                Text(stringResource(R.string.offer_more, offerMore()), style = MaterialTheme.typography.bodySmall, color = Palette.Muted)
            }
            Spacer(Modifier.width(8.dp))
            PriceButton(offer.price, stringResource(R.string.buy_pack_title, crystals), primary = true, onClick = onBuy)
        }
    }
}

/** «Ingresos ×2 para siempre»: su precio o, ya comprado, «Comprado». */
@Composable
private fun DoubleRow(product: StoreProduct?, owned: Boolean, onBuy: () -> Unit) {
    val title = stringResource(R.string.buy_double_title)
    Row(Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(Palette.AccentSoft),
            contentAlignment = Alignment.Center,
        ) {
            Text("×2", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Palette.AccentText)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Palette.Ink)
            Text(stringResource(R.string.buy_double_desc), style = MaterialTheme.typography.bodySmall, color = Palette.Muted)
        }
        Spacer(Modifier.width(8.dp))
        if (owned) {
            Row(Modifier.widthIn(min = 96.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Check, contentDescription = null, tint = Palette.Green, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.buy_owned), style = MaterialTheme.typography.labelLarge, color = Palette.Green)
            }
        } else if (product != null) {
            PriceButton(product.price, title, onClick = onBuy)
        }
    }
}

/**
 * Un pack de Cristales: cuántos da y, en los grandes, cuánto más da por euro que el primero (con
 * los precios de Play del país); en el primero, su nombre.
 */
@Composable
private fun PackRow(def: ProductDef, product: StoreProduct, base: Pair<ProductDef, StoreProduct>, onBuy: () -> Unit) {
    val crystals = Fmt.whole(def.crystals.toDouble())
    val title = stringResource(R.string.buy_pack_title, crystals)
    val (baseDef, baseProduct) = base
    val more = if (product.priceMicros > 0 && baseProduct.priceMicros > 0) {
        (def.crystals.toDouble() / product.priceMicros) / (baseDef.crystals.toDouble() / baseProduct.priceMicros) - 1.0
    } else 0.0
    val note = if ((more * 100).roundToLong() >= 1) {
        stringResource(R.string.buy_per_euro, Fmt.percent(more))
    } else {
        stringResource(
            when (def.id) {
                Products.HANDFUL -> R.string.buy_pack_handful
                Products.SACK -> R.string.buy_pack_sack
                else -> R.string.buy_pack_chest
            },
        )
    }
    Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        CrystalBadge()
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
            Text(title, style = MaterialTheme.typography.titleSmall.merge(Tabular), fontWeight = FontWeight.Bold, color = Palette.Ink)
            Text(note, style = MaterialTheme.typography.bodySmall, color = Palette.Muted)
        }
        Spacer(Modifier.width(8.dp))
        PriceButton(product.price, title, onClick = onBuy)
    }
}

@Composable
private fun CrystalBadge(background: Color = Palette.Blue.copy(alpha = 0.1f)) {
    Box(
        Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(background),
        contentAlignment = Alignment.Center,
    ) {
        Icon(SkiIcons.Crystal, contentDescription = null, tint = Color.Unspecified, modifier = Modifier.size(24.dp))
    }
}

/** El precio de Play en un botón (borde naranja; relleno en la oferta). El lector dice qué se compra y por cuánto. */
@Composable
private fun PriceButton(price: String, what: String, primary: Boolean = false, onClick: () -> Unit) {
    val cd = stringResource(R.string.buy_cd, what, price)
    val modifier = Modifier.widthIn(min = 88.dp).heightIn(min = 48.dp).semantics { contentDescription = cd }
    val label = @Composable {
        Text(price, fontWeight = FontWeight.Bold, color = Palette.Ink, style = MaterialTheme.typography.titleSmall.merge(Tabular), maxLines = 1)
    }
    if (primary) {
        Button(
            onClick = onClick,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Palette.Accent, contentColor = Palette.Ink),
            modifier = modifier,
        ) { label() }
    } else {
        OutlinedButton(onClick = onClick, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, Palette.Accent), modifier = modifier) {
            label()
        }
    }
}

/**
 * La tienda de pruebas pregunta qué pasa con cada compra: se paga bien, queda pendiente, da error o
 * se cancela. Solo sale en la versión de pruebas; no se cobra nada.
 */
@Composable
fun FakeStoreDialog(store: FakeStore) {
    val asking by store.asking.collectAsStateWithLifecycle()
    val id = asking ?: return
    val name = when (id) {
        Products.DOUBLE -> stringResource(R.string.buy_double_title)
        else -> stringResource(R.string.buy_pack_title, Fmt.whole((Products.get(id)?.crystals ?: 0L).toDouble()))
    }
    AlertDialog(
        onDismissRequest = { store.answer(FakeOutcome.CANCELLED) },
        containerColor = Palette.Card,
        title = { Text(stringResource(R.string.fake_title), color = Palette.Ink) },
        text = {
            Column {
                Text(stringResource(R.string.fake_body, name), color = Palette.Ink)
                for ((outcome, label) in listOf(
                    FakeOutcome.SUCCESS to R.string.fake_success,
                    FakeOutcome.PENDING to R.string.fake_pending,
                    FakeOutcome.ERROR to R.string.fake_error,
                    FakeOutcome.CANCELLED to R.string.fake_cancel,
                )) {
                    TextButton(onClick = { store.answer(outcome) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text(stringResource(label), color = Palette.Blue, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        },
        confirmButton = {},
    )
}
