package com.skiapp.billing

import android.app.Activity
import com.skiapp.engine.StorePurchase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.emptyFlow

/** Un producto con su precio de Google Play, ya con la moneda y el formato del país («0,99 €»). */
data class StoreProduct(val id: String, val price: String, val priceMicros: Long)

/** Lo que dice Play al acabar una compra, o cuando se paga una que estaba pendiente. */
sealed interface StoreUpdate {
    /** Compras terminadas: pagadas o pendientes de pago. */
    data class Purchases(val purchases: List<StorePurchase>) : StoreUpdate

    /** Se ha cerrado la ventana de pago sin comprar. */
    data object Cancelled : StoreUpdate

    /** Ya es suyo (el ×2, o un pack sin consumir): hay que volver a preguntar a Play. */
    data object AlreadyOwned : StoreUpdate

    /** No se ha podido comprar: sin conexión, Play no disponible… */
    data object Failed : StoreUpdate
}

/** Cómo ha ido abrir la ventana de pago. */
enum class BuyStart {
    /** Abierta: el resultado llega por [Store.updates]. */
    STARTED,

    /** Ya es suyo: hay que volver a preguntar a Play. */
    ALREADY_OWNED,

    /** No se ha podido abrir: sin conexión, o el producto no está en Play. */
    UNAVAILABLE,
}

/**
 * La tienda con dinero real. Solo habla con Google Play: qué da cada compra y cuándo darla lo decide
 * el motor (`engine/Shop`), y el ViewModel lo junta todo. Los packs se consumen y el ×2 se confirma
 * solo después de dar la compra y guardar la partida.
 */
interface Store {
    /** Los productos que se pueden comprar, con su precio. Vacío hasta que Play contesta, o sin conexión. */
    val products: StateFlow<Map<String, StoreProduct>>

    /** Lo que llega de Play al acabar cada compra, también las pendientes cuando se pagan. */
    val updates: Flow<StoreUpdate>

    /** Conecta con Play y carga los precios. Si ya están, no hace nada. */
    suspend fun loadProducts()

    /** Abre la ventana de pago de Play. */
    fun buy(activity: Activity, productId: String): BuyStart

    /** Las compras que Play tiene sin consumir: pagadas o pendientes. Null si no se ha podido preguntar. */
    suspend fun purchases(): List<StorePurchase>?

    /** Consume un pack ya dado, para que se pueda volver a comprar. */
    suspend fun consume(token: String): Boolean

    /** Confirma el ×2 ya dado (Play devuelve el dinero de lo que no se confirma en tres días). */
    suspend fun acknowledge(token: String): Boolean
}

/** Sin tienda: no hay precios, así que no se ofrece nada que comprar. */
object NoStore : Store {
    override val products: StateFlow<Map<String, StoreProduct>> = MutableStateFlow(emptyMap<String, StoreProduct>()).asStateFlow()
    override val updates: Flow<StoreUpdate> = emptyFlow()
    override suspend fun loadProducts() = Unit
    override fun buy(activity: Activity, productId: String) = BuyStart.UNAVAILABLE
    override suspend fun purchases(): List<StorePurchase>? = null
    override suspend fun consume(token: String) = false
    override suspend fun acknowledge(token: String) = false
}
