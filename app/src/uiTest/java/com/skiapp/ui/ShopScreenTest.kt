package com.skiapp.ui

import android.content.Context
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertTouchHeightIsEqualTo
import androidx.compose.ui.test.assertTouchWidthIsEqualTo
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.skiapp.R
import com.skiapp.billing.FakeOutcome
import com.skiapp.billing.FakeStore
import com.skiapp.data.Balance
import com.skiapp.data.LoadResult
import com.skiapp.data.Products
import com.skiapp.data.SaveStore
import com.skiapp.engine.Achievements
import com.skiapp.engine.Economy
import com.skiapp.engine.Fmt
import com.skiapp.engine.GameEngine
import com.skiapp.engine.GameState
import com.skiapp.engine.Progress
import com.skiapp.engine.PurchaseState
import com.skiapp.engine.Purchases
import com.skiapp.engine.StorePurchase
import com.skiapp.engine.Unlocks
import com.skiapp.ui.theme.SkiTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * «Comprar» (en Progreso) y la oferta del día con el ViewModel de verdad y la tienda de pruebas
 * ([FakeStore]): del botón con el precio a la línea que dice cómo ha ido, la ventana que pregunta
 * qué pasa en la versión de pruebas, «Restaurar compras» y el aviso de la oferta. Solo con
 * `./gradlew test -PuiTests`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w392dp-h850dp-xhdpi")
class ShopScreenTest {

    /** Con `-Pscreen=…`, las capturas se sacan a otro tamaño de pantalla. */
    @get:Rule(order = 0)
    val size = ScreenSizeRule()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val dir = File(System.getProperty("skiapp.screenshotDir") ?: "build/screenshots").apply { mkdirs() }

    /** Guardado en memoria: lo último que se ha guardado. */
    private class MemoryStore(var saved: GameState) : SaveStore {
        override suspend fun load(): LoadResult = LoadResult.Saved(saved)
        override fun persist(state: GameState) {
            saved = state
        }
    }

