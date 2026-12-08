package com.skiapp.engine

import com.skiapp.data.Balance
import com.skiapp.data.ProductDef
import com.skiapp.data.ProductEffect
import com.skiapp.data.Products

/** En qué punto está el pago de una compra. */
enum class PurchaseState {
    /** Pagada: se da. */
    PURCHASED,

    /** Pendiente de pago (en efectivo, por transferencia…): no da nada hasta que se paga. */
    PENDING,

    /** Cualquier otra cosa: no se toca. */
    UNKNOWN,
}

/** Una compra tal como la cuenta Google Play (o la tienda de pruebas). */
data class StorePurchase(
    /** La identifica: con él se consume o se confirma, y se apunta para no darla dos veces. */
    val token: String,
    val products: List<String>,
    val state: PurchaseState,
    /** Ya confirmada: Play no la devuelve sola a los tres días. */
    val acknowledged: Boolean = false,
    /** Unidades: Play solo vende más de una si se activa en Play Console. */
    val quantity: Int = 1,
)

/** Lo que se acaba de dar con unas compras. */
data class Grant(val crystals: Long = 0, val doubleIncome: Boolean = false) {
    val isEmpty: Boolean get() = crystals == 0L && !doubleIncome

    operator fun plus(o: Grant) = Grant(crystals + o.crystals, doubleIncome || o.doubleIncome)
}

/** El resultado de [Shop.settle]: la partida con lo dado y lo que hay que decirle a Play, después de guardarla. */
data class Settlement(
    val state: GameState,
    /** Lo nuevo (vacío si todo estaba ya dado). */
    val granted: Grant,
    /** Packs ya dados que hay que consumir, para que se puedan volver a comprar. */
    val consume: List<String>,
    /** El ×2 ya dado que hay que confirmar. */
    val acknowledge: List<String>,
    /** Hay compras pendientes de pago: llegarán cuando se paguen. */
    val pending: Boolean,
)

/**
 * La tienda con dinero real, en Kotlin puro: qué da cada compra y cuándo sale la oferta. Ni cobra
 * ni habla con Play (eso es `billing/`): recibe lo que Play dice y devuelve la partida.
 *
 * Una compra se da una sola vez: su token se guarda en la partida. El orden lo pone quien llama:
 * Play dice que está pagada, [settle] la da, la partida se guarda y solo entonces se consumen los
 * packs y se confirma el ×2. Si la app se cierra en medio, Play vuelve a mandar la compra y el
 * token evita darla otra vez.
 */
object Shop {

    /** El logro de abrir la Cumbre: hasta entonces no se sabe para qué sirven los Cristales. */
    private const val SUMMIT_ACHIEVEMENT = "cumbre"

    /**
     * Repasa lo que dice Play: da lo pagado que aún no se había dado y dice qué consumir y qué
     * confirmar. Lo pendiente no da nada, y lo que esta versión no conoce no se toca.
     */
    fun settle(s: GameState, purchases: List<StorePurchase>): Settlement {
        var state = s
        var granted = Grant()
        val consume = ArrayList<String>()
        val acknowledge = ArrayList<String>()
        var pending = false
        for (p in purchases) {
            if (p.state == PurchaseState.PENDING) pending = true
            if (p.state != PurchaseState.PURCHASED) continue
            val defs = p.products.mapNotNull { Products.get(it) }
            if (defs.isEmpty()) continue
            if (p.token !in state.purchases.tokens) {
                val (next, g) = grant(state, defs, p.quantity, p.token)
                state = next
                granted += g
            } else if (defs.any { it.effect == ProductEffect.DoubleIncome } && !state.purchases.doubleIncome) {
                // El ×2 no se pierde nunca: si Play dice que es suyo, lo es.
                state = state.copy(purchases = state.purchases.copy(doubleIncome = true))
                granted += Grant(doubleIncome = true)
            }
            if (defs.all { it.consumable }) consume += p.token else if (!p.acknowledged) acknowledge += p.token
        }
        return Settlement(state, granted, consume, acknowledge, pending)
    }

    private fun grant(s: GameState, defs: List<ProductDef>, quantity: Int, token: String): Pair<GameState, Grant> {
        var crystals = 0L
        var double = false
        for (d in defs) {
            when (val e = d.effect) {
                is ProductEffect.Crystals -> crystals += e.amount * quantity.coerceAtLeast(1)
                ProductEffect.DoubleIncome -> double = true
            }
        }
        val bought = s.purchases
        val next = s.copy(
            // Los comprados van a los que se gastan, nunca a los ganados: ni bonus ni Gran Estación.
            progress = s.progress.copy(crystals = s.progress.crystals + crystals),
            purchases = bought.copy(
                doubleIncome = bought.doubleIncome || double,
                crystalsBought = bought.crystalsBought + crystals,
                tokens = bought.tokens + token,
            ),
        )
        return next to Grant(crystals, double && !bought.doubleIncome)
    }

    /** Quedan ventajas por comprar. Si no, los packs y la oferta no salen: no se vende lo que ya no sirve. */
    fun sellsCrystals(s: GameState): Boolean = Balance.perks.any { !s.progress.hasPerk(it.id) }

    /**
     * La oferta puede salir hoy ([today]: día del calendario del móvil): media hora de juego en total,
     * la Cumbre abierta alguna vez, ventajas por comprar y ninguna oferta hoy. El momento tranquilo lo
     * decide quien llama.
     */
    fun offerDue(s: GameState, today: Long): Boolean =
        s.lifetimeSeconds >= Products.OFFER_MIN_PLAY_SECONDS &&
            SUMMIT_ACHIEVEMENT in s.progress.achievements &&
            sellsCrystals(s) &&
            s.purchases.offerDay != today

    /** Apunta que hoy ya ha salido la oferta: no vuelve a salir hasta mañana. */
    fun markOffer(s: GameState, today: Long): GameState = s.copy(purchases = s.purchases.copy(offerDay = today))

    /** La tarjeta de la oferta sigue en «Comprar» el resto del día en que salió. */
    fun offerActive(s: GameState, today: Long): Boolean = s.purchases.offerDay == today && sellsCrystals(s)
}
