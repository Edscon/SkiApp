package com.skiapp.billing

import android.app.Activity
import com.skiapp.data.Products
import com.skiapp.engine.PurchaseState
import com.skiapp.engine.StorePurchase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

/** Lo que pasa con una compra en la tienda de pruebas. */
enum class FakeOutcome { SUCCESS, CANCELLED, PENDING, ERROR }

/**
 * Tienda de pruebas, sin Google Play y sin cobrar nada: para los tests y para el APK de pruebas.
 * Se porta como Play: guarda las compras sin consumir, avisa por [updates] y no deja comprar otra
 * vez el ×2 ni un pack sin consumir.
 *
 * @param outcome lo que pasa al comprar. Con null (el APK de pruebas) se pregunta: [asking] dice qué
 *   producto espera respuesta y [answer] la da.
 * @param online con false, como sin conexión: ni precios ni compras.
 * @param payPendingOnQuery las compras pendientes se pagan la próxima vez que se pregunta a la tienda
 *   (al volver a la app o con «Restaurar compras»), como si se hubieran pagado mientras tanto. En los
 *   tests se pagan con [payPending].
 */
class FakeStore(
    private val outcome: FakeOutcome? = null,
    private val online: Boolean = true,
    private val payPendingOnQuery: Boolean = false,
    private val prices: Map<String, StoreProduct> = SPAIN,
) : Store {

    private val _products = MutableStateFlow<Map<String, StoreProduct>>(emptyMap())
    override val products: StateFlow<Map<String, StoreProduct>> = _products.asStateFlow()

    private val _updates = MutableSharedFlow<StoreUpdate>(extraBufferCapacity = 16)
    override val updates: Flow<StoreUpdate> = _updates.asSharedFlow()

    private val _asking = MutableStateFlow<String?>(null)

    /** El producto cuya compra espera respuesta en el APK de pruebas (null: ninguno). */
    val asking: StateFlow<String?> = _asking.asStateFlow()

    /** Lo que Play tendría sin consumir: compras pagadas o pendientes. */
    private val held = ArrayList<StorePurchase>()
    private var next = 0

    /** Tokens consumidos y confirmados, en orden (para los tests). */
    val consumed = ArrayList<String>()
    val acknowledged = ArrayList<String>()

    /** Veces que se ha preguntado por las compras (para los tests). */
    var queries = 0
        private set

    override suspend fun loadProducts() {
        if (online) _products.value = prices
    }

    override fun buy(activity: Activity, productId: String): BuyStart {
        if (!online || productId !in _products.value) return BuyStart.UNAVAILABLE
        // Como Play: lo que ya se tiene sin consumir no se puede comprar otra vez.
        if (held.any { productId in it.products }) return BuyStart.ALREADY_OWNED
        val o = outcome
        if (o == null) _asking.value = productId else finish(productId, o)
        return BuyStart.STARTED
    }

    /** La respuesta a [asking] en el APK de pruebas. */
    fun answer(outcome: FakeOutcome) {
        val id = _asking.value ?: return
        _asking.value = null
        finish(id, outcome)
    }

    private fun finish(productId: String, outcome: FakeOutcome) {
        val update = when (outcome) {
            FakeOutcome.SUCCESS, FakeOutcome.PENDING -> {
                val state = if (outcome == FakeOutcome.SUCCESS) PurchaseState.PURCHASED else PurchaseState.PENDING
                val p = StorePurchase("prueba-${++next}", listOf(productId), state)
                held += p
                StoreUpdate.Purchases(listOf(p))
            }
            FakeOutcome.CANCELLED -> StoreUpdate.Cancelled
            FakeOutcome.ERROR -> StoreUpdate.Failed
        }
        _updates.tryEmit(update)
    }

    /** Se pagan las compras pendientes y, como hace Play, se avisa por [updates]. */
    fun payPending() {
        val paid = markPendingPaid()
        if (paid.isNotEmpty()) _updates.tryEmit(StoreUpdate.Purchases(paid))
    }

    private fun markPendingPaid(): List<StorePurchase> {
        val paid = ArrayList<StorePurchase>()
        for (i in held.indices) {
            if (held[i].state == PurchaseState.PENDING) {
                held[i] = held[i].copy(state = PurchaseState.PURCHASED)
                paid += held[i]
            }
        }
        return paid
    }

    /** Una compra hecha fuera de la app, o en otro móvil con la misma cuenta (el ×2 al reinstalar). */
    fun hold(purchase: StorePurchase) {
        held += purchase
    }

    override suspend fun purchases(): List<StorePurchase>? {
        queries++
        if (!online) return null
        if (payPendingOnQuery) markPendingPaid()
        return held.toList()
    }

    override suspend fun consume(token: String): Boolean {
        if (!online) return false
        held.removeAll { it.token == token }
        consumed += token
        return true
    }

    override suspend fun acknowledge(token: String): Boolean {
        if (!online) return false
        for (i in held.indices) if (held[i].token == token) held[i] = held[i].copy(acknowledged = true)
        acknowledged += token
        return true
    }

    companion object {
        /** Los precios de docs/tienda.md, como los enseñaría Play en España. */
        val SPAIN: Map<String, StoreProduct> = listOf(
            StoreProduct(Products.HANDFUL, "0,99 €", 990_000),
            StoreProduct(Products.SACK, "2,99 €", 2_990_000),
            StoreProduct(Products.CHEST, "5,99 €", 5_990_000),
            StoreProduct(Products.OFFER, "2,99 €", 2_990_000),
            StoreProduct(Products.DOUBLE, "4,99 €", 4_990_000),
        ).associateBy { it.id }
    }
}
