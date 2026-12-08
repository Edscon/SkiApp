package com.skiapp.billing

import android.app.Activity
import android.content.Context
import android.util.Log
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClient.BillingResponseCode
import com.android.billingclient.api.BillingClient.ProductType
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.ConsumeParams
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.android.billingclient.api.acknowledgePurchase
import com.android.billingclient.api.consumePurchase
import com.android.billingclient.api.queryProductDetails
import com.android.billingclient.api.queryPurchasesAsync
import com.skiapp.data.Products
import com.skiapp.engine.PurchaseState
import com.skiapp.engine.StorePurchase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * La tienda de verdad, con Google Play Billing Library 9.1.0. Hay una para toda la app
 * (`SkiApp.store`) y todo pasa en el hilo principal, que es donde Play llama a sus avisos.
 *
 * Las compras pendientes están activadas (Play las pide para los productos de una sola compra): no
 * dan nada hasta que se pagan. La conexión se rehace sola cuando hace falta.
 */
class PlayStore(context: Context) : Store {

    private val _products = MutableStateFlow<Map<String, StoreProduct>>(emptyMap())
    override val products: StateFlow<Map<String, StoreProduct>> = _products.asStateFlow()

    private val _updates = MutableSharedFlow<StoreUpdate>(extraBufferCapacity = 16)
    override val updates: Flow<StoreUpdate> = _updates.asSharedFlow()

    /** Lo que hace falta para abrir la ventana de pago de cada producto. */
    private val details = HashMap<String, ProductDetails>()

    private val client: BillingClient = BillingClient.newBuilder(context.applicationContext)
        .setListener { result, purchases -> _updates.tryEmit(update(result, purchases)) }
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
        .enableAutoServiceReconnection()
        .build()

    private val connecting = Mutex()

    /** Conecta con Play si hace falta. False sin conexión o si Play no está (p. ej. sin Play Store). */
    private suspend fun connect(): Boolean = connecting.withLock {
        if (client.isReady) return@withLock true
        withTimeoutOrNull(CONNECT_TIMEOUT_MILLIS) {
            suspendCancellableCoroutine { cont ->
                client.startConnection(object : BillingClientStateListener {
                    override fun onBillingSetupFinished(result: BillingResult) {
                        if (result.responseCode != BillingResponseCode.OK) log("No se ha podido conectar con Play", result)
                        if (cont.isActive) cont.resume(result.responseCode == BillingResponseCode.OK)
                    }

                    // La próxima llamada vuelve a conectar sola (reconexión automática).
                    override fun onBillingServiceDisconnected() {
                        if (cont.isActive) cont.resume(false)
                    }
                })
            }
        } ?: false
    }

    override suspend fun loadProducts() {
        if (_products.value.size == Products.all.size || !connect()) return
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(
                Products.all.map {
                    QueryProductDetailsParams.Product.newBuilder().setProductId(it.id).setProductType(ProductType.INAPP).build()
                },
            )
            .build()
        val r = client.queryProductDetails(params)
        if (r.billingResult.responseCode != BillingResponseCode.OK) {
            log("No se han podido cargar los productos", r.billingResult)
            return
        }
        val loaded = HashMap<String, StoreProduct>()
        for (d in r.productDetailsList.orEmpty()) {
            val offer = d.oneTimePurchaseOfferDetails ?: continue
            details[d.productId] = d
            loaded[d.productId] = StoreProduct(d.productId, offer.formattedPrice, offer.priceAmountMicros)
        }
        _products.value = loaded
    }

    override fun buy(activity: Activity, productId: String): BuyStart {
        val d = details[productId] ?: return BuyStart.UNAVAILABLE
        val product = BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(d)
        d.oneTimePurchaseOfferDetails?.offerToken?.let { product.setOfferToken(it) }
        val params = BillingFlowParams.newBuilder().setProductDetailsParamsList(listOf(product.build())).build()
        val result = client.launchBillingFlow(activity, params)
        return when (result.responseCode) {
            BillingResponseCode.OK -> BuyStart.STARTED
            BillingResponseCode.ITEM_ALREADY_OWNED -> BuyStart.ALREADY_OWNED
            else -> {
                log("No se ha podido abrir la compra", result)
                BuyStart.UNAVAILABLE
            }
        }
    }

    override suspend fun purchases(): List<StorePurchase>? {
        if (!connect()) return null
        val r = client.queryPurchasesAsync(QueryPurchasesParams.newBuilder().setProductType(ProductType.INAPP).build())
        if (r.billingResult.responseCode != BillingResponseCode.OK) {
            log("No se han podido consultar las compras", r.billingResult)
            return null
        }
        return r.purchasesList.map { it.toStore() }
    }

    override suspend fun consume(token: String): Boolean {
        if (!connect()) return false
        val r = client.consumePurchase(ConsumeParams.newBuilder().setPurchaseToken(token).build())
        return r.billingResult.responseCode == BillingResponseCode.OK
    }

    override suspend fun acknowledge(token: String): Boolean {
        if (!connect()) return false
        val r = client.acknowledgePurchase(AcknowledgePurchaseParams.newBuilder().setPurchaseToken(token).build())
        return r.responseCode == BillingResponseCode.OK
    }

    private fun update(result: BillingResult, purchases: List<Purchase>?): StoreUpdate = when (result.responseCode) {
        BillingResponseCode.OK -> StoreUpdate.Purchases(purchases.orEmpty().map { it.toStore() })
        BillingResponseCode.USER_CANCELED -> StoreUpdate.Cancelled
        BillingResponseCode.ITEM_ALREADY_OWNED -> StoreUpdate.AlreadyOwned
        else -> {
            log("La compra no ha terminado bien", result)
            StoreUpdate.Failed
        }
    }

    private fun log(what: String, result: BillingResult) = Log.w(TAG, "$what: ${result.responseCode} ${result.debugMessage}")

    private companion object {
        const val TAG = "SkiApp"
        const val CONNECT_TIMEOUT_MILLIS = 15_000L
    }
}

private fun Purchase.toStore() = StorePurchase(
    token = purchaseToken,
    products = products,
    state = when (purchaseState) {
        Purchase.PurchaseState.PURCHASED -> PurchaseState.PURCHASED
        Purchase.PurchaseState.PENDING -> PurchaseState.PENDING
        else -> PurchaseState.UNKNOWN
    },
    acknowledged = isAcknowledged,
    quantity = quantity,
)
