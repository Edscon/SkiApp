package com.skiapp.ui

import com.skiapp.engine.BuyMode
import com.skiapp.engine.CapacityOffer
import com.skiapp.engine.Economy
import com.skiapp.engine.GameState
import com.skiapp.engine.Preview
import com.skiapp.engine.Purchase
import kotlin.math.floor

/**
 * Lo que enseñan las tarjetas y no hace falta calcular en cada tick (10 veces por segundo):
 * «Ingresos ahora» y la estrella de la mejor opción.
 *
 * «Ingresos ahora» se guarda con su clave (la compra, con su modo ×1 / ×10 / Máx) y se renueva
 * cuando cambia lo comprado, como mucho una vez por segundo de juego. En Máx, como la cantidad
 * depende del dinero, también cada segundo aunque no se compre nada.
 */
class PreviewCache(private val intervalSeconds: Double = 1.0) {
    private class Entry(val value: Any?, val at: Double)

    private val entries = HashMap<Any, Entry>()
    private var lastState: GameState? = null
    private var bought: Bought? = null
    private var refreshedAt = Double.NEGATIVE_INFINITY

    /** Cuántas veces se ha calculado un valor: lo miran los tests. */
    var computations = 0
        private set

    /** El valor de [key] en [s]: [compute] solo corre si no lo hay o si toca renovarlo. */
    @Suppress("UNCHECKED_CAST")
    fun <T> get(s: GameState, key: Any, followsMoney: Boolean, compute: () -> T): T {
        val now = s.lifetimeSeconds
        if (s !== lastState) {
            lastState = s
            val b = Bought.of(s)
            if (b != bought && now - refreshedAt >= intervalSeconds) {
                entries.clear()
                bought = b
                refreshedAt = now
            }
        }
        val e = entries[key]
        if (e != null && !(followsMoney && now - e.at >= intervalSeconds)) return e.value as T
        val value = compute()
        computations++
        entries[key] = Entry(value, now)
        return value
    }

    /** «Ingresos ahora» de la tarjeta de [p] ([Preview.incomeChange]). */
    fun incomeChange(s: GameState, eco: Economy, p: Purchase): Double? =
        get(s, p, followsMoney = p.mode == BuyMode.MAX) { Preview.incomeChange(s, eco, p) }

    private var starKey: Star? = null
    private var star: CapacityOffer? = null

    /**
     * La mejor opción para la capacidad en el modo [mode], la de la estrella
     * ([Preview.bestCapacityOffer]). Solo depende de lo comprado y, en Máx, del dinero: se
     * recalcula en cuanto cambia lo comprado (sin esperar al segundo, porque el aviso de cuello de
     * botella lleva a ella) y, en Máx, una vez por segundo.
     */
    fun bestCapacityOffer(s: GameState, eco: Economy, mode: BuyMode): CapacityOffer? {
        val key = Star(Bought.of(s), mode, if (mode == BuyMode.MAX) floor(s.lifetimeSeconds / intervalSeconds) else 0.0)
        if (key != starKey) {
            starKey = key
            star = Preview.bestCapacityOffer(s, eco, mode)
            computations++
        }
        return star
    }

    /** Lo que decide la estrella: lo comprado, el modo y, en Máx, el segundo de juego. */
    private data class Star(val bought: Bought, val mode: BuyMode, val second: Double)

    /**
     * Lo comprado y lo desvelado: si no cambia, lo que enseñan las tarjetas tampoco (salvo en Máx).
     * Los mapas de la partida solo se copian al cambiar, así que compararlos casi siempre es
     * comparar referencias.
     */
    private data class Bought(
        val station: Int,
        val zone: Int,
        val generators: Map<String, Int>,
        val services: Map<String, Int>,
        val lifts: Map<String, Int>,
        val slopes: Map<String, Int>,
        val upgrades: Set<String>,
        val perks: Set<String>,
        val revealed: Set<String>,
    ) {
        companion object {
            fun of(s: GameState) = Bought(
                s.progress.station, s.zone, s.generators, s.services, s.lifts, s.slopes, s.upgrades,
                s.progress.perks, s.revealed,
            )
        }
    }
}