    private companion object {
        /** El día del calendario en el que pasa todo (UTC): la oferta es «de hoy» según este día. */
        val TODAY: LocalDate = LocalDate.of(2026, 12, 8)
        val NOW: Long = TODAY.atTime(9, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
        const val DAY_MS = 86_400_000L
    }

    /** La hora del móvil: se puede pasar al día siguiente. */
    private var now = NOW
    private lateinit var save: MemoryStore
    private lateinit var vm: GameViewModel

    /**
     * La Cumbre abierta en la segunda temporada (hora y media de juego): 13 Cristales ganados sin
     * gastar, más los comprados, y ventajas por comprar. Ya se han visto los mensajes de inicio y de
     * la Cumbre.
     */
    private fun summit(purchases: Purchases = Purchases(), perks: Set<String> = setOf("capital", "plantilla")): GameState {
        val s = GameEngine.newGame(NOW).copy(
            zone = 3, money = 2.1e9, totalEarned = 3.2e12, taps = 2_400, reputation = 4.5, playSeconds = 5_400.0,
            generators = mapOf("taquillero" to 100, "cartel" to 100, "web" to 25, "autobus" to 10),
            lifts = mapOf("debutantes" to 6, "prado" to 5, "collado" to 5, "bosque" to 6, "cumbre" to 4, "glaciar" to 5),
            slopes = mapOf(
                "conejo" to 8, "ardilla" to 7, "prado" to 8, "mirador" to 7, "pinar" to 7, "collado" to 6,
                "bosque" to 7, "rebeco" to 6, "cumbre" to 6, "aguila" to 5, "glaciar" to 6, "diablo" to 5,
            ),
            services = mapOf("cafeteria" to 50, "alquiler" to 40, "escuela" to 30, "tienda" to 20, "restaurante" to 10),
            progress = Progress(
                seasons = 1, crystals = 13 + purchases.crystalsBought, crystalsEarned = 25, perks = perks,
                records = mapOf("1:2" to 1_494.0, "1:3" to 6_306.0),
            ),
            purchases = purchases,
        )
        val eco = Economy.of(s)
        // Como tras un tick: lo desvelado y los logros cumplidos (el de la Cumbre, que pide la oferta).
        return Achievements.update(Unlocks.update(s, eco), eco).copy(introSeen = true, summitTipSeen = true)
    }

    /**
     * La pantalla con el ViewModel de verdad y [fake] como Google Play. Sin onStart (lo llama
     * MainActivity): el bucle de ticks no arranca y el test no puede colgarse.
     */
    private fun mount(state: GameState, fake: FakeStore) {
        // Los precios ya están, como si Play hubiera contestado al abrir la app.
        runBlocking { fake.loadProducts() }
        save = MemoryStore(state)
        vm = GameViewModel(save, fake, wallClock = { now }, zone = { ZoneOffset.UTC })
        compose.setContent { SkiTheme { GameRoute(vm, store = fake) } }
        compose.waitForIdle()
    }

    private fun text(id: Int, vararg args: Any): String = context.getString(id, *args)

    private fun price(id: String): String = FakeStore.SPAIN.getValue(id).price

    private fun packTitle(crystals: Long): String = text(R.string.buy_pack_title, Fmt.whole(crystals.toDouble()))

    private fun crystals(n: Long): String = text(R.string.grant_crystals, Fmt.whole(n.toDouble()))

    /** El botón con el precio de [id]: el lector de pantalla dice qué se compra y por cuánto. */
    private fun buyButton(id: String) = compose.onNodeWithContentDescription(
        text(
            R.string.buy_cd,
            if (id == Products.DOUBLE) text(R.string.buy_double_title) else packTitle(checkNotNull(Products.get(id)).crystals),
            price(id),
        ),
    )

    private fun openProgress() {
        compose.onNodeWithContentDescription(text(R.string.progress)).performClick()
        compose.waitForIdle()
    }

    private fun restore() {
        compose.onNodeWithText(text(R.string.buy_restore)).performScrollTo().performClick()
        compose.waitForIdle()
    }

    /** Un momento tranquilo: se acaba de cerrar «Mientras no estabas…». Si toca, sale la oferta. */
    private fun calmMoment() {
        compose.runOnIdle { vm.dismissOffline() }
        compose.waitForIdle()
    }

    private fun offerBanner() = compose.onNodeWithText(text(R.string.offer_banner, Fmt.whole(Products.offer.crystals.toDouble()), price(Products.OFFER)))

    @Test
    fun `comprar un pack da los Cristales, lo dice en Comprar y se consume despues de guardar`() {
        val fake = FakeStore(FakeOutcome.SUCCESS)
        mount(summit(), fake)
        openProgress()
        // El botón con el precio y «Restaurar compras» miden al menos 48 dp.
        buyButton(Products.SACK).performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
        compose.onNodeWithText(text(R.string.buy_restore)).performScrollTo().assertHeightIsAtLeast(48.dp)
        buyButton(Products.SACK).performScrollTo().performClick()
        compose.waitForIdle()

        // La línea se lee sola con el lector de pantalla.
        compose.onNodeWithText(text(R.string.buy_thanks, crystals(80))).performScrollTo().assertIsDisplayed()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
        val s = vm.state.value
        assertEquals(93L, s.progress.crystals)
        // Los comprados no cuentan como ganados: ni bonus ni Gran Estación.
        assertEquals(25L, s.progress.crystalsEarned)
        assertEquals(80L, s.purchases.crystalsBought)
        // Guardado antes de consumir: ya se puede volver a comprar.
        assertEquals(93L, save.saved.progress.crystals)
        assertEquals(listOf("prueba-1"), fake.consumed)
    }

    @OptIn(ExperimentalRoborazziApi::class)
    @Test
    fun `en la version de pruebas se elige que pasa con cada compra`() {
        val fake = FakeStore(outcome = null)
        mount(summit(), fake)
        openProgress()

        // Da error: lo dice y no da nada.
        buyButton(Products.HANDFUL).performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithText(text(R.string.fake_body, packTitle(25))).assertIsDisplayed()
        for (label in listOf(R.string.fake_success, R.string.fake_pending, R.string.fake_error, R.string.fake_cancel)) {
            compose.onNodeWithText(text(label)).assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        }
        captureScreenRoboImage(File(dir, "pantalla_35_compra_prueba.png").path)
        compose.onNodeWithText(text(R.string.fake_error)).performClick()
        compose.waitForIdle()
        compose.onNodeWithText(text(R.string.fake_title)).assertDoesNotExist()
        compose.onNodeWithText(text(R.string.buy_failed)).performScrollTo().assertIsDisplayed()
        assertEquals(13L, vm.state.value.progress.crystals)

        // Se cancela: no pasa nada, y la línea de antes ya no está.
        buyButton(Products.HANDFUL).performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithText(text(R.string.fake_cancel)).performClick()
        compose.waitForIdle()
        compose.onNodeWithText(text(R.string.buy_failed)).assertDoesNotExist()
        assertEquals(13L, vm.state.value.progress.crystals)

        // El ×2 queda pendiente: se dice, y no se da ni se confirma hasta que se paga.
        buyButton(Products.DOUBLE).performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithText(text(R.string.fake_body, text(R.string.buy_double_title))).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.fake_pending)).performClick()
        compose.waitForIdle()
        compose.onNodeWithText(text(R.string.buy_pending)).performScrollTo().assertIsDisplayed()
        assertFalse(vm.state.value.purchases.doubleIncome)
        assertTrue(fake.acknowledged.isEmpty())

