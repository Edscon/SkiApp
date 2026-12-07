package com.skiapp.engine

/**
 * Desbloqueo progresivo de la interfaz: al empezar solo se ofrece el Taquillero, y las pestañas
 * y tarjetas aparecen cuando empiezan a ser útiles. Lo desvelado se guarda y ya no desaparece.
 */
object Unlocks {
    const val TAB_LIFTS = "tab:lifts"
    const val TAB_SLOPES = "tab:slopes"
    const val TAB_SERVICES = "tab:services"
    const val TAB_UPGRADES = "tab:upgrades"

    const val ZONE_PREFIX = "zone:"

    /** Anuncios recompensados (Turbo, «Doblar», +25 % de Cristales): desde la primera Zona media. */
    const val ADS = "ads"

    fun generatorKey(id: String) = "gen:$id"
    fun serviceKey(id: String) = "svc:$id"
    fun zoneKey(zone: Int) = "$ZONE_PREFIX$zone"

    /** Fracción del coste ganada en total a partir de la cual se enseña una tarjeta nueva. */
    private const val PREVIEW_FRACTION = 0.35

    fun update(s: GameState, eco: Economy): GameState {
        val add = ArrayList<String>(0)
        // Con el dinero infinito (para probar), lo que se desvela al ganar dinero sale ya.
        val earned = if (s.infiniteMoney) Double.POSITIVE_INFINITY else s.totalEarned
        fun reveal(key: String) {
            if (key !in s.revealed) add += key
        }

        val st = s.station
        val gens = st.generators
        for (i in gens.indices) {
            val g = gens[i]
            if (i == 0 || (s.generatorCount(gens[i - 1].id) >= 1 && earned >= g.baseCost * PREVIEW_FRACTION)) {
                reveal(generatorKey(g.id))
            }
        }

        // Remontes: cuando la estación empieza a llenarse (o ya hay dinero para mejorar).
        if (eco.occupancy >= 0.8 || eco.bottleneck != Bottleneck.NONE || earned >= 120.0) reveal(TAB_LIFTS)
        // Pistas: cuando son el cuello de botella o ya se han mejorado remontes.
        if (eco.bottleneck == Bottleneck.SLOPES || s.lifts.values.sum() >= 3 || s.zone >= 2) reveal(TAB_SLOPES)

        val svcs = st.services
        if (earned >= svcs[0].baseCost * 0.6) reveal(TAB_SERVICES)
        for (i in svcs.indices) {
            val sv = svcs[i]
            val prevOk = i == 0 || s.serviceCount(svcs[i - 1].id) >= 1
            if (s.zone >= sv.zone && prevOk && earned >= sv.baseCost * PREVIEW_FRACTION) reveal(serviceKey(sv.id))
        }

        if (st.upgrades.any { GameEngine.upgradeVisible(s, it) }) reveal(TAB_UPGRADES)

        // Primero, que se enganche: los anuncios no aparecen hasta abrir la Zona media.
        if (s.zone >= 2 || s.progress.seasons > 0) reveal(ADS)

        val next = GameEngine.nextZone(s)
        if (next != null && earned >= next.unlockCost * 0.25) reveal(zoneKey(next.zone))

        return if (add.isEmpty()) s else s.copy(revealed = s.revealed + add)
    }
}
