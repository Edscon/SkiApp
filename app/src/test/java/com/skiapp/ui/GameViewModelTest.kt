package com.skiapp.ui

import com.skiapp.billing.FakeStore
import com.skiapp.billing.NoStore
import com.skiapp.billing.Store
import com.skiapp.data.Balance
import com.skiapp.data.LoadResult
import com.skiapp.data.Products
import com.skiapp.data.SaveStore
import com.skiapp.data.Stations
import com.skiapp.engine.BuyMode
import com.skiapp.engine.Economy
import com.skiapp.engine.GameEngine
import com.skiapp.engine.GameState
import com.skiapp.engine.Grant
import com.skiapp.engine.Progress
import com.skiapp.engine.PurchaseState
import com.skiapp.engine.StorePurchase
import com.skiapp.engine.Unlocks
import com.skiapp.engine.Weather
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.ZoneOffset

/**
 * Ciclo de vida de la partida en el ViewModel, con relojes y guardado de prueba: cargar, jugar,
 * autoguardar, cerrar, volver horas después y reiniciar.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class GameViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    /** Reloj de pared (ms) que el test mueve a mano. */
    private var now = 1_700_000_000_000L

    private class MemoryStore(var saved: GameState? = null, val unreadable: Boolean = false) : SaveStore {
        var writes = 0
        /** Con true, guardar ya falla (disco lleno): las compras no se consumen. */
        var failNow = false
        override suspend fun load(): LoadResult = when {
            unreadable -> LoadResult.Unreadable
            else -> saved?.let { LoadResult.Saved(it) } ?: LoadResult.Empty
        }
        override fun persist(state: GameState) {
            saved = state
            writes++
        }
        override suspend fun persistNow(state: GameState): Boolean {
            if (failNow) return false
            persist(state)
            return true
        }
    }

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    /** Los VM que crea el test: [vmTest] los para todos al acabar. */
    private val vms = ArrayList<GameViewModel>()

    private fun TestScope.newVm(store: SaveStore, shop: Store = NoStore) =
        GameViewModel(
            store, shop, wallClock = { now }, monoClock = { testScheduler.currentTime * 1_000_000L }, zone = { ZoneOffset.UTC },
        ).also { vms += it }

    /**
     * Como [runTest], pero al acabar para el bucle de ticks de todos los VM del test, también si falla
     * una aserción. Si no, el bucle seguiría vivo y `runTest` esperaría para siempre en vez de fallar.
     */
    private fun vmTest(body: suspend TestScope.() -> Unit) = runTest(dispatcher) {
        try {
            body()
        } finally {
            vms.forEach { it.onStop() }
        }
    }

    /** Juega [ms] milisegundos con la app abierta: avanzan los dos relojes. */
    private fun TestScope.play(ms: Long) {
        now += ms
        advanceTimeBy(ms)
        runCurrent()
    }

    @Test
    fun `cerrar y volver a abrir conserva la partida y suma lo ganado fuera`() = vmTest {
        val store = MemoryStore()
        val first = newVm(store)
        first.onStart()
        runCurrent()
        assertTrue(first.ready.value)
        // 4 toques de 5 € pagan el primer Taquillero (20 €).
        repeat(4) { first.tapTicket() }
        assertTrue(first.buyGenerator("taquillero", BuyMode.ONE))
        play(20_000)
        assertTrue("autoguardado cada 15 s", store.writes >= 1)
        assertTrue(first.state.value.money > 0.0)
        first.onStop() // se cierra la app
        val closed = store.saved!!
        assertEquals(first.state.value, closed)
        assertEquals(now, closed.lastSeenEpochMs)

        // Dos horas con la app cerrada; al volver, el proceso es nuevo.
        now += 2 * 3600_000L
        val second = newVm(store)
        second.onStart()
        runCurrent()
        val expected = GameEngine.applyOffline(closed, now)
        val report = second.offline.value
        assertNotNull(report)
        assertEquals(7200.0, report!!.elapsedSeconds, 1e-9)
        assertTrue(report.earned > 0.0)
        assertEquals(expected.earned, report.earned, 1e-9)
        // Todo lo demás, idéntico a como se dejó.
        assertEquals(Unlocks.update(expected.state, Economy.of(expected.state)), second.state.value)
        second.dismissOffline()
        assertNull(second.offline.value)
    }

    @Test
    fun `una partida ilegible empieza una nueva y avisa de la copia`() = vmTest {
        val store = MemoryStore(unreadable = true)
        val vm = newVm(store)
        vm.onStart()
        runCurrent()
        assertTrue(vm.ready.value)
        assertEquals(listOf(Notice.SaveUnreadable), vm.notices.value)
        val s = vm.state.value
        assertEquals(0.0, s.money, 0.0)
        assertEquals(1, s.zone)
        assertTrue(s.generators.isEmpty())
        // La partida nueva se guarda como cualquier otra (la copia la conserva el guardado).
        play(20_000)
        assertTrue(store.writes >= 1)
        assertNull(vm.offline.value)
    }

    @Test
    fun `una ausencia corta suma sin avisar`() = vmTest {
        val vm = newVm(MemoryStore(GameEngine.newGame(now).copy(generators = mapOf("taquillero" to 3))))
        vm.onStart()
        runCurrent()
        vm.onStop()
        val before = vm.state.value.money
        now += 30_000
        vm.onStart()
        runCurrent()
        assertNull(vm.offline.value)
        assertTrue(vm.state.value.money > before)
    }

    @Test
    fun `si se para antes de cargar no pisa la partida guardada`() = vmTest {
        val store = MemoryStore(GameEngine.newGame(now).copy(money = 999.0))
        val vm = newVm(store)
        vm.onStart()
        vm.onStop() // antes de que se haya leído el guardado
        assertEquals(0, store.writes)
        runCurrent()
        assertTrue(vm.ready.value)
        assertEquals(999.0, vm.state.value.money, 0.0)
    }

    @Test
    fun `reiniciar empieza de cero y conserva la vibracion`() = vmTest {
        val store = MemoryStore(
            GameEngine.newGame(now).copy(money = 5_000.0, zone = 2, generators = mapOf("taquillero" to 12)),
        )
        val vm = newVm(store)
        vm.onStart()
        runCurrent()
        vm.setVibration(false)
        assertFalse(store.saved!!.vibration)

        vm.resetGame()
        val s = vm.state.value
        assertEquals(0.0, s.money, 0.0)
        assertEquals(1, s.zone)
        assertTrue(s.generators.isEmpty())
        assertFalse(s.vibration)
        assertEquals(1, vm.generation.value)
        assertEquals(s, store.saved)
    }

    @Test
    fun `los ajustes del aviso de estacion a tope se guardan al momento y sobreviven al reinicio`() = vmTest {
        val store = MemoryStore(GameEngine.newGame(now).copy(money = 5_000.0))
        val vm = newVm(store)
        vm.onStart()
        runCurrent()
        assertTrue(vm.state.value.notifyFull)
        assertFalse(vm.state.value.notifyAsked)
        vm.setNotify(false)
        vm.markNotifyAsked()
        assertFalse(store.saved!!.notifyFull)
        assertTrue(store.saved!!.notifyAsked)
        vm.resetGame()
        assertFalse(vm.state.value.notifyFull)
        assertTrue(vm.state.value.notifyAsked)
    }

    @Test
    fun `la musica y los efectos se guardan al momento y sobreviven al reinicio`() = vmTest {
        val store = MemoryStore(GameEngine.newGame(now).copy(money = 5_000.0))
        val vm = newVm(store)
        vm.onStart()
        runCurrent()
        assertTrue(vm.state.value.music)
        assertTrue(vm.state.value.effects)
        vm.setMusic(false)
        assertFalse(store.saved!!.music)
        assertTrue(store.saved!!.effects)
        vm.setEffects(false)
        assertFalse(store.saved!!.effects)
        vm.resetGame()
        assertFalse(vm.state.value.music)
        assertFalse(vm.state.value.effects)
        vm.setMusic(true)
        assertTrue(store.saved!!.music)
    }

    @Test
    fun `el dinero infinito no se acaba al comprar y al apagarlo vuelve el de antes`() = vmTest {
        val store = MemoryStore(GameEngine.newGame(now).copy(money = 500.0, totalEarned = 500.0))
        val vm = newVm(store)
        vm.onStart()
        runCurrent()
        vm.setInfiniteMoney(true)
        assertTrue(store.saved!!.infiniteMoney)
        assertEquals(Balance.INFINITE_MONEY, vm.state.value.money, 0.0)
        // Lo gastado vuelve al momento, también con Máx.
        assertTrue(vm.buyGenerator("taquillero", BuyMode.MAX))
        assertTrue(vm.state.value.generatorCount("taquillero") > 100)
        assertEquals(Balance.INFINITE_MONEY, vm.state.value.money, 0.0)
        // La Zona media ya está a la vista y se puede abrir.
        assertTrue(vm.state.value.isRevealed(Unlocks.zoneKey(2)))
        assertTrue(vm.unlockZone())
        assertEquals(2, vm.state.value.zone)
        assertEquals(Balance.INFINITE_MONEY, vm.state.value.money, 0.0)

        vm.setInfiniteMoney(false)
        assertEquals(500.0, vm.state.value.money, 0.0)
        assertEquals(2, vm.state.value.zone)
        assertFalse(store.saved!!.infiniteMoney)
    }

    @Test
    fun `abrir una zona avisa y apunta el record`() = vmTest {
        val vm = newVm(MemoryStore(GameEngine.newGame(now).copy(money = Stations.first.zone(2).unlockCost + 10_000.0, playSeconds = 1_500.0)))
        vm.onStart()
        runCurrent()
        assertTrue(vm.unlockZone())
        val n = vm.notices.value.single() as Notice.ZoneOpened
        assertEquals(2, n.zone)
        assertFalse("la primera vez no hay récord que batir", n.record)
        assertEquals(1_500.0, vm.state.value.progress.records["1:2"]!!, 1.0)
        vm.dismissNotice()
        assertTrue(vm.notices.value.isEmpty())
    }

    @Test
    fun `cerrar la temporada guarda, recrea la pantalla y avisa del bonus`() = vmTest {
        val summit = GameEngine.newGame(now).copy(zone = 3, totalEarned = 4e13, playSeconds = 9_000.0, money = 1e9)
        val store = MemoryStore(summit)
        val vm = newVm(store)
        vm.onStart()
        runCurrent()
        val gained = GameEngine.seasonCrystals(summit)
        assertTrue(gained > 0)
        assertTrue(vm.closeSeason())
        val s = vm.state.value
        assertEquals(1, s.zone)
        assertEquals(0.0, s.money, 0.0)
        assertEquals(gained, s.progress.crystals)
        assertEquals(1, vm.generation.value)
        assertEquals(s, store.saved)
        val n = vm.notices.value.single() as Notice.SeasonStarted
        assertEquals(2, n.season)
        assertEquals(s.progress.incomeBonus, n.bonus, 1e-12)
        // Sin la última zona no se puede volver a cerrar.
        assertFalse(vm.closeSeason())
    }

    @Test
    fun `un logro nuevo avisa y deja de ser novedad al abrir Progreso`() = vmTest {
        val vm = newVm(MemoryStore(GameEngine.newGame(now).copy(generators = mapOf("taquillero" to 1))))
        vm.onStart()
        runCurrent()
        play(200)
        val n = vm.notices.value.single() as Notice.AchievementsEarned
        assertEquals(listOf("taquillero"), n.ids)
        assertTrue(progressHasNews(vm.state.value))
        vm.markAchievementsSeen()
        assertFalse(progressHasNews(vm.state.value))
    }

    @Test
    fun `varios logros a la vez van en un aviso y al cargar no se avisa de los que ya habia`() = vmTest {
        val saved = GameEngine.newGame(now).copy(
            generators = mapOf("taquillero" to 1), services = mapOf("cafeteria" to 1), upgrades = setOf("tpv"),
            progress = Progress(achievements = setOf("taquillero"), achievementsSeen = 1),
        )
        val vm = newVm(MemoryStore(saved))
        vm.onStart()
        runCurrent()
        play(200)
        val n = vm.notices.value.single() as Notice.AchievementsEarned
        assertEquals(listOf("mejora", "servicio"), n.ids)
    }

    @Test
    fun `tocar la nube desata la nevada y avisa una vez`() = vmTest {
        val cloudy = GameEngine.newGame(now).copy(
            generators = mapOf("taquillero" to 1),
            progress = Progress(achievements = setOf("taquillero"), achievementsSeen = 1),
            weather = Weather(nextCloudIn = 0.0, cloudLeft = 5.0),
        )
        val vm = newVm(MemoryStore(cloudy))
        vm.onStart()
        runCurrent()
        assertTrue(vm.catchCloud())
        val s = vm.state.value
        assertTrue(s.weather.snowing)
        assertEquals((1.0 + s.progress.incomeBonus) * Balance.SNOW_MULT, vm.economy.value.incomeMult, 1e-12)
        assertEquals(listOf(Notice.SnowStarted), vm.notices.value)
        // La nube ya no está: un segundo toque no hace nada.
        assertFalse(vm.catchCloud())
        assertEquals(1, vm.notices.value.size)
    }

    @Test
    fun `estrenar la Gran Estacion guarda, recrea la pantalla y avisa de la llegada`() = vmTest {
        val summit = GameEngine.newGame(now).copy(
            zone = 3, totalEarned = 4e13, playSeconds = 9_000.0, money = 1e9,
            progress = Progress(seasons = 3, crystals = 10, crystalsEarned = Balance.GREAT_STATION_CRYSTALS),
        )
        val store = MemoryStore(summit)
        val vm = newVm(store)
        vm.onStart()
        runCurrent()
        assertTrue(vm.moveToNextStation())
        val s = vm.state.value
        assertEquals(Stations.great, s.station)
        assertEquals(1, s.zone)
        assertEquals(1, vm.generation.value)
        assertEquals(s, store.saved)
        val n = vm.notices.value.single() as Notice.StationOpened
        assertEquals(Stations.great.id, n.station)
        assertEquals(s.progress.incomeBonus, n.bonus, 1e-12)
        // Ya no hay otra estación a la que ir.
        assertFalse(vm.moveToNextStation())
    }

    @Test
    fun `doblar lo ganado fuera solo vale una vez y con el aviso abierto`() = vmTest {
        val vm = newVm(MemoryStore(GameEngine.newGame(now).copy(generators = mapOf("taquillero" to 5))))
        vm.onStart()
        runCurrent()
        assertFalse("sin aviso no hay nada que doblar", vm.doubleOffline())
        vm.onStop()
        now += 2 * 3600_000L
        vm.onStart()
        runCurrent()
        val report = vm.offline.value!!
        val before = vm.state.value
        assertTrue(vm.doubleOffline())
        assertEquals(before.money + report.earned, vm.state.value.money, 1e-6)
        assertEquals(before.totalEarned + report.earned, vm.state.value.totalEarned, 1e-6)
        val doubled = vm.offline.value!!
        assertTrue(doubled.doubled)
        assertEquals(2 * report.earned, doubled.earned, 1e-6)
        assertFalse("una segunda vez no suma nada", vm.doubleOffline())
        assertEquals(before.money + report.earned, vm.state.value.money, 1e-6)
        vm.dismissOffline()
        assertFalse(vm.doubleOffline())
    }

    @Test
    fun `el Turbo se suma por anuncio hasta 4 h y dobla los ingresos`() = vmTest {
        val vm = newVm(MemoryStore(GameEngine.newGame(now).copy(zone = 2, generators = mapOf("taquillero" to 5))))
        vm.onStart()
        runCurrent()
        val plain = vm.economy.value.incomeMult
        repeat(4) { assertTrue(vm.grantTurbo()) }
        assertFalse("ya no cabe otra hora", vm.grantTurbo())
        assertEquals(Balance.TURBO_MAX_SECONDS, vm.state.value.progress.turboSeconds, 0.0)
        assertEquals(plain * Balance.TURBO_MULT, vm.economy.value.incomeMult, 1e-12)
        play(60_000)
        assertEquals(Balance.TURBO_MAX_SECONDS - 60.0, vm.state.value.progress.turboSeconds, 0.5)
    }

    @Test
    fun `sin la Zona media no hay Turbo`() = vmTest {
        val vm = newVm(MemoryStore(GameEngine.newGame(now)))
        vm.onStart()
        runCurrent()
        assertFalse(vm.grantTurbo())
        assertEquals(0.0, vm.state.value.progress.turboSeconds, 0.0)
    }

    @Test
    fun `cerrar la temporada con el anuncio da un 25 % mas de Cristales`() = vmTest {
        val summit = GameEngine.newGame(now).copy(zone = 3, totalEarned = 4e13, playSeconds = 9_000.0, money = 1e9)
        val vm = newVm(MemoryStore(summit))
        vm.onStart()
        runCurrent()
        val gained = GameEngine.seasonCrystals(summit, adBonus = true)
        assertTrue(gained > GameEngine.seasonCrystals(summit))
        assertTrue(vm.closeSeason(adBonus = true))
        assertEquals(gained, vm.state.value.progress.crystals)
    }

    // ------------------------------------------------------------------ Tienda con dinero real

    private fun paid(token: String, product: String) = StorePurchase(token, listOf(product), PurchaseState.PURCHASED)

    @Test
    fun `al abrir la app vuelve el x2 comprado en otro movil, se guarda y se confirma`() = vmTest {
        val store = MemoryStore(GameEngine.newGame(now))
        val shop = FakeStore().apply { hold(paid("x2", Products.DOUBLE)) }
        val vm = newVm(store, shop)
        vm.onStart()
        runCurrent()
        assertTrue(vm.state.value.purchases.doubleIncome)
        assertEquals(Products.DOUBLE_MULT, vm.economy.value.incomeMult, 1e-12)
        // Primero guardada con el ×2; después, confirmado en Play.
        assertTrue(store.saved!!.purchases.doubleIncome)
        assertEquals(listOf("x2"), shop.acknowledged)
        assertEquals(listOf<Notice>(Notice.Purchased(Grant(doubleIncome = true))), vm.notices.value)
        // Al volver otra vez ya está dado: ni se da ni se avisa de nuevo.
        vm.dismissNotice()
        vm.onStop()
        vm.onStart()
        runCurrent()
        assertTrue(vm.notices.value.isEmpty())
        assertEquals(listOf("x2"), shop.acknowledged)
    }

    @Test
    fun `un pago pendiente no da nada hasta que se paga y entonces llega con un aviso`() = vmTest {
        val store = MemoryStore(GameEngine.newGame(now))
        val shop = FakeStore().apply { hold(StorePurchase("p", listOf(Products.SACK), PurchaseState.PENDING)) }
        val vm = newVm(store, shop)
        vm.onStart()
        runCurrent()
        assertEquals(0L, vm.state.value.progress.crystals)
        assertTrue(shop.consumed.isEmpty())
        // Se paga con la app abierta: Play avisa y llega.
        shop.payPending()
        runCurrent()
        assertEquals(80L, vm.state.value.progress.crystals)
        assertEquals(80L, store.saved!!.progress.crystals)
        assertEquals(listOf("p"), shop.consumed)
        assertEquals(listOf<Notice>(Notice.Purchased(Grant(crystals = 80))), vm.notices.value)
    }

    @Test
    fun `si no se puede guardar, el pack no se consume y no se da dos veces`() = vmTest {
        val store = MemoryStore(GameEngine.newGame(now)).apply { failNow = true }
        val shop = FakeStore().apply { hold(paid("t", Products.CHEST)) }
        val vm = newVm(store, shop)
        vm.onStart()
        runCurrent()
        assertEquals(200L, vm.state.value.progress.crystals)
        assertTrue("sin guardar no se consume", shop.consumed.isEmpty())
        // Más tarde ya se puede: Play la manda otra vez, no se da otra vez y ahora sí se consume.
        store.failNow = false
        vm.onStop()
        vm.onStart()
        runCurrent()
        assertEquals(200L, vm.state.value.progress.crystals)
        assertEquals(listOf("t"), shop.consumed)
    }

    @Test
    fun `restaurar compras dice lo que ha vuelto, que esta todo al dia o que no hay conexion`() = vmTest {
        val shop = FakeStore().apply { hold(paid("x2", Products.DOUBLE)) }
        // La app ya está abierta cuando llega (p. ej. comprado en otro móvil): «Restaurar compras».
        val vm = newVm(MemoryStore(GameEngine.newGame(now)), shop)
        runCurrent()
        vm.restorePurchases()
        runCurrent()
        assertEquals(ShopStatus.Restored(Grant(doubleIncome = true), pending = false), vm.shopStatus.value)
        vm.restorePurchases()
        runCurrent()
        assertEquals(ShopStatus.Restored(Grant(), pending = false), vm.shopStatus.value)
        vm.clearShopStatus()
        assertNull(vm.shopStatus.value)

        val offline = newVm(MemoryStore(GameEngine.newGame(now)), FakeStore(online = false))
        runCurrent()
        offline.restorePurchases()
        runCurrent()
        assertEquals(ShopStatus.Offline, offline.shopStatus.value)
    }

    @Test
    fun `al reiniciar se quedan el x2 y los Cristales comprados`() = vmTest {
        val shop = FakeStore().apply {
            hold(paid("x2", Products.DOUBLE))
            hold(paid("t", Products.SACK))
        }
        val vm = newVm(MemoryStore(GameEngine.newGame(now)), shop)
        vm.onStart()
        runCurrent()
        assertTrue(vm.buyPerk("capital"))
        vm.resetGame()
        val s = vm.state.value
        assertTrue(s.purchases.doubleIncome)
        assertEquals(80L, s.progress.crystals)
        assertTrue(s.progress.perks.isEmpty())
    }

    /** Media hora de juego y la Cumbre abierta: ya puede salir la oferta. */
    private fun offerReady() = GameEngine.newGame(now).copy(
        playSeconds = Products.OFFER_MIN_PLAY_SECONDS, generators = mapOf("taquillero" to 5),
        progress = Progress(achievements = setOf("cumbre")), introSeen = true, summitTipSeen = true,
    )

    @Test
    fun `la oferta sale al volver a la app, una vez al dia`() = vmTest {
        val store = MemoryStore(offerReady())
        val vm = newVm(store, FakeStore())
        vm.onStart()
        runCurrent()
        assertEquals(listOf<Notice>(Notice.Offer), vm.notices.value)
        assertEquals(vm.today(), store.saved!!.purchases.offerDay)
        vm.dismissNotice()
        // Otra vuelta el mismo día: nada, ni al volver ni al cerrar «Mientras no estabas…».
        vm.onStop()
        now += 3_600_000L
        vm.onStart()
        runCurrent()
        vm.dismissOffline()
        assertTrue(vm.notices.value.none { it == Notice.Offer })
        // Al día siguiente, tras cerrar «Mientras no estabas…», otra vez.
        vm.onStop()
        now += 86_400_000L
        vm.onStart()
        runCurrent()
        assertNotNull(vm.offline.value)
        assertTrue("no encima de «Mientras no estabas…»", vm.notices.value.none { it == Notice.Offer })
        vm.dismissOffline()
        assertEquals(listOf<Notice>(Notice.Offer), vm.notices.value)
    }

    @Test
    fun `la oferta no sale sin precio de Play ni justo despues de comprar`() = vmTest {
        val noPrices = newVm(MemoryStore(offerReady()), FakeStore(online = false))
        noPrices.onStart()
        runCurrent()
        assertTrue(noPrices.notices.value.isEmpty())

        // Al empezar una temporada es un momento tranquilo, pero no a los 10 s de una compra.
        val summit = offerReady().copy(zone = 3, totalEarned = 4e13, money = 1e9)
        val vm = newVm(MemoryStore(summit), FakeStore())
        runCurrent()
        vm.restorePurchases() // carga los precios sin pasar por un momento tranquilo
        runCurrent()
        assertTrue(vm.buyGenerator("taquillero", BuyMode.ONE))
        assertTrue(vm.closeSeason())
        assertTrue(vm.notices.value.none { it == Notice.Offer })
        // Pasados 10 s sin comprar, la temporada siguiente sí.
        val next = vm.state.value.copy(zone = 3, totalEarned = 4e13)
        val later = newVm(MemoryStore(next), FakeStore())
        runCurrent()
        later.restorePurchases()
        runCurrent()
        assertTrue(later.closeSeason())
        assertEquals(Notice.Offer, later.notices.value.last())
    }
}
