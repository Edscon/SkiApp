package com.skiapp.data

/** Generador de afluencia: cada unidad trae [rate] esquiadores por minuto. */
data class GeneratorDef(val id: String, val baseCost: Double, val rate: Double)

/** Servicio: cada unidad añade [spend] € de gasto por esquiador atendido. */
data class ServiceDef(val id: String, val zone: Int, val baseCost: Double, val spend: Double)

/** Tipo de remonte. [capacity] en esq/min, [speed] en unidades de mapa por segundo (solo visual). */
data class LiftTypeDef(val id: String, val seats: Int, val capacity: Double, val speed: Float, val cost: Double)

/**
 * Zona de la estación: abrirla multiplica los precios (forfait y gasto en servicios) y habilita sus
 * ranuras, cuyos remontes y pistas tienen más capacidad ([capacityMult]) y cuestan más ([costMult]).
 */
data class ZoneDef(val zone: Int, val unlockCost: Double, val priceMult: Double, val capacityMult: Double, val costMult: Double)

/** Efecto de una mejora única. */
sealed interface Effect {
    data class ClickMult(val mult: Double) : Effect
    data class ClickIncomeShare(val add: Double) : Effect
    data class DemandMult(val mult: Double) : Effect
    data class GeneratorMult(val id: String, val mult: Double) : Effect
    data class ServiceMult(val id: String, val mult: Double) : Effect
    data class LiftCapacityMult(val mult: Double) : Effect
    data class SlopeCapacityMult(val mult: Double) : Effect
    data class TicketMult(val mult: Double) : Effect
    data class SatisfactionFloor(val min: Double) : Effect
    data class QueueTolerance(val mult: Double) : Effect
    data class OfflineHours(val add: Double) : Effect
}

/** Requisito para que una mejora aparezca. */
sealed interface Req {
    data class Earned(val amount: Double) : Req
    data class Generator(val id: String, val count: Int) : Req
    data class Service(val id: String, val count: Int) : Req
    data class Zone(val zone: Int) : Req
    data class SlopesOpen(val count: Int) : Req
    data class LiftLevels(val total: Int) : Req
    data class Taps(val count: Long) : Req
}

data class UpgradeDef(val id: String, val cost: Double, val effect: Effect, val reqs: List<Req>)

/** Efecto permanente de una ventaja de la tienda de Cristales. */
sealed interface PerkEffect {
    /** Cada temporada empieza con este dinero. */
    data class StartMoney(val amount: Double) : PerkEffect
    /** Cada temporada empieza con [count] unidades del generador [id]. */
    data class StartGenerators(val id: String, val count: Int) : PerkEffect
    /** El primer remonte empieza [levels] tipos más arriba. */
    data class StartLiftLevels(val levels: Int) : PerkEffect
    /** Cada temporada empieza con la zona [zone] ya abierta. */
    data class StartZone(val zone: Int) : PerkEffect
    data class OfflineHours(val add: Double) : PerkEffect
    /** Las mejoras únicas cuestan esta fracción de su precio. */
    data class UpgradeDiscount(val mult: Double) : PerkEffect
    /** Cada cierre de temporada da este múltiplo de Cristales. */
    data class CrystalMult(val mult: Double) : PerkEffect
    /** Las nubes de las nevadas pasan este múltiplo de veces más a menudo. */
    data class CloudFrequency(val mult: Double) : PerkEffect
}

/** Ventaja permanente: se compra una vez con Cristales y vale para todas las temporadas. */
data class PerkDef(val id: String, val cost: Long, val effect: PerkEffect)

/**
 * Lo que pide un logro. Lo que depende de la temporada (unidades, remontes, ingresos…) vale en
 * cualquier temporada; lo de la partida (toques, temporadas, Cristales, ventajas) se acumula.
 */
