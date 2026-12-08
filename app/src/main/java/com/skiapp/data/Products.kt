package com.skiapp.data

/** Lo que da un producto de la tienda con dinero real. */
sealed interface ProductEffect {
    /**
     * Cristales para gastar en ventajas. Van a los que se gastan, nunca a los ganados: no suben el
     * bonus de ingresos ni cuentan para la Gran Estación.
     */
    data class Crystals(val amount: Long) : ProductEffect

    /** Ingresos ×2 para siempre, también en los toques y con la app cerrada. Se suma al Turbo y a la nevada. */
    data object DoubleIncome : ProductEffect
}

/** Un producto de Google Play: los packs de Cristales se consumen y se pueden volver a comprar; el ×2, no. */
data class ProductDef(val id: String, val effect: ProductEffect) {
    val consumable: Boolean get() = effect is ProductEffect.Crystals

    /** Cristales que da (0 si no son Cristales). */
    val crystals: Long get() = (effect as? ProductEffect.Crystals)?.amount ?: 0L
}

/**
 * La tienda con dinero real (docs/tienda.md). Los precios no están aquí: los pone Google Play en
 * cada país y la app los enseña tal cual.
 */
object Products {
    const val HANDFUL = "cristales_25"
    const val SACK = "cristales_80"
    const val CHEST = "cristales_200"
    const val OFFER = "cristales_oferta"
    const val DOUBLE = "ingresos_x2"

    /** Los tres packs, de menor a mayor. */
    val packs = listOf(
        ProductDef(HANDFUL, ProductEffect.Crystals(25)),
        ProductDef(SACK, ProductEffect.Crystals(80)),
        ProductDef(CHEST, ProductEffect.Crystals(200)),
    )

    /** La oferta del día: al precio del Saco, un 50 % más de Cristales. */
    val offer = ProductDef(OFFER, ProductEffect.Crystals(120))

    /** La oferta se compara con este pack: cuesta lo mismo y da más. */
    const val OFFER_BASE = SACK

    val double = ProductDef(DOUBLE, ProductEffect.DoubleIncome)

    val all: List<ProductDef> = packs + offer + double

    fun get(id: String): ProductDef? = all.firstOrNull { it.id == id }

    /** Lo que multiplica el ×2 los ingresos y los toques. */
    const val DOUBLE_MULT = 2.0

    /** La oferta no sale hasta haber jugado esto en total (la estadística «Tiempo de juego»). */
    const val OFFER_MIN_PLAY_SECONDS = 30 * 60.0

    /** El aviso de la oferta se va solo a los 10 s. */
    const val OFFER_BANNER_MILLIS = 10_000L

    /** Ni la oferta ni ningún aviso de venta en los 10 s siguientes a una compra. */
    const val QUIET_AFTER_PURCHASE_MILLIS = 10_000L
}
