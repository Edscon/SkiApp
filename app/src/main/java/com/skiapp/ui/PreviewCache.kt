package com.skiapp.ui

import com.skiapp.engine.BuyMode
import com.skiapp.engine.Economy
import com.skiapp.engine.GameState
import com.skiapp.engine.Preview
import com.skiapp.engine.Purchase

/**
 * Lo que enseñan las tarjetas y no hace falta calcular en cada tick (10 veces por segundo), como
 * «Ingresos ahora». Cada valor se guarda con su clave (la compra, con su modo ×1 / ×10 / Máx) y
 * se renueva cuando cambia lo comprado, como mucho una vez por segundo de juego. En Máx, como la
 * cantidad depende del dinero, también cada segundo aunque no se compre nada.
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