sealed interface Goal {
    data class Generator(val id: String, val count: Int) : Goal
    /** Unidades de servicio en total. */
    data class Services(val count: Int) : Goal
    /** Al menos una unidad de cada servicio de la estación. */
    data object AllServices : Goal
    /** Al menos una unidad de este servicio. */
    data class Service(val id: String) : Goal
    /** Algún remonte de este tipo o de uno superior. */
    data class LiftType(val id: String) : Goal
    /** Colores distintos de pista abiertos a la vez. */
    data class Colors(val count: Int) : Goal
    /** Alguna pista abierta de esta dificultad. */
    data class SlopeColor(val difficulty: Difficulty) : Goal
    /** Mejoras únicas compradas en la temporada. */
    data class Upgrades(val count: Int) : Goal
    data class Zone(val station: Int, val zone: Int) : Goal
    /** Esquiadores atendidos por minuto. */
    data class Served(val perMinute: Double) : Goal
    /** Ingresos por segundo. */
    data class Income(val perSecond: Double) : Goal
    /** Toques en la Taquilla en toda la partida. */
    data class Taps(val count: Long) : Goal
    data class Stars(val stars: Double) : Goal
    data class Seasons(val count: Int) : Goal
    data class Perks(val count: Int) : Goal
    /** Cristales ganados en total. */
    data class Crystals(val count: Long) : Goal
    /** Haber estrenado esta estación. */
    data class Station(val id: Int) : Goal
}

/** Logro: un objetivo sencillo que, una vez cumplido, da +1 % de ingresos para siempre. */
data class AchievementDef(val id: String, val goal: Goal)

/**
 * TODOS los números de balance del juego. Están documentados en docs/balance.md.
 * Para ajustar el ritmo, toca este archivo y ejecuta el test de ritmo con la partida entera
 * (`./gradlew test -Ppacing`: PacingTest y PacingFullGameTest).
 */
object Balance {
    // --- Tiempo ---
    const val TICK_SECONDS = 0.1
    const val AUTOSAVE_SECONDS = 15.0

    // --- Dinero infinito (Ajustes; se enciende solo en la versión de pruebas) ---
    /** Lo que hay en la cartera mientras está encendido: más que la compra más cara del juego. */
    const val INFINITE_MONEY = 1e18

    // --- Taquilla (clic) ---
    const val BASE_TICKET_PRICE = 5.0
    /** Parte de los ingresos/s que suma cada toque (1 %), ampliable con mejoras. */
    const val BASE_CLICK_INCOME_SHARE = 0.01

    // --- Satisfacción y reputación ---
    const val REP_START = 2.5
    const val REP_MAX = 5.0
    /** Constante de tiempo: la reputación recorre ~95 % del camino en 3·τ = 60 s. */
    const val REP_TAU_SECONDS = 20.0
    const val REP_MULT_MIN = 0.5
    const val REP_MULT_MAX = 1.5
    /**
     * Bonus de afluencia según colores distintos de pista abiertos (índice = nº de colores). El
     * Snowpark de la Gran Estación es el quinto color.
     */
    val VARIETY_BONUS = doubleArrayOf(0.0, 0.0, 0.10, 0.25, 0.50, 0.75)

    // --- Progreso offline ---
    const val OFFLINE_CAP_HOURS = 4.0
    /** Ausencias más cortas se suman en silencio, sin el aviso «Mientras no estabas…». */
    const val OFFLINE_REPORT_MIN_SECONDS = 60.0

    // --- Afluencia (generadores) ---
    /**
     * Cada unidad cuesta un 25 % más que la anterior. Los precios base están hechos para que subir la
     * demanda cueste más o menos lo mismo que subir la capacidad: así no es fácil pasarse (ver
     * docs/balance.md §4).
     */
    const val GENERATOR_GROWTH = 1.25
    val MILESTONES = intArrayOf(10, 25, 50, 100)
    val generators: List<GeneratorDef> = listOf(
        GeneratorDef("taquillero", 20.0, 2.0),
        GeneratorDef("cartel", 220.0, 9.0),
        GeneratorDef("web", 15_000.0, 48.0),
        GeneratorDef("autobus", 600_000.0, 250.0),
        GeneratorDef("agencia", 22_000_000.0, 1_300.0),
        GeneratorDef("hotel", 500_000_000.0, 7_000.0),
        GeneratorDef("tren", 8_000_000_000.0, 38_000.0),
        GeneratorDef("aeropuerto", 240_000_000_000.0, 210_000.0),
    )

    // --- Servicios (gasto por esquiador) ---
    const val SERVICE_GROWTH = 1.25
    val services: List<ServiceDef> = listOf(
        ServiceDef("cafeteria", 1, 200.0, 0.5),
        ServiceDef("alquiler", 1, 2_200.0, 1.5),
        ServiceDef("escuela", 2, 28_000.0, 4.5),
        ServiceDef("tienda", 2, 380_000.0, 13.0),
        ServiceDef("restaurante", 3, 300_000_000.0, 40.0),
        ServiceDef("apres", 3, 4_000_000_000.0, 120.0),
    )