        // Se paga más tarde: llega con un aviso, se confirma y el ×2 sale como comprado.
        compose.runOnIdle { fake.payPending() }
        compose.waitForIdle()
        assertTrue(vm.state.value.purchases.doubleIncome)
        assertEquals(listOf("prueba-1"), fake.acknowledged)
        compose.onNodeWithText(text(R.string.notice_purchased, text(R.string.grant_double))).assertExists()
        compose.onNodeWithText(text(R.string.buy_owned)).performScrollTo().assertIsDisplayed()
        buyButton(Products.DOUBLE).assertDoesNotExist()
    }

    @Test
    fun `restaurar compras devuelve el x2 de otro movil y luego dice que todo esta al dia`() {
        val fake = FakeStore(FakeOutcome.SUCCESS)
        // Comprado con la misma cuenta en otro móvil: Play lo tiene, la partida no.
        fake.hold(StorePurchase("otro-movil", listOf(Products.DOUBLE), PurchaseState.PURCHASED))
        mount(summit(), fake)
        openProgress()
        buyButton(Products.DOUBLE).performScrollTo().assertIsDisplayed()

        restore()
        compose.onNodeWithText(text(R.string.buy_restored, text(R.string.grant_double))).performScrollTo().assertIsDisplayed()
        assertTrue(vm.state.value.purchases.doubleIncome)
        assertEquals(listOf("otro-movil"), fake.acknowledged)
        compose.onNodeWithText(text(R.string.buy_owned)).performScrollTo().assertIsDisplayed()
        buyButton(Products.DOUBLE).assertDoesNotExist()

        // Otra vez: ya no falta nada.
        restore()
        compose.onNodeWithText(text(R.string.buy_restored_none)).performScrollTo().assertIsDisplayed()
        assertEquals(listOf("otro-movil"), fake.acknowledged)
    }

    @Test
    fun `el x2 comprado sale en el dinero del HUD y en Comprar sin precio`() {
        val fake = FakeStore(FakeOutcome.SUCCESS)
        mount(summit(Purchases(doubleIncome = true, tokens = setOf("x2"))), fake)
        compose.onNodeWithContentDescription(text(R.string.hud_money_cd, Fmt.money(vm.state.value.money))).performClick()
        compose.onNodeWithText(text(R.string.info_double)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.close)).performClick()
        compose.waitForIdle()

        openProgress()
        compose.onNodeWithText(text(R.string.buy_owned)).performScrollTo().assertIsDisplayed()
        buyButton(Products.DOUBLE).assertDoesNotExist()
        // Los packs siguen a la venta.
        buyButton(Products.HANDFUL).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `sin conexion no se vende nada y restaurar compras lo dice`() {
        val fake = FakeStore(FakeOutcome.SUCCESS, online = false)
        mount(summit(), fake)
        openProgress()
        compose.onNodeWithText(text(R.string.buy_unavailable)).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(text(R.string.buy_double_title)).assertDoesNotExist()
        buyButton(Products.HANDFUL).assertDoesNotExist()

        restore()
        compose.onNodeWithText(text(R.string.buy_offline)).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `con todas las ventajas ya no se venden Cristales pero si el x2`() {
        val fake = FakeStore(FakeOutcome.SUCCESS)
        mount(summit(perks = Balance.perks.map { it.id }.toSet()), fake)
        openProgress()
        buyButton(Products.DOUBLE).performScrollTo().assertIsDisplayed()
        for (id in listOf(Products.HANDFUL, Products.SACK, Products.CHEST)) buyButton(id).assertDoesNotExist()
        compose.onNodeWithText(text(R.string.buy_all_perks)).performScrollTo().assertIsDisplayed()
        // Tampoco hay oferta.
        calmMoment()
        offerBanner().assertDoesNotExist()
    }

    @OptIn(ExperimentalRoborazziApi::class)
    @Test
    fun `la oferta sale arriba con Ver y cerrar de 48 dp y Ver abre Progreso en Comprar`() {
        val fake = FakeStore(FakeOutcome.SUCCESS)
        mount(summit(), fake)
        calmMoment()
        offerBanner().assertIsDisplayed()
        compose.onNodeWithContentDescription(text(R.string.offer_view_cd)).assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        compose.onNodeWithContentDescription(text(R.string.offer_close_cd)).assertIsDisplayed()
            .assertTouchHeightIsEqualTo(48.dp).assertTouchWidthIsEqualTo(48.dp)
        // Ha salido hoy: no vuelve hasta mañana (lo guarda la partida).
        assertEquals(TODAY.toEpochDay(), vm.state.value.purchases.offerDay)
        assertEquals(TODAY.toEpochDay(), save.saved.purchases.offerDay)
        captureScreenRoboImage(File(dir, "pantalla_34_oferta.png").path)

        compose.onNodeWithContentDescription(text(R.string.offer_view_cd)).performClick()
        compose.waitForIdle()
        assertTrue(vm.notices.value.isEmpty())
        // Progreso se abre ya en «Comprar», con la oferta arriba.
        compose.onNodeWithText(text(R.string.offer_today)).assertIsDisplayed()
        buyButton(Products.OFFER).assertIsDisplayed()
        captureScreenRoboImage(File(dir, "pantalla_33_comprar.png").path)

        buyButton(Products.OFFER).performClick()
        compose.waitForIdle()
        compose.onNodeWithText(text(R.string.buy_thanks, crystals(120))).performScrollTo().assertIsDisplayed()
        assertEquals(133L, vm.state.value.progress.crystals)
        assertEquals(120L, vm.state.value.purchases.crystalsBought)
        assertEquals(listOf("prueba-1"), fake.consumed)
    }

    @Test
    fun `la oferta no sale encima de una hoja pero se queda en Comprar sin mover la hoja`() {
        val fake = FakeStore(FakeOutcome.SUCCESS)
        mount(summit(), fake)
        openProgress()
        calmMoment()
        offerBanner().assertDoesNotExist()
        assertTrue(vm.notices.value.isEmpty())
        // Hoy ya ha salido: la tarjeta está en «Comprar», pero Progreso no salta hasta allí.
        assertEquals(TODAY.toEpochDay(), vm.state.value.purchases.offerDay)
        compose.onNodeWithText(text(R.string.offer_today)).assertExists().assertIsNotDisplayed()
        compose.onNodeWithText(text(R.string.offer_today)).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `la oferta se va sola a los 10 s o con la X y sale como mucho una vez al dia`() {
        val fake = FakeStore(FakeOutcome.SUCCESS)
        mount(summit(), fake)
        calmMoment()
        compose.mainClock.advanceTimeBy(9_000)
        offerBanner().assertIsDisplayed()
        compose.mainClock.advanceTimeBy(1_500)
        compose.waitForIdle()
        offerBanner().assertDoesNotExist()
        assertTrue(vm.notices.value.isEmpty())

        // Otro momento tranquilo el mismo día: ya no sale.
        calmMoment()
        offerBanner().assertDoesNotExist()

        // Al día siguiente vuelve, y la X la cierra.
        now += DAY_MS
        calmMoment()
        offerBanner().assertIsDisplayed()
        compose.onNodeWithContentDescription(text(R.string.offer_close_cd)).performClick()
        compose.waitForIdle()
        offerBanner().assertDoesNotExist()
        assertTrue(vm.notices.value.isEmpty())
        assertEquals(TODAY.toEpochDay() + 1, vm.state.value.purchases.offerDay)
    }

    @Test
    fun `reiniciar con compras avisa de que se quedan y devuelve los Cristales comprados`() {
        val fake = FakeStore(FakeOutcome.SUCCESS)
        val bought = Purchases(doubleIncome = true, crystalsBought = 80, tokens = setOf("a", "b"))
        mount(summit(bought), fake)
        compose.onNodeWithContentDescription(text(R.string.settings)).performClick()
        compose.onNodeWithText(text(R.string.settings_reset)).performScrollTo().performClick()
        compose.onNodeWithText(text(R.string.reset_body_bought)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.reset_confirm)).performClick()
        compose.waitForIdle()

        val s = vm.state.value
        assertEquals(1, s.zone)
        assertEquals(0L, s.progress.crystalsEarned)
        // Vuelven todos los Cristales comprados, también los ya gastados, y el ×2 sigue.
        assertEquals(80L, s.progress.crystals)
        assertEquals(bought, s.purchases)
    }
}
