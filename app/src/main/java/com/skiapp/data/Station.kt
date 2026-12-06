package com.skiapp.data

/**
 * Una estación: su mapa y sus tablas. El motor es el mismo para todas, así que una estación nueva
 * se añade solo con datos (un mapa y sus números en [Balance]).
 */
class StationDef(
    val id: Int,
    val map: MountainMap,
    val zones: List<ZoneDef>,
    val generators: List<GeneratorDef>,
    val services: List<ServiceDef>,
    /** Tipos de remonte en orden; más allá del último, «último +k». */
    val liftTypes: List<LiftTypeDef>,
    val upgrades: List<UpgradeDef>,
    /** Base de la fórmula de Cristales: cada estación gana a su escala. */
    val crystalBase: Double,
    /** Cristales ganados en total para poder estrenarla al cerrar una temporada. */
    val unlockCrystals: Long = 0,
) {
    val lastZone: Int get() = zones.size
    val maxLiftType: Int get() = liftTypes.size - 1

    private val generatorById = generators.associateBy { it.id }
    private val serviceById = services.associateBy { it.id }
    private val upgradeById = upgrades.associateBy { it.id }

    fun zone(z: Int): ZoneDef = zones[(z - 1).coerceIn(0, zones.size - 1)]
    fun generator(id: String): GeneratorDef = generatorById.getValue(id)
    fun service(id: String): ServiceDef = serviceById.getValue(id)
    fun upgrade(id: String): UpgradeDef? = upgradeById[id]
    fun hasGenerator(id: String): Boolean = id in generatorById
    fun hasService(id: String): Boolean = id in serviceById
}

/** Las estaciones del juego, en el orden en que se estrenan. */
object Stations {
    val first = StationDef(
        id = 1,
        map = FirstMountain.map,
        zones = Balance.zones,
        generators = Balance.generators,
        services = Balance.services,
        liftTypes = Balance.liftTypes,
        upgrades = Balance.upgrades,
        crystalBase = Balance.CRYSTAL_BASE,
    )

    /** La Gran Estación: el mismo juego, más grande, con contenido nuevo. */
    val great = StationDef(
        id = 2,
        map = GreatMountain.map,
        zones = Balance.greatZones,
        generators = Balance.generators + Balance.greatGenerators,
        services = Balance.services + Balance.greatServices,
        liftTypes = Balance.liftTypes + Balance.teleferico,
        upgrades = Balance.upgrades + Balance.greatUpgrades,
        crystalBase = Balance.GREAT_CRYSTAL_BASE,
        unlockCrystals = Balance.GREAT_STATION_CRYSTALS,
    )

    val all: List<StationDef> = listOf(first, great)

    fun get(id: Int): StationDef = all[(id - 1).coerceIn(0, all.size - 1)]

    /** La estación que se puede estrenar después de [id], o null si es la última. */
    fun next(id: Int): StationDef? = all.getOrNull(id)
}