    // --- Remontes ---
    val liftTypes: List<LiftTypeDef> = listOf(
        LiftTypeDef("cinta", seats = 1, capacity = 10.0, speed = 0.012f, cost = 60.0),
        LiftTypeDef("telesqui", seats = 1, capacity = 24.0, speed = 0.018f, cost = 120.0),
        LiftTypeDef("telesilla2", seats = 2, capacity = 60.0, speed = 0.022f, cost = 900.0),
        LiftTypeDef("telesilla4", seats = 4, capacity = 150.0, speed = 0.026f, cost = 6_500.0),
        LiftTypeDef("telesilla6", seats = 6, capacity = 380.0, speed = 0.032f, cost = 48_000.0),
        LiftTypeDef("telecabina", seats = 8, capacity = 950.0, speed = 0.038f, cost = 350_000.0),
    )
    /** Más allá de la telecabina: cada nivel extra ("Telecabina +1, +2…") multiplica capacidad y coste. */
    const val LIFT_EXTRA_CAPACITY_GROWTH = 1.5
    const val LIFT_EXTRA_COST_GROWTH = 2.5

    // --- Pistas ---
    /** Capacidad (esq/min) de una pista de nivel 1 en la zona 1, por tipo. */
    val slopeBaseCapacity = mapOf(
        Difficulty.GREEN to 12.0, Difficulty.BLUE to 16.0, Difficulty.RED to 20.0, Difficulty.BLACK to 24.0,
        Difficulty.PARK to 20.0,
    )
    /** Coste de abrir una pista en la zona 1, por tipo. */
    val slopeOpenCost = mapOf(
        Difficulty.GREEN to 50.0, Difficulty.BLUE to 300.0, Difficulty.RED to 2_500.0, Difficulty.BLACK to 15_000.0,
        Difficulty.PARK to 8_000.0,
    )
    /** Cada nivel multiplica la capacidad de la pista por este valor… */
    const val SLOPE_LEVEL_CAPACITY_GROWTH = 1.6
    /** …y el coste del siguiente nivel por este otro. */
    const val SLOPE_LEVEL_COST_GROWTH = 2.2
    /** Coste del nivel 2 respecto al coste de apertura. */
    const val SLOPE_FIRST_UPGRADE_FACTOR = 1.5
    /** Velocidad de bajada (unidades de mapa/s, solo visual). */
    val slopeSkiSpeed = mapOf(
        Difficulty.GREEN to 0.030f, Difficulty.BLUE to 0.038f, Difficulty.RED to 0.046f, Difficulty.BLACK to 0.055f,
        Difficulty.PARK to 0.034f,
    )

    // --- Zonas (primera estación) ---
    val zones: List<ZoneDef> = listOf(
        ZoneDef(1, unlockCost = 0.0, priceMult = 1.0, capacityMult = 1.0, costMult = 1.0),
        ZoneDef(2, unlockCost = 100_000.0, priceMult = 2.5, capacityMult = 5.0, costMult = 120.0),
        ZoneDef(3, unlockCost = 8_000_000_000.0, priceMult = 7.5, capacityMult = 60.0, costMult = 900.0),
    )

    // --- Temporadas y Cristales ---
    /** Cada Cristal ganado da este bonus de ingresos para siempre (+2 %), aunque se gaste. */
    const val CRYSTAL_BONUS = 0.02
    /**
     * Cristales al cerrar una temporada: ⌊K · (ganado en la temporada / base)^P⌋. Una raíz octava:
     * ganar mil veces más da algo más del doble de Cristales, así que alargar la temporada compensa
     * cada vez menos y llega un momento en que conviene cerrarla (ver docs/balance.md).
     */
    const val CRYSTAL_K = 7.0
    const val CRYSTAL_P = 1.0 / 8.0
    const val CRYSTAL_BASE = 1e9

    /** Tienda de ventajas, de la más barata a la más cara. */
    val perks: List<PerkDef> = listOf(
        PerkDef("capital", 5, PerkEffect.StartMoney(50_000.0)),
        PerkDef("plantilla", 10, PerkEffect.StartGenerators("taquillero", 10)),
        PerkDef("telesilla", 20, PerkEffect.StartLiftLevels(2)),
        PerkDef("vigilantes", 30, PerkEffect.OfflineHours(4.0)),
        PerkDef("nevadas", 40, PerkEffect.CloudFrequency(2.0)),
        PerkDef("ofertas", 60, PerkEffect.UpgradeDiscount(0.5)),
        PerkDef("prensa", 100, PerkEffect.CrystalMult(1.1)),
        PerkDef("zona2", 150, PerkEffect.StartZone(2)),
    )

    // --- Nevadas ---
    /**
     * Cada 8–15 min de juego activo (al azar) cruza el cielo una nube durante 20 s. La primera de
     * cada temporada sale a los 8 min. Tocarla desata una nevada: ×3 ingresos durante 1 min.
     */
    const val CLOUD_MIN_SECONDS = 8 * 60.0
    const val CLOUD_MAX_SECONDS = 15 * 60.0
    const val CLOUD_SECONDS = 20.0
    const val SNOW_SECONDS = 60.0
    const val SNOW_MULT = 3.0

    // --- Anuncios recompensados (siempre opcionales) ---
    /**
     * Turbo: ingresos ×2 mientras dure. Cada anuncio suma 1 h, hasta 4 h, y sigue corriendo con la
     * app cerrada. Los anuncios aparecen desde que se abre la Zona media por primera vez.
     */
    const val TURBO_MULT = 2.0
    const val TURBO_SECONDS = 3600.0
    const val TURBO_MAX_SECONDS = 4 * 3600.0
    /** Cerrar la temporada viendo un anuncio da este múltiplo de Cristales (+25 %). */
    const val AD_CRYSTAL_MULT = 1.25

    // --- Logros ---
    /** Cada logro conseguido da este bonus de ingresos para siempre (+1 %). */
    const val ACHIEVEMENT_BONUS = 0.01
    /** Más o menos en el orden en que llegan: primero los de la primera hora. */
    val achievements: List<AchievementDef> = listOf(
        AchievementDef("taquillero", Goal.Generator("taquillero", 1)),
        AchievementDef("mejora", Goal.Upgrades(1)),
        AchievementDef("servicio", Goal.Services(1)),
        AchievementDef("telesilla", Goal.LiftType("telesilla2")),
        AchievementDef("estrellas", Goal.Stars(4.95)),
        AchievementDef("forfaits", Goal.Taps(1_000)),
        AchievementDef("zona_media", Goal.Zone(1, 2)),
        AchievementDef("euros_1k", Goal.Income(1_000.0)),
        AchievementDef("esq_1k", Goal.Served(1_000.0)),
        AchievementDef("telecabina", Goal.LiftType("telecabina")),
        AchievementDef("euros_1m", Goal.Income(1e6)),
        AchievementDef("mejoras_15", Goal.Upgrades(15)),
        AchievementDef("esq_100k", Goal.Served(100_000.0)),
        AchievementDef("cumbre", Goal.Zone(1, 3)),
        AchievementDef("colores", Goal.Colors(4)),
        AchievementDef("servicios", Goal.AllServices),
        AchievementDef("euros_1b", Goal.Income(1e9)),
        AchievementDef("temporada", Goal.Seasons(1)),
        AchievementDef("ventaja", Goal.Perks(1)),
        AchievementDef("gran_estacion", Goal.Station(2)),
        AchievementDef("teleferico", Goal.LiftType("teleferico")),
        AchievementDef("snowpark", Goal.SlopeColor(Difficulty.PARK)),
        AchievementDef("glaciar", Goal.Zone(2, 3)),
        AchievementDef("euros_1t", Goal.Income(1e12)),
        AchievementDef("picos", Goal.Zone(2, 4)),
        AchievementDef("helisqui", Goal.Service("helisqui")),
        AchievementDef("cristales_100", Goal.Crystals(100)),
        AchievementDef("cristales_300", Goal.Crystals(300)),
        AchievementDef("temporadas_10", Goal.Seasons(10)),
        AchievementDef("tienda", Goal.Perks(perks.size)),
    )

    // --- Mejoras únicas ---
    /**
     * La mejora ×2 de un generador ([Effect.GeneratorMult]) cuesta 150 veces su precio base, más o
     * menos la mitad de lo que costarían otras 10 unidades: si no, en cuanto sale, sube la demanda la
     * mitad de la capacidad por unos segundos de ingresos.
     */
    const val GENERATOR_UPGRADE_COST = 150.0

    /** Precio de la mejora ×2 del generador [id] de [gens]: [GENERATOR_UPGRADE_COST] veces su precio base. */
    private fun boostCost(gens: List<GeneratorDef>, id: String): Double =
        GENERATOR_UPGRADE_COST * gens.first { it.id == id }.baseCost

    val upgrades: List<UpgradeDef> = listOf(
        UpgradeDef("tpv", 60.0, Effect.ClickMult(2.0), listOf(Req.Taps(25))),
        UpgradeDef("uniformes", boostCost(generators, "taquillero"), Effect.GeneratorMult("taquillero", 2.0), listOf(Req.Generator("taquillero", 10))),
        UpgradeDef("engrase", 1_200.0, Effect.LiftCapacityMult(1.25), listOf(Req.LiftLevels(3))),
        UpgradeDef("pisapistas", 2_500.0, Effect.SlopeCapacityMult(1.2), listOf(Req.SlopesOpen(3))),
        UpgradeDef("luminosos", boostCost(generators, "cartel"), Effect.GeneratorMult("cartel", 2.0), listOf(Req.Generator("cartel", 10))),
        UpgradeDef("forfait_digital", 7_500.0, Effect.DemandMult(1.25), listOf(Req.Earned(5_000.0))),
        UpgradeDef("menu", 10_000.0, Effect.ServiceMult("cafeteria", 2.0), listOf(Req.Service("cafeteria", 10))),
        UpgradeDef("fidelidad", 15_000.0, Effect.ClickIncomeShare(0.02), listOf(Req.Taps(500))),
        UpgradeDef("web_idiomas", boostCost(generators, "web"), Effect.GeneratorMult("web", 2.0), listOf(Req.Generator("web", 10))),
        UpgradeDef("premium", 80_000.0, Effect.ServiceMult("alquiler", 2.0), listOf(Req.Service("alquiler", 10))),
        UpgradeDef("megafonia", 100_000.0, Effect.QueueTolerance(1.1), listOf(Req.Earned(60_000.0))),
        UpgradeDef("canones", 250_000.0, Effect.SatisfactionFloor(0.6), listOf(Req.Zone(2))),
        UpgradeDef("vigilancia", 300_000.0, Effect.OfflineHours(4.0), listOf(Req.Zone(2))),
        UpgradeDef("autobuses_e", boostCost(generators, "autobus"), Effect.GeneratorMult("autobus", 2.0), listOf(Req.Generator("autobus", 10))),
        UpgradeDef("torniquetes", 800_000.0, Effect.LiftCapacityMult(1.25), listOf(Req.Zone(2), Req.LiftLevels(8))),
        UpgradeDef("patrulla", 1_200_000.0, Effect.SlopeCapacityMult(1.25), listOf(Req.SlopesOpen(6))),
        UpgradeDef("temporada", 2_000_000.0, Effect.TicketMult(1.5), listOf(Req.Zone(2), Req.Earned(1_000_000.0))),
        UpgradeDef("monitores", 3_000_000.0, Effect.ServiceMult("escuela", 2.0), listOf(Req.Service("escuela", 10))),
        UpgradeDef("paquetes", boostCost(generators, "agencia"), Effect.GeneratorMult("agencia", 2.0), listOf(Req.Generator("agencia", 10))),
        UpgradeDef("app", 10_000_000.0, Effect.ClickIncomeShare(0.03), listOf(Req.Taps(2_000))),
        UpgradeDef("escaparate", 40_000_000.0, Effect.ServiceMult("tienda", 2.0), listOf(Req.Service("tienda", 10))),
        UpgradeDef("spa", boostCost(generators, "hotel"), Effect.GeneratorMult("hotel", 2.0), listOf(Req.Generator("hotel", 10))),
        UpgradeDef("marca", 150_000_000.0, Effect.TicketMult(2.0), listOf(Req.Zone(3))),
        UpgradeDef("tren_directo", boostCost(generators, "tren"), Effect.GeneratorMult("tren", 2.0), listOf(Req.Generator("tren", 10))),
        UpgradeDef("terraza", 10_000_000_000.0, Effect.ServiceMult("restaurante", 2.0), listOf(Req.Service("restaurante", 10))),
        UpgradeDef("vuelos", boostCost(generators, "aeropuerto"), Effect.GeneratorMult("aeropuerto", 2.0), listOf(Req.Generator("aeropuerto", 10))),
        UpgradeDef("dj", 150_000_000_000.0, Effect.ServiceMult("apres", 2.0), listOf(Req.Service("apres", 10))),
    )

    // --- Gran Estación ---
    /** Cristales ganados en total para poder estrenar la Gran Estación al cerrar una temporada. */
    const val GREAT_STATION_CRYSTALS = 90L
    /** La Gran Estación gana a otra escala: su base de la fórmula de Cristales es mayor. */
    const val GREAT_CRYSTAL_BASE = 1e12
    /** Teleférico: el tipo de remonte que sigue a la Telecabina, con cabinas grandes. */
    val teleferico = LiftTypeDef("teleferico", seats = 40, capacity = 1_600.0, speed = 0.050f, cost = 1_100_000.0)
    val greatZones: List<ZoneDef> = listOf(
        ZoneDef(1, unlockCost = 0.0, priceMult = 1.0, capacityMult = 1.0, costMult = 1.0),
        ZoneDef(2, unlockCost = 1e6, priceMult = 2.5, capacityMult = 5.0, costMult = 110.0),
        ZoneDef(3, unlockCost = 2.2e11, priceMult = 7.5, capacityMult = 60.0, costMult = 1_200.0),
        ZoneDef(4, unlockCost = 5e15, priceMult = 25.0, capacityMult = 800.0, costMult = 15_000.0),
    )
    /** Generadores y servicios que solo hay en la Gran Estación (se suman a los de siempre). */
    val greatGenerators: List<GeneratorDef> = listOf(
        GeneratorDef("ave", 1e13, 1_200_000.0),
        GeneratorDef("internacional", 1.4e14, 6_500_000.0),
    )
    val greatServices: List<ServiceDef> = listOf(
        ServiceDef("balneario", 3, 50_000_000_000.0, 360.0),
        ServiceDef("helisqui", 4, 700_000_000_000.0, 1_100.0),
    )
    /** Mejoras que solo hay en la Gran Estación (se suman a las de siempre). */
    val greatUpgrades: List<UpgradeDef> = listOf(
        UpgradeDef("freestyle", 10_000_000.0, Effect.DemandMult(1.25), listOf(Req.Zone(2))),
        UpgradeDef("forfait_lagos", 50_000_000.0, Effect.TicketMult(1.5), listOf(Req.Zone(2))),
        UpgradeDef("rampas", 200_000_000.0, Effect.SlopeCapacityMult(1.25), listOf(Req.Zone(2), Req.SlopesOpen(9))),
        UpgradeDef("app_gran", 1_000_000_000.0, Effect.ClickIncomeShare(0.05), listOf(Req.Taps(5_000))),
        UpgradeDef("cabinas_xl", 20_000_000_000.0, Effect.LiftCapacityMult(1.25), listOf(Req.Zone(3))),
        UpgradeDef("ave_express", boostCost(greatGenerators, "ave"), Effect.GeneratorMult("ave", 2.0), listOf(Req.Generator("ave", 10))),
        UpgradeDef("pisapistas_gps", 50_000_000_000.0, Effect.SlopeCapacityMult(1.25), listOf(Req.Zone(3))),
        UpgradeDef("hub", boostCost(greatGenerators, "internacional"), Effect.GeneratorMult("internacional", 2.0), listOf(Req.Generator("internacional", 10))),
        UpgradeDef("forfait_glaciar", 500_000_000_000.0, Effect.TicketMult(2.0), listOf(Req.Zone(3))),
        UpgradeDef("colas_vip", 1e12, Effect.QueueTolerance(1.2), listOf(Req.Zone(3))),
        UpgradeDef("termas", 5e12, Effect.ServiceMult("balneario", 2.0), listOf(Req.Service("balneario", 10))),
        UpgradeDef("heli_doble", 7e13, Effect.ServiceMult("helisqui", 2.0), listOf(Req.Service("helisqui", 10))),
        UpgradeDef("campeonato", 1e14, Effect.DemandMult(1.5), listOf(Req.Earned(1e14))),
        UpgradeDef("innivacion", 3e16, Effect.SatisfactionFloor(0.75), listOf(Req.Zone(4))),
        UpgradeDef("forfait_picos", 5e16, Effect.TicketMult(2.0), listOf(Req.Zone(4))),
    )

    // --- Simulación visual de puntos ---
    /** Bajadas que hace de media cada esquiador (entre 3 y 6). */
    const val LAPS_MIN = 3
    const val LAPS_MAX = 6
    /** Puntos a la vez, con los que van tapados en estaciones y cabinas (la escala deja unos 200 a la vista). */
    const val MAX_DOTS = 400
}
