package com.skiapp.ui

import android.Manifest
import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTouchHeightIsEqualTo
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performCustomAccessibilityActionWithLabel
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.skiapp.R
import com.skiapp.ads.AdService
import com.skiapp.ads.FakeAdService
import com.skiapp.ads.NoAds
import com.skiapp.data.Balance
import com.skiapp.data.Stations
import com.skiapp.engine.Achievements
import com.skiapp.engine.Bottleneck
import com.skiapp.engine.BuyMode
import com.skiapp.engine.CapacityKind
import com.skiapp.engine.Economy
import com.skiapp.engine.Fmt
import com.skiapp.engine.GameEngine
import com.skiapp.engine.GameState
import com.skiapp.engine.OfflineReport
import com.skiapp.engine.Preview
import com.skiapp.engine.Progress
import com.skiapp.engine.Purchase
import com.skiapp.engine.Unlocks
import com.skiapp.engine.Weather
import com.skiapp.render.Selection
import com.skiapp.sound.FakeAudio
import com.skiapp.sound.NoAudio
import com.skiapp.sound.Sfx
import com.skiapp.sound.Sound
import com.skiapp.ui.theme.SkiTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** La pantalla completa con un juego de prueba que usa el motor real. Solo con `-PuiTests`. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w392dp-h850dp-xhdpi")
class GameScreenTest {

    /** Con `-Pscreen=…`, las capturas se sacan a otro tamaño de pantalla. */
    @get:Rule(order = 0)
    val size = ScreenSizeRule()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val dir = File(System.getProperty("skiapp.screenshotDir") ?: "build/screenshots").apply { mkdirs() }

    private companion object {
        /** Lo que cuesta abrir la Zona media. */
        val ZONE_2 = Stations.first.zone(2).unlockCost

        /**
         * Como tras un tick: lo que toca desvelar y los logros ya cumplidos. Es una partida ya
         * empezada: los mensajes de inicio y de la Cumbre ya se han visto.
         */
        fun revealedFresh(s: GameState): GameState {
            val eco = Economy.of(s)
            return Achievements.update(Unlocks.update(s, eco), eco).copy(introSeen = true, summitTipSeen = true)
        }
    }
    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()

    /** Juego en memoria: aplica las acciones con el motor y desvela lo que toque, como el ViewModel. */
    private class FakeGame(initial: GameState, report: OfflineReport? = null) : GameActions {
        var state by mutableStateOf(initial)
        var offline by mutableStateOf(report)

        override fun tapTicket(): Double {
            val r = GameEngine.tap(state)
            state = r.state
            return r.value
        }

        override fun buyGenerator(id: String, mode: BuyMode) = apply(GameEngine.buyGenerator(state, id, mode))
        override fun buyService(id: String, mode: BuyMode) = apply(GameEngine.buyService(state, id, mode))
        override fun buyLift(id: String) = apply(GameEngine.buyLift(state, id))
        override fun buySlope(id: String, mode: BuyMode) = apply(GameEngine.buySlope(state, id, mode))
        override fun buyUpgrade(id: String) = apply(GameEngine.buyUpgrade(state, id))
        override fun unlockZone() = apply(GameEngine.unlockZone(state))
        override fun closeSeason(adBonus: Boolean): Boolean {
            val next = GameEngine.closeSeason(state, 0L, adBonus = adBonus) ?: return false
            state = revealedFresh(next)
            return true
        }

        override fun moveToNextStation(adBonus: Boolean): Boolean {
            val next = GameEngine.closeSeason(state, 0L, moveOn = true, adBonus = adBonus) ?: return false
            state = revealedFresh(next)
            return true
        }

        override fun buyPerk(id: String) = apply(GameEngine.buyPerk(state, id))
        override fun catchCloud() = apply(GameEngine.catchCloud(state))
        override fun grantTurbo() = apply(GameEngine.grantTurbo(state))
        override fun doubleOffline(): Boolean {
            val report = offline ?: return false
            if (report.doubled || !apply(GameEngine.doubleOffline(state, report.earned))) return false
            offline = report.copy(earned = report.earned * 2, doubled = true)
            return true
        }
        override fun markAchievementsSeen() {
            state = state.copy(progress = state.progress.copy(achievementsSeen = state.progress.achievements.size))
        }
        override fun dismissNotice() = Unit
        override fun dismissIntro() {
            state = state.copy(introSeen = true)
        }
        override fun dismissSummitTip() {
            state = state.copy(summitTipSeen = true)
        }
        override fun setInfiniteMoney(enabled: Boolean) {
            state = GameEngine.setInfiniteMoney(state, enabled)
        }
        override fun setMusic(enabled: Boolean) {
            state = state.copy(music = enabled)
        }
        override fun setEffects(enabled: Boolean) {
            state = state.copy(effects = enabled)
        }
        override fun setVibration(enabled: Boolean) {
            state = state.copy(vibration = enabled)
        }
        override fun setNotify(enabled: Boolean) {
            state = state.copy(notifyFull = enabled)
        }
        override fun markNotifyAsked() {
            state = state.copy(notifyAsked = true)
        }

        override fun resetGame() {
            state = revealedFresh(GameEngine.reset(state, 0L))
        }

        override fun dismissOffline() {
            offline = null
        }

        fun tick(seconds: Double) {
            repeat((seconds / 0.1).toInt()) { state = GameEngine.tick(state, 0.1) }
        }

        private fun apply(next: GameState?): Boolean {
            if (next == null) return false
            state = Unlocks.update(next, Economy.of(next))
            return true
        }
    }

    private fun revealed(s: GameState) = revealedFresh(s)

    private fun show(
        game: FakeGame,
        tab: ShopTab = ShopTab.FLOW,
        selection: Selection? = null,
        notice: Notice? = null,
        ads: AdService = NoAds,
        testBuild: Boolean = true,
        sound: Sound = Sound(NoAudio),
    ) {
        compose.setContent {
            SkiTheme {
                GameScreen(
                    game.state, Economy.of(game.state), game,
                    initialTab = tab, initialSelection = selection, offline = game.offline, notice = notice, ads = ads,
                    testBuild = testBuild, sound = sound,
                )
            }
        }
    }

    private fun shot(name: String, game: FakeGame, tab: ShopTab = ShopTab.FLOW) {
        compose.mainClock.autoAdvance = false
        show(game, tab)
        repeat(40) { compose.mainClock.advanceTimeByFrame() }
        compose.onRoot().captureRoboImage(File(dir, "$name.png").path)
    }

    /** Captura de toda la pantalla, ventanas incluidas (la ficha es un diálogo aparte). */
    @OptIn(ExperimentalRoborazziApi::class)
    private fun sheetShot(name: String, game: FakeGame, selection: Selection, tab: ShopTab = ShopTab.FLOW) {
        compose.mainClock.autoAdvance = false
        show(game, tab, selection)
        repeat(40) { compose.mainClock.advanceTimeByFrame() }
        // Un tick recompone la ficha, que relee la cola de la simulación ya precalentada.
        game.tick(0.1)
        repeat(20) { compose.mainClock.advanceTimeByFrame() }
        captureScreenRoboImage(File(dir, "$name.png").path)
    }

    /** 9 taquilleros y un cartel (27 esq/min) frente a la cinta (10 esq/min): faltan remontes. */
    private fun liftBottleneck(money: Double = 150.0) = revealed(
        GameEngine.newGame().copy(
            money = money, totalEarned = 900.0, taps = 120,
            generators = mapOf("taquillero" to 9, "cartel" to 1),
        ),
    )

    /** Zona media con más demanda de la que caben en las pistas (la de la captura de Pistas). */
    private fun slopesShort() = revealed(
        GameEngine.newGame().copy(
            zone = 2, money = 42_000.0, totalEarned = 260_000.0, taps = 900, reputation = 3.8,
            generators = mapOf("taquillero" to 25, "cartel" to 12, "web" to 2),
            lifts = mapOf("debutantes" to 3, "prado" to 2, "collado" to 2, "bosque" to 1),
            slopes = mapOf("conejo" to 4, "ardilla" to 2, "prado" to 3, "mirador" to 1, "pinar" to 2, "collado" to 1, "bosque" to 1),
            services = mapOf("cafeteria" to 12, "alquiler" to 3),
        ),
    )

    /** Final de la zona 1: la Zona media ya está a tiro (y sobran 4.000 €). */
    private fun zoneReady() = revealed(
        GameEngine.newGame().copy(
            money = ZONE_2 + 4_000.0, totalEarned = 1.5 * ZONE_2, taps = 700, reputation = 4.4,
            generators = mapOf("taquillero" to 20, "cartel" to 10),
            lifts = mapOf("debutantes" to 4, "prado" to 4),
            slopes = mapOf("conejo" to 6, "ardilla" to 5, "prado" to 5, "mirador" to 4),
            services = mapOf("cafeteria" to 10, "alquiler" to 2),
        ),
    )

    /** Cumbre abierta en la segunda temporada: ya se puede cerrar y hay Cristales para la tienda. */
    private fun summit() = revealed(
        GameEngine.newGame().copy(
            zone = 3, money = 2.1e9, totalEarned = 3.2e12, taps = 2_400, reputation = 4.5, playSeconds = 5_400.0,
            generators = mapOf("taquillero" to 100, "cartel" to 100, "web" to 25, "autobus" to 10),
            lifts = mapOf("debutantes" to 6, "prado" to 5, "collado" to 5, "bosque" to 6, "cumbre" to 4, "glaciar" to 5),
            slopes = mapOf(
                "conejo" to 8, "ardilla" to 7, "prado" to 8, "mirador" to 7, "pinar" to 7, "collado" to 6,
                "bosque" to 7, "rebeco" to 6, "cumbre" to 6, "aguila" to 5, "glaciar" to 6, "diablo" to 5,
            ),
            services = mapOf("cafeteria" to 50, "alquiler" to 40, "escuela" to 30, "tienda" to 20, "restaurante" to 10),
            progress = Progress(
                seasons = 1, crystals = 13, crystalsEarned = 25, perks = setOf("capital", "plantilla"),
                records = mapOf("1:2" to 1_494.0, "1:3" to 6_306.0),
            ),
        ),
    )

    /** La misma Cumbre, pero en la cuarta temporada y con los Cristales que pide la Gran Estación. */
    private fun readyToMove() = summit().let {
        it.copy(progress = it.progress.copy(seasons = 3, crystalsEarned = Balance.GREAT_STATION_CRYSTALS))
    }

    /** La Gran Estación recién estrenada, en el Valle. */
    private fun greatArrival() = GameEngine.closeSeason(readyToMove(), 0L, moveOn = true)!!.let(::revealed)

    /** La Gran Estación con los Picos recién abiertos (de la partida del bot). */
    private fun greatPeaks() = revealed(GreatFixtures.picos)

    private fun tabNode(tab: ShopTab) = compose.onNode(hasText(context.getString(tab.label)) and isSelectable())

    /** Dos horas fuera con la estación de [zoneReady] funcionando. */
    private fun offlineReport(): OfflineReport =
        GameEngine.applyOffline(zoneReady().copy(lastSeenEpochMs = 1_000L), 1_000L + 2 * 3600_000L).report()!!

    /** La Zona media recién abierta: desde aquí hay anuncios. */
    private fun zoneOpened() = revealed(GameEngine.unlockZone(zoneReady())!!)

    private val turboMult = Fmt.compact(Balance.TURBO_MULT)

    /** El botón Turbo del HUD cuando no está en marcha («×2»). */
    private fun turboOffer() = compose.onNodeWithContentDescription(context.getString(R.string.turbo_offer_cd, turboMult))

    private fun turboWatch() = compose.onNodeWithText(context.getString(R.string.turbo_watch, Fmt.duration(Balance.TURBO_SECONDS)))

    private fun doubleButton() = compose.onNodeWithText(context.getString(R.string.offline_double))

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `primera vez solo se ofrece el Taquillero y la taquilla vende`() {
        val game = FakeGame(GameEngine.newGame())
        show(game)
        compose.onNodeWithText("Taquillero").assertExists()
        compose.onNodeWithText("Cartel en la carretera").assertDoesNotExist()
        compose.onNodeWithText("Remontes").assertDoesNotExist()

        val mountain = compose.onNodeWithContentDescription(context.getString(R.string.a11y_mountain))
        repeat(4) { mountain.performCustomAccessibilityActionWithLabel(context.getString(R.string.a11y_sell)) }
        assertEquals(20.0, game.state.money, 1e-9)
        compose.onNodeWithContentDescription(context.getString(R.string.hud_money_cd, Fmt.money(20.0))).assertExists()

        compose.onNodeWithText(context.getString(R.string.action_buy)).performClick()
        assertEquals(1, game.state.generatorCount("taquillero"))
        assertEquals(0.0, game.state.money, 1e-9)

        // Sin tocar nada, llegan esquiadores y entra dinero.
        game.tick(60.0)
        assertTrue(game.state.totalSkiers > 1.0)
        assertTrue(game.state.money > 0.0)
    }

    @Test
    fun `el aviso de cuello de botella lleva a la pestana que lo arregla`() {
        val game = FakeGame(liftBottleneck())
        assertEquals(Bottleneck.LIFTS, Economy.of(game.state).bottleneck)
        show(game)

        // La mejor opción es construir El Prado, que trae su pista: el aviso abre Remontes y baja
        // hasta su tarjeta, la de la estrella.
        assertEquals("prado", Preview.bestCapacityOffer(game.state, Economy.of(game.state), BuyMode.ONE)?.id)
        compose.onNodeWithText(context.getString(R.string.bottleneck_lifts)).performClick()
        tabNode(ShopTab.LIFTS).assertIsSelected()
        compose.onNodeWithContentDescription(context.getString(R.string.card_best)).assertExists()

        // Mejorar la cinta a telesquí (arriba de la lista): ahora sobra remonte y faltan pistas.
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(0)
        compose.onNodeWithText(context.getString(R.string.action_upgrade)).performClick()
        assertEquals(2, game.state.liftLevel("debutantes"))
        assertEquals(Bottleneck.SLOPES, Economy.of(game.state).bottleneck)
        compose.onNodeWithText(context.getString(R.string.bottleneck_lifts)).assertDoesNotExist()
        // El aviso de las pistas abre la pestaña de la mejor opción para ellas.
        val best = Preview.bestCapacityOffer(game.state, Economy.of(game.state), BuyMode.ONE)
        compose.onNodeWithText(context.getString(R.string.bottleneck_slopes)).performClick()
        tabNode(best?.kind?.tab ?: ShopTab.SLOPES).assertIsSelected()
    }

    @Test
    fun `la mejor opcion para la capacidad lleva la estrella y el aviso lleva a ella`() {
        val game = FakeGame(slopesShort())
        // Faltan pistas. Conejo sube más (+6,8 %), pero Ardilla da más por cada €: 165 € frente a 799 €.
        val best = Preview.bestCapacityOffer(game.state, Economy.of(game.state), BuyMode.ONE)!!
        assertEquals(CapacityKind.SLOPE to "ardilla", best.kind to best.id)
        show(game)
        val star = context.getString(R.string.card_best)
        // En Afluencia no hay estrella: los generadores traen gente, no capacidad.
        compose.onNodeWithContentDescription(star).assertDoesNotExist()

        compose.onNodeWithText(context.getString(R.string.bottleneck_slopes)).performClick()
        tabNode(ShopTab.SLOPES).assertIsSelected()
        // Una sola estrella, en la esquina del icono de Ardilla: a su altura y a la izquierda del nombre.
        compose.onAllNodesWithContentDescription(star).assertCountEquals(1)
        val mark = compose.onNodeWithContentDescription(star).fetchSemanticsNode().boundsInRoot
        val card = compose.onNode(hasText("Ardilla")).fetchSemanticsNode().boundsInRoot
        assertTrue("$mark / $card", mark.bottom > card.top && mark.top < card.bottom && mark.right < card.left)

        // Comprada, la estrella pasa a la siguiente mejor opción.
        assertTrue(game.buySlope("ardilla", BuyMode.ONE))
        compose.waitForIdle()
        val next = Preview.bestCapacityOffer(game.state, Economy.of(game.state), BuyMode.ONE)
        compose.onAllNodesWithContentDescription(star).assertCountEquals(if (next?.kind == CapacityKind.SLOPE) 1 else 0)
    }

    @Test
    fun `la estrella sigue aunque quepan todos`() {
        // Con un solo Taquillero caben todos: no hay aviso, pero la estrella sigue en Ardilla.
        val game = FakeGame(slopesShort().let { it.copy(generators = mapOf("taquillero" to 1)) })
        val eco = Economy.of(game.state)
        assertTrue(eco.demand <= eco.capacity)
        show(game, tab = ShopTab.SLOPES)
        compose.onNodeWithText(context.getString(R.string.bottleneck_slopes)).assertDoesNotExist()
        val star = context.getString(R.string.card_best)
        compose.onAllNodesWithContentDescription(star).assertCountEquals(1)
        val mark = compose.onNodeWithContentDescription(star).fetchSemanticsNode().boundsInRoot
        val card = compose.onNode(hasText("Ardilla")).fetchSemanticsNode().boundsInRoot
        assertTrue("$mark / $card", mark.bottom > card.top && mark.top < card.bottom && mark.right < card.left)
    }

    @Test
    fun `la ficha de un remonte lo mejora`() {
        val game = FakeGame(liftBottleneck())
        val cost = GameEngine.quoteLift(game.state, "debutantes").cost
        show(game, selection = Selection.Lift("debutantes"))

        compose.onNodeWithText(context.getString(R.string.lift_status_busy)).assertExists()
        // Cuánto sube la capacidad de la estación: de 10 a 12 esq/min, lo que dejan las pistas.
        compose.onNodeWithText(context.getString(R.string.detail_station_capacity)).assertExists()
        compose.onNodeWithText(Fmt.gain(0.2)).assertExists()
        val upgrade = context.getString(R.string.detail_button, context.getString(R.string.action_upgrade), Fmt.money(cost))
        compose.onNodeWithText(upgrade).performClick()
        assertEquals(2, game.state.liftLevel("debutantes"))
        assertEquals(150.0 - cost, game.state.money, 1e-9)
        // La ficha sigue abierta y ya enseña el remonte nuevo.
        compose.onNodeWithText(context.getString(R.string.lift_status_ok)).assertExists()
    }

    @Test
    fun `la tarjeta de zona abre la Zona media`() {
        val game = FakeGame(zoneReady())
        show(game, ShopTab.LIFTS)
        compose.onNodeWithText(context.getString(R.string.zone_card_title, context.getString(R.string.zone_2))).assertExists()
        compose.onNodeWithText(context.getString(R.string.action_unlock_zone)).performClick()
        assertEquals(2, game.state.zone)
        assertEquals(4_000.0, game.state.money, 1e-6)
        // La tarjeta de la Cumbre no aparece hasta acercarse a su precio.
        compose.onNodeWithText(context.getString(R.string.zone_card_title, context.getString(R.string.zone_2))).assertDoesNotExist()
    }

    @Test
    fun `el aviso de lo ganado fuera se cierra`() {
        val game = FakeGame(zoneReady(), offlineReport())
        show(game)
        compose.onNodeWithText(context.getString(R.string.offline_title)).assertExists()
        compose.onNodeWithText(context.getString(R.string.offline_ok)).performClick()
        assertNull(game.offline)
        compose.onNodeWithText(context.getString(R.string.offline_title)).assertDoesNotExist()
    }

    @Test
    fun `tras la primera vuelta se pide el permiso de los avisos, una sola vez`() {
        // Al abrir la app no se pide nada.
        val game = FakeGame(zoneReady(), offlineReport())
        show(game)
        assertFalse(game.state.notifyAsked)
        // Al cerrar el primer «Mientras no estabas…», sí.
        compose.onNodeWithText(context.getString(R.string.offline_ok)).performClick()
        assertTrue(game.state.notifyAsked)
    }

    @Test
    fun `con permiso, el aviso de estacion a tope se apaga en ajustes`() {
        shadowOf(ApplicationProvider.getApplicationContext<Application>()).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val game = FakeGame(zoneReady())
        show(game)
        compose.onNodeWithContentDescription(context.getString(R.string.settings)).performClick()
        val toggle = compose.onNodeWithText(context.getString(R.string.settings_notify))
        toggle.assertIsOn()
        toggle.performClick()
        assertFalse(game.state.notifyFull)
        toggle.assertIsOff()
        toggle.performClick()
        assertTrue(game.state.notifyFull)
    }

    @Test
    fun `sin permiso, el aviso de estacion a tope sale apagado`() {
        val game = FakeGame(zoneReady())
        show(game)
        compose.onNodeWithContentDescription(context.getString(R.string.settings)).performClick()
        // Encenderlo pide el permiso a Android: hasta que lo dé, sigue apagado.
        val toggle = compose.onNodeWithText(context.getString(R.string.settings_notify))
        toggle.assertIsOff()
        toggle.performClick()
        toggle.assertIsOff()
    }

    @Test
    fun `ajustes apagan y encienden la musica y los efectos`() {
        val game = FakeGame(zoneReady())
        show(game)
        compose.onNodeWithContentDescription(context.getString(R.string.settings)).performClick()
        val music = compose.onNodeWithText(context.getString(R.string.settings_music))
        val effects = compose.onNodeWithText(context.getString(R.string.settings_effects))
        music.assertIsOn()
        effects.assertIsOn()
        music.performClick()
        music.assertIsOff()
        assertFalse(game.state.music)
        assertTrue("los efectos van aparte", game.state.effects)
        effects.performClick()
        effects.assertIsOff()
        assertFalse(game.state.effects)
        music.performClick()
        music.assertIsOn()
        assertTrue(game.state.music)
    }

    @Test
    fun `ajustes cambian la vibracion y reinician solo tras confirmar`() {
        val game = FakeGame(zoneReady())
        show(game)
        compose.onNodeWithContentDescription(context.getString(R.string.settings)).performClick()
        compose.onNodeWithText(context.getString(R.string.settings_vibration)).performClick()
        assertFalse(game.state.vibration)

        compose.onNodeWithText(context.getString(R.string.settings_reset)).performClick()
        compose.onNodeWithText(context.getString(R.string.cancel)).performClick()
        assertEquals(ZONE_2 + 4_000.0, game.state.money, 0.0)

        compose.onNodeWithText(context.getString(R.string.settings_reset)).performClick()
        compose.onNodeWithText(context.getString(R.string.reset_confirm)).performClick()
        assertEquals(0.0, game.state.money, 0.0)
        assertTrue(game.state.generators.isEmpty())
        assertFalse("los ajustes se conservan", game.state.vibration)
        compose.onNodeWithText(context.getString(R.string.settings_title)).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi", fontScale = 1.3f)
    fun `Ajustes con letra al 130 % llega a Privacidad de anuncios y a Reiniciar`() = settingsReachable("pantalla_29_ajustes_letra_130")

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi", fontScale = 2f)
    fun `Ajustes con letra al 200 % llega a Privacidad de anuncios y a Reiniciar`() = settingsReachable("pantalla_30_ajustes_letra_200")

    /**
     * En una pantalla pequeña con la letra grande, Ajustes no cabe entero: se desplaza hasta
     * «Privacidad de anuncios» y «Reiniciar», que se ven y funcionan. Guarda una captura del final.
     */
    @OptIn(ExperimentalRoborazziApi::class)
    private fun settingsReachable(name: String) {
        val ads = FakeAdService(privacy = true)
        val game = FakeGame(zoneOpened())
        show(game, ads = ads)
        compose.onNodeWithContentDescription(context.getString(R.string.settings)).performClick()
        compose.onNodeWithText(context.getString(R.string.settings_ad_privacy)).performScrollTo().assertIsDisplayed().performClick()
        assertEquals(1, ads.privacyShown)
        // Las cifras de las estadísticas no se parten: con la letra grande, la que baja de línea es la etiqueta.
        for (value in listOf(Fmt.whole(game.state.lifetimeTaps.toDouble()), Fmt.money(game.state.lifetimeEarned))) {
            val node = compose.onNode(hasText(value) and hasAnyAncestor(isDialog())).performScrollTo().fetchSemanticsNode()
            val layout = ArrayList<TextLayoutResult>()
            node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layout)
            assertEquals(value, 1, layout.single().lineCount)
        }
        val reset = compose.onNodeWithText(context.getString(R.string.settings_reset)).performScrollTo().assertIsDisplayed()
        captureScreenRoboImage(File(dir, "$name.png").path)
        reset.performClick()
        compose.onNodeWithText(context.getString(R.string.reset_confirm)).assertIsDisplayed().performClick()
        assertEquals(0.0, game.state.money, 0.0)
        assertEquals(1, game.state.zone)
    }

    @Test
    fun `en la version de pruebas, Ajustes da dinero infinito`() {
        val game = FakeGame(revealed(GameEngine.newGame().copy(money = 42.0)))
        show(game)
        compose.onNodeWithContentDescription(context.getString(R.string.settings)).performClick()
        val toggle = compose.onNodeWithText(context.getString(R.string.settings_infinite_money))
        toggle.assertIsOff()
        toggle.performClick()
        toggle.assertIsOn()
        assertEquals(Balance.INFINITE_MONEY, game.state.money, 0.0)
        // Al apagarlo vuelve el dinero de antes.
        toggle.performClick()
        toggle.assertIsOff()
        assertEquals(42.0, game.state.money, 0.0)
    }

    @Test
    fun `en la de la tienda, Ajustes solo deja apagar el dinero infinito`() {
        // Una partida que viene de la versión de pruebas, con el dinero infinito encendido.
        val game = FakeGame(GameEngine.setInfiniteMoney(revealed(GameEngine.newGame().copy(money = 42.0)), true))
        show(game, testBuild = false)
        val settings = compose.onNodeWithContentDescription(context.getString(R.string.settings))
        settings.performClick()
        val toggle = compose.onNodeWithText(context.getString(R.string.settings_infinite_money))
        toggle.assertIsOn()
        toggle.performClick()
        assertEquals(42.0, game.state.money, 0.0)
        // No desaparece de las manos: sigue ahí, apagado, hasta cerrar los Ajustes.
        toggle.assertIsOff()
        compose.onNodeWithText(context.getString(R.string.close)).performClick()
        // Apagado, al volver a abrirlos ya no sale: en la tienda no se puede encender.
        settings.performClick()
        compose.onNodeWithText(context.getString(R.string.settings_reset)).performScrollTo().assertIsDisplayed()
        toggle.assertDoesNotExist()
        assertFalse(game.state.infiniteMoney)
    }

    @Test
    fun capturaInicio() = shot("pantalla_01_inicio", FakeGame(GameEngine.newGame().copy(introSeen = true)))

    @OptIn(ExperimentalRoborazziApi::class)
    @Test
    fun capturaOffline() {
        compose.mainClock.autoAdvance = false
        show(FakeGame(zoneReady(), offlineReport()))
        repeat(40) { compose.mainClock.advanceTimeByFrame() }
        captureScreenRoboImage(File(dir, "pantalla_10_offline.png").path)
    }

    @OptIn(ExperimentalRoborazziApi::class)
    @Test
    fun capturaAjustes() {
        compose.mainClock.autoAdvance = false
        show(FakeGame(zoneReady()))
        repeat(20) { compose.mainClock.advanceTimeByFrame() }
        compose.onNodeWithContentDescription(context.getString(R.string.settings)).performClick()
        repeat(30) { compose.mainClock.advanceTimeByFrame() }
        captureScreenRoboImage(File(dir, "pantalla_11_ajustes.png").path)
    }

    @OptIn(ExperimentalRoborazziApi::class)
    @Test
    fun capturaProgreso() {
        show(FakeGame(summit()))
        // La hoja necesita que el reloj corra para colocarse y animar su entrada.
        compose.onNodeWithContentDescription(context.getString(R.string.progress)).performClick()
        compose.waitForIdle()
        captureScreenRoboImage(File(dir, "pantalla_12_progreso.png").path)
    }

    @Test
    fun `cerrar la temporada desde Progreso da Cristales y empieza otra`() {
        val game = FakeGame(summit())
        val gained = GameEngine.seasonCrystals(game.state)
        show(game)
        compose.onNodeWithContentDescription(context.getString(R.string.progress)).performClick()
        compose.onNodeWithText(context.getString(R.string.season_close)).performScrollTo().performClick()
        val confirm = context.resources.getQuantityString(R.plurals.season_close_confirm, gained.toInt(), Fmt.whole(gained.toDouble()))
        compose.onNodeWithText(confirm).performClick()
        compose.waitForIdle()
        assertEquals(2, game.state.progress.seasons)
        assertEquals(25 + gained, game.state.progress.crystalsEarned)
        assertEquals(1, game.state.zone)
        // «Capital inicial»: la nueva temporada empieza con dinero y la plantilla fija.
        assertEquals(50_000.0, game.state.money, 0.0)
        assertEquals(10, game.state.generatorCount("taquillero"))
    }

    @Test
    fun `una ventaja se compra con Cristales y queda comprada`() {
        val game = FakeGame(summit())
        show(game)
        compose.onNodeWithContentDescription(context.getString(R.string.progress)).performClick()
        // «Remonte renovado» cuesta 20 y solo hay 13: el botón está gris.
        val price = context.getString(R.string.crystals_cd, "20")
        compose.onNodeWithContentDescription(price).performScrollTo().assertIsNotEnabled()
        game.state = game.state.copy(progress = game.state.progress.copy(crystals = 20))
        compose.onNodeWithContentDescription(price).assertIsEnabled().performClick()
        assertTrue(game.state.progress.hasPerk("telesilla"))
        assertEquals(0L, game.state.progress.crystals)
        compose.onNodeWithContentDescription(price).assertDoesNotExist()
    }

    @Test
    fun capturaCuelloDeBotella() = shot("pantalla_05_cuello_botella", FakeGame(liftBottleneck(money = 85.0)))

    @Test
    fun capturaFichaRemonte() = sheetShot("pantalla_06_ficha_remonte", FakeGame(liftBottleneck()), Selection.Lift("debutantes"))

    @Test
    fun capturaZona() = shot("pantalla_07_zona", FakeGame(zoneReady()), ShopTab.LIFTS)

    @Test
    fun capturaFichaZona() = sheetShot("pantalla_08_ficha_zona", FakeGame(zoneReady()), Selection.Zone(2))

    @Test
    fun capturaFichaPista() = sheetShot(
        "pantalla_09_ficha_pista",
        FakeGame(revealed(liftBottleneck().copy(lifts = mapOf("debutantes" to 2)))),
        Selection.Slope("conejo"),
    )

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun capturaTrasVender() {
        val game = FakeGame(GameEngine.newGame().copy(introSeen = true))
        compose.mainClock.autoAdvance = false
        show(game)
        repeat(30) { compose.mainClock.advanceTimeByFrame() }
        val mountain = compose.onNodeWithContentDescription(context.getString(R.string.a11y_mountain))
        mountain.performCustomAccessibilityActionWithLabel(context.getString(R.string.a11y_sell))
        repeat(12) { compose.mainClock.advanceTimeByFrame() }
        mountain.performCustomAccessibilityActionWithLabel(context.getString(R.string.a11y_sell))
        repeat(6) { compose.mainClock.advanceTimeByFrame() }
        compose.onRoot().captureRoboImage(File(dir, "pantalla_01b_venta.png").path)
    }

    @Test
    fun `al plegar el panel la montana gana lo que ocupaban la lista y su raya`() {
        // Es lo que le dice la pantalla al fondo ([panelRoom]): con eso pinta una vez la montaña de los
        // dos altos y no repinta nada mientras el panel se mueve (ver BackdropTest).
        compose.mainClock.autoAdvance = false
        show(FakeGame(zoneReady()))
        repeat(20) { compose.mainClock.advanceTimeByFrame() }
        val mountain = compose.onNodeWithContentDescription(context.getString(R.string.a11y_mountain))
        val open = mountain.fetchSemanticsNode().size.height
        compose.onNodeWithContentDescription(context.getString(R.string.panel_collapse)).performClick()
        repeat(30) { compose.mainClock.advanceTimeByFrame() }
        val folded = mountain.fetchSemanticsNode().size.height
        val density = context.resources.displayMetrics.density
        val screen = (compose.onRoot().fetchSemanticsNode().size.height / density).dp
        assertEquals(panelRoom(shopListHeight(screen)).value * density, (folded - open).toFloat(), 1f)
        // Y al desplegarlo, la montaña vuelve a su alto.
        compose.onNodeWithContentDescription(context.getString(R.string.panel_expand)).performClick()
        repeat(30) { compose.mainClock.advanceTimeByFrame() }
        assertEquals(open, mountain.fetchSemanticsNode().size.height)
    }

    @Test
    fun capturaRemontes() = shot(
        "pantalla_02_remontes",
        FakeGame(
            revealed(
                GameEngine.newGame().copy(
                    money = 180.0, totalEarned = 420.0, taps = 60,
                    generators = mapOf("taquillero" to 6, "cartel" to 1),
                ),
            ),
        ),
        ShopTab.LIFTS,
    )

    @Test
    fun capturaPistas() = shot("pantalla_03_pistas", FakeGame(slopesShort()), ShopTab.SLOPES)

    @Test
    fun capturaMejoras() = shot(
        "pantalla_04_mejoras",
        FakeGame(
            revealed(
                GameEngine.newGame().copy(
                    zone = 2, money = 95_000.0, totalEarned = 400_000.0, taps = 900, reputation = 4.2,
                    generators = mapOf("taquillero" to 25, "cartel" to 12, "web" to 2),
                    lifts = mapOf("debutantes" to 3, "prado" to 2, "collado" to 2, "bosque" to 1),
                    slopes = mapOf("conejo" to 4, "ardilla" to 2, "prado" to 3, "mirador" to 1, "pinar" to 2, "collado" to 1, "bosque" to 1),
                    services = mapOf("cafeteria" to 12, "alquiler" to 3),
                    upgrades = setOf("tpv", "uniformes", "engrase"),
                ),
            ),
        ),
        ShopTab.UPGRADES,
    )

    @Test
    fun `estrenar la Gran Estacion desde Progreso se muda y empieza en el Valle`() {
        val game = FakeGame(readyToMove())
        val gained = GameEngine.seasonCrystals(game.state)
        show(game)
        compose.onNodeWithContentDescription(context.getString(R.string.progress)).performClick()
        compose.onNodeWithText(context.getString(R.string.great_ready)).performScrollTo()
        compose.onNodeWithText(context.getString(R.string.great_open)).performScrollTo().performClick()
        val confirm = context.resources.getQuantityString(R.plurals.great_open_confirm, gained.toInt(), Fmt.whole(gained.toDouble()))
        compose.onNodeWithText(confirm).performClick()
        compose.waitForIdle()
        val s = game.state
        assertEquals(Stations.great.id, s.progress.station)
        assertEquals(4, s.progress.seasons)
        assertEquals(Balance.GREAT_STATION_CRYSTALS + gained, s.progress.crystalsEarned)
        assertEquals(1, s.zone)
        assertEquals(setOf("capital", "plantilla"), s.progress.perks)
        // «Capital inicial» y «Plantilla fija» también valen allí.
        assertEquals(50_000.0, s.money, 0.0)
        assertEquals(10, s.generatorCount("taquillero"))
    }

    @Test
    fun `sin los Cristales ganados la Gran Estacion solo dice cuanto falta`() {
        show(FakeGame(summit()))
        compose.onNodeWithContentDescription(context.getString(R.string.progress)).performClick()
        val needed = Fmt.whole(Balance.GREAT_STATION_CRYSTALS.toDouble())
        compose.onNodeWithText(context.getString(R.string.great_progress, "25", needed)).performScrollTo()
        compose.onNodeWithText(context.getString(R.string.great_open)).assertDoesNotExist()
    }

    @Test
    fun `en la Gran Estacion Progreso ya no ofrece otra mudanza`() {
        show(FakeGame(greatPeaks()))
        compose.onNodeWithContentDescription(context.getString(R.string.progress)).performClick()
        compose.onNodeWithText(context.getString(R.string.season_close)).performScrollTo()
        compose.onNodeWithText(context.getString(R.string.great_title)).assertDoesNotExist()
        // Los récords de cada estación, con su nombre encima.
        compose.onNodeWithText(context.getString(R.string.station_1)).performScrollTo()
        compose.onNodeWithText(context.getString(R.string.station_2)).performScrollTo()
    }

    @OptIn(ExperimentalRoborazziApi::class)
    @Test
    fun capturaProgresoGranEstacion() {
        show(FakeGame(readyToMove()))
        compose.onNodeWithContentDescription(context.getString(R.string.progress)).performClick()
        compose.onNodeWithText(context.getString(R.string.great_open)).performScrollTo()
        compose.waitForIdle()
        captureScreenRoboImage(File(dir, "pantalla_13_progreso_gran_estacion.png").path)
    }

    /** La llegada: destello, la montaña entera sin velo y, después, la bajada hasta el Valle. */
    @Test
    fun capturaLlegadaGranEstacion() {
        val game = FakeGame(greatArrival())
        compose.mainClock.autoAdvance = false
        show(game, notice = Notice.StationOpened(Stations.great.id, GameEngine.crystalBonus(game.state.progress.crystalsEarned)))
        // A 1,3 s: ya sin destello, en plena pausa con toda la montaña a la vista.
        repeat(78) { compose.mainClock.advanceTimeByFrame() }
        compose.onRoot().captureRoboImage(File(dir, "pantalla_14_llegada_gran_estacion.png").path)
        // Al acabar la bajada solo queda el Valle a la vista.
        repeat(180) { compose.mainClock.advanceTimeByFrame() }
        compose.onRoot().captureRoboImage(File(dir, "pantalla_15_gran_estacion_valle.png").path)
    }

    @Test
    fun capturaGranEstacionPicos() = shot("pantalla_16_gran_estacion_picos", FakeGame(greatPeaks()), ShopTab.LIFTS)

    @Test
    fun `Progreso ensena los logros mas cercanos y la lista entera`() {
        val game = FakeGame(liftBottleneck())
        show(game)
        compose.onNodeWithContentDescription(context.getString(R.string.progress)).performClick()
        val total = Balance.achievements.size
        compose.onNodeWithText(context.getString(R.string.achievements_title, 1, total)).performScrollTo()
        // La reputación va por la mitad (2,5 de 4,95 estrellas): es el logro más cercano.
        compose.onNodeWithText(context.getString(R.string.ach_estrellas)).performScrollTo()
        compose.onNodeWithText(context.getString(R.string.achievement_progress, Fmt.percent(0.5))).performScrollTo()
        // La lista entera, con el ya conseguido marcado.
        compose.onNodeWithText(context.getString(R.string.ach_tienda)).assertDoesNotExist()
        compose.onNodeWithText(context.getString(R.string.achievements_show_all)).performScrollTo().performClick()
        compose.onNodeWithText(context.getString(R.string.ach_tienda)).performScrollTo()
        compose.onNodeWithText(context.getString(R.string.achievement_done)).performScrollTo()
        // Abrir Progreso deja vistos los logros: el punto del HUD ya no avisa de ellos.
        assertEquals(1, game.state.progress.achievementsSeen)
    }

    @OptIn(ExperimentalRoborazziApi::class)
    @Test
    fun capturaLogros() {
        show(FakeGame(summit()))
        compose.onNodeWithContentDescription(context.getString(R.string.progress)).performClick()
        compose.onNodeWithText(context.getString(R.string.achievements_show_all)).performScrollTo()
        compose.waitForIdle()
        captureScreenRoboImage(File(dir, "pantalla_17_logros.png").path)
    }

    @Test
    fun capturaAvisoLogro() {
        compose.mainClock.autoAdvance = false
        show(FakeGame(zoneReady()), notice = Notice.AchievementsEarned(listOf("zona_media")))
        repeat(40) { compose.mainClock.advanceTimeByFrame() }
        compose.onRoot().captureRoboImage(File(dir, "pantalla_18_aviso_logro.png").path)
    }

    /** La partida guardada no se ha podido leer: el aviso lo dice entero, con su icono de alerta. */
    @Test
    fun capturaAvisoPartidaIlegible() {
        compose.mainClock.autoAdvance = false
        show(FakeGame(revealed(GameEngine.newGame())), notice = Notice.SaveUnreadable)
        repeat(40) { compose.mainClock.advanceTimeByFrame() }
        compose.onNodeWithText(context.getString(R.string.notice_save_unreadable)).assertIsDisplayed()
        compose.onRoot().captureRoboImage(File(dir, "pantalla_28_partida_ilegible.png").path)
    }

    @Test
    fun `tocar la nube desata la nevada y el HUD lo dice`() {
        val game = FakeGame(zoneReady().copy(weather = Weather(nextCloudIn = 0.0, cloudLeft = 12.0)))
        val before = Economy.of(game.state).incomePerSecond
        show(game)
        val mult = Fmt.compact(Balance.SNOW_MULT)
        val cloud = compose.onNodeWithContentDescription(
            context.getString(R.string.a11y_cloud, mult, Fmt.duration(Balance.SNOW_SECONDS)),
        )
        compose.onNodeWithContentDescription(context.getString(R.string.hud_snow_cd, mult)).assertDoesNotExist()

        cloud.performClick()
        assertTrue(game.state.weather.snowing)
        assertEquals(before * Balance.SNOW_MULT, Economy.of(game.state).incomePerSecond, 1e-9 * before)
        compose.onNodeWithContentDescription(context.getString(R.string.hud_snow_cd, mult)).assertExists()
        // La nube se ha ido: no se puede tocar dos veces.
        cloud.assertDoesNotExist()
        assertFalse(game.catchCloud())
    }

    @Test
    fun capturaNube() {
        shot("pantalla_19_nube", FakeGame(zoneReady().copy(weather = Weather(nextCloudIn = 0.0, cloudLeft = 11.0))))
    }

    @Test
    fun capturaNevada() {
        compose.mainClock.autoAdvance = false
        val snowing = zoneReady().copy(weather = Weather(nextCloudIn = 600.0, snowLeft = 50.0))
        show(FakeGame(snowing), notice = Notice.SnowStarted)
        repeat(40) { compose.mainClock.advanceTimeByFrame() }
        compose.onRoot().captureRoboImage(File(dir, "pantalla_20_nevada.png").path)
    }

    // --- Sonido, con el AudioOut falso ---

    /** Reloj del sonido (ms): el test lo mueve a mano. */
    private var now = 0L
    private val audio = FakeAudio()

    /** El sonido de la pantalla, con la app delante y la partida leída. */
    private val sound = Sound(audio, clock = { now }).apply {
        foreground(true)
        settings(effects = true, music = true)
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `la Taquilla y las compras suenan, cada una con lo suyo`() {
        val game = FakeGame(GameEngine.newGame())
        show(game, sound = sound)
        val mountain = compose.onNodeWithContentDescription(context.getString(R.string.a11y_mountain))
        repeat(4) {
            mountain.performCustomAccessibilityActionWithLabel(context.getString(R.string.a11y_sell))
            now += 300
        }
        compose.onNodeWithText(context.getString(R.string.action_buy)).performClick()
        assertEquals(1, game.state.generatorCount("taquillero"))
        assertEquals(Sfx.TAPS + Sfx.BUY_FLOW, audio.sfx)
        assertTrue("la música suena", audio.music)
    }

    @Test
    fun `llegar a 10 taquilleros suena con un brillo encima`() {
        val game = FakeGame(GameEngine.newGame().copy(money = 1e6, generators = mapOf("taquillero" to 9), introSeen = true))
        show(game, sound = sound)
        compose.onNodeWithText(context.getString(R.string.action_buy)).performClick()
        compose.waitForIdle()
        assertEquals(10, game.state.generatorCount("taquillero"))
        assertEquals(listOf(Sfx.BUY_FLOW, Sfx.MILESTONE), audio.sfx)
    }

    @Test
    fun `la ficha de un remonte suena a mejorar remonte`() {
        val game = FakeGame(liftBottleneck())
        val cost = GameEngine.quoteLift(game.state, "debutantes").cost
        show(game, selection = Selection.Lift("debutantes"), sound = sound)
        compose.onNodeWithText(context.getString(R.string.detail_button, context.getString(R.string.action_upgrade), Fmt.money(cost)))
            .performClick()
        assertEquals(listOf(Sfx.LIFT), audio.sfx)
    }

    @Test
    fun `abrir la zona no suena a comprar, porque suena su aviso`() {
        val game = FakeGame(zoneReady())
        show(game, ShopTab.LIFTS, sound = sound)
        compose.onNodeWithText(context.getString(R.string.action_unlock_zone)).performClick()
        assertEquals(2, game.state.zone)
        assertTrue(audio.played.isEmpty())
    }

    @Test
    fun `un aviso suena al salir en pantalla y baja la musica`() {
        show(FakeGame(zoneReady()), notice = Notice.ZoneOpened(2, 600.0, record = false), sound = sound)
        compose.waitForIdle()
        assertEquals(listOf(Sfx.ZONE), audio.sfx)
        assertEquals(listOf(Sfx.ZONE.duckMillis), audio.ducks)
    }

    @Test
    fun `la oferta con un dialogo abierto ni sale ni suena, y el resumen al volver si`() {
        show(FakeGame(zoneReady(), offlineReport()), notice = Notice.Offer, sound = sound)
        compose.waitForIdle()
        assertEquals(listOf(Sfx.OFFLINE), audio.sfx)
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `con los efectos apagados la Taquilla y las compras no suenan`() {
        sound.settings(effects = false, music = true)
        val game = FakeGame(GameEngine.newGame())
        show(game, sound = sound)
        val mountain = compose.onNodeWithContentDescription(context.getString(R.string.a11y_mountain))
        repeat(4) { mountain.performCustomAccessibilityActionWithLabel(context.getString(R.string.a11y_sell)) }
        compose.onNodeWithText(context.getString(R.string.action_buy)).performClick()
        assertEquals(1, game.state.generatorCount("taquillero"))
        assertTrue(audio.played.isEmpty())
    }

    // --- Anuncios recompensados, con el AdService falso ---

    @Test
    fun `los anuncios no salen hasta abrir la Zona media`() {
        val ads = FakeAdService()
        val game = FakeGame(zoneReady(), offlineReport())
        show(game, ads = ads)
        compose.onNodeWithText(context.getString(R.string.offline_title)).assertExists()
        doubleButton().assertDoesNotExist()
        turboOffer().assertDoesNotExist()
        assertEquals("ni siquiera se pide el consentimiento", 0, ads.started)

        game.dismissOffline()
        assertTrue(game.unlockZone())
        compose.waitForIdle()
        turboOffer().assertExists().assertTouchHeightIsEqualTo(48.dp)
        assertEquals(1, ads.started)
    }

    @Test
    fun `los botones de anuncio solo salen con uno cargado`() {
        val ads = FakeAdService(ready = false)
        show(FakeGame(zoneOpened(), offlineReport()), ads = ads)
        compose.onNodeWithText(context.getString(R.string.offline_title)).assertExists()
        doubleButton().assertDoesNotExist()
        turboOffer().assertDoesNotExist()
        // Llega un anuncio: salen los dos botones.
        ads.ready.value = true
        doubleButton().assertExists()
        turboOffer().assertExists()
        // Sin conexión (o sin anuncio) se van, y el juego sigue igual.
        ads.ready.value = false
        doubleButton().assertDoesNotExist()
        turboOffer().assertDoesNotExist()
        assertEquals(0, ads.shown)
    }

    @Test
    fun `el Turbo solo llega si el anuncio se ve entero`() {
        val ads = FakeAdService(completes = false)
        val game = FakeGame(zoneOpened())
        show(game, ads = ads)
        turboOffer().performClick()
        turboWatch().performClick()
        assertEquals(1, ads.shown)
        assertEquals("cerrado antes de tiempo: nada", 0.0, game.state.progress.turboSeconds, 0.0)
        turboWatch().assertExists()

        ads.completes = true
        turboWatch().performClick()
        assertEquals(Balance.TURBO_SECONDS, game.state.progress.turboSeconds, 0.0)
        // El diálogo se cierra y el HUD enseña la cuenta atrás.
        turboWatch().assertDoesNotExist()
        compose.onNodeWithContentDescription(
            context.getString(R.string.turbo_active_cd, turboMult, Fmt.duration(Balance.TURBO_SECONDS)),
        ).assertExists()
    }

    @Test
    fun `con 4 h de Turbo el dialogo no ofrece otro anuncio`() {
        val full = zoneOpened().let { it.copy(progress = it.progress.copy(turboSeconds = Balance.TURBO_MAX_SECONDS)) }
        show(FakeGame(full), ads = FakeAdService())
        compose.onNodeWithContentDescription(
            context.getString(R.string.turbo_active_cd, turboMult, Fmt.duration(Balance.TURBO_MAX_SECONDS)),
        ).performClick()
        turboWatch().assertDoesNotExist()
        val wait = Fmt.duration(Balance.TURBO_MAX_SECONDS - Balance.TURBO_SECONDS)
        compose.onNodeWithText(context.getString(R.string.turbo_full, wait)).assertExists()
    }

    @Test
    fun `doblar lo ganado fuera suma una vez y solo con el anuncio entero`() {
        val ads = FakeAdService(completes = false)
        val report = offlineReport()
        val game = FakeGame(zoneOpened(), report)
        val money = game.state.money
        show(game, ads = ads)
        doubleButton().performClick()
        assertEquals(money, game.state.money, 0.0)
        assertFalse(game.offline!!.doubled)

        ads.completes = true
        doubleButton().performClick()
        assertEquals(money + report.earned, game.state.money, 1e-6)
        assertTrue(game.offline!!.doubled)
        doubleButton().assertDoesNotExist()
        compose.onNodeWithText(context.getString(R.string.offline_doubled)).assertExists()
        assertEquals(2, ads.shown)
    }

    @Test
    fun `cerrar la temporada viendo el anuncio da un 25 % mas de Cristales`() {
        val ads = FakeAdService(ready = false)
        val game = FakeGame(summit())
        val withAd = GameEngine.seasonCrystals(game.state, adBonus = true)
        val adText = context.resources.getQuantityString(R.plurals.season_ad, withAd.toInt(), Fmt.whole(withAd.toDouble()))
        show(game, ads = ads)
        compose.onNodeWithContentDescription(context.getString(R.string.progress)).performClick()
        compose.onNodeWithText(context.getString(R.string.season_close)).performScrollTo().performClick()
        compose.onNodeWithText(adText).assertDoesNotExist()

        ads.ready.value = true
        compose.onNodeWithText(adText).performClick()
        compose.waitForIdle()
        assertEquals(2, game.state.progress.seasons)
        assertEquals(25 + withAd, game.state.progress.crystalsEarned)
    }

    @Test
    fun `privacidad de anuncios sale en Ajustes solo si hace falta`() {
        val ads = FakeAdService(privacy = false)
        show(FakeGame(zoneOpened()), ads = ads)
        compose.onNodeWithContentDescription(context.getString(R.string.settings)).performClick()
        val entry = compose.onNodeWithText(context.getString(R.string.settings_ad_privacy))
        entry.assertDoesNotExist()
        ads.privacyOptions.value = true
        entry.performClick()
        assertEquals(1, ads.privacyShown)
    }

    /**
     * Tras reiniciar, los anuncios no vuelven hasta la Zona media, pero «Privacidad de anuncios»
     * sigue en Ajustes mientras UMP diga que hace falta. Y no se vuelve a pedir el consentimiento.
     */
    @Test
    fun `privacidad de anuncios sigue en Ajustes tras reiniciar sin pedir el consentimiento`() {
        val ads = FakeAdService(privacy = true)
        val game = FakeGame(zoneOpened())
        show(game, ads = ads)
        compose.waitForIdle()
        assertEquals(1, ads.started)
        compose.onNodeWithContentDescription(context.getString(R.string.settings)).performClick()
        compose.onNodeWithText(context.getString(R.string.settings_reset)).performScrollTo().performClick()
        compose.onNodeWithText(context.getString(R.string.reset_confirm)).performClick()
        assertEquals(1, game.state.zone)

        compose.onNodeWithContentDescription(context.getString(R.string.settings)).performClick()
        compose.onNodeWithText(context.getString(R.string.settings_ad_privacy)).performScrollTo().performClick()
        assertEquals(1, ads.privacyShown)
        assertEquals("sin Zona media no se arrancan los anuncios", 1, ads.started)
        assertTrue("se mira si hace falta la privacidad", ads.privacyChecks >= 1)
    }

    @OptIn(ExperimentalRoborazziApi::class)
    @Test
    fun capturaTurbo() {
        compose.mainClock.autoAdvance = false
        val left = 2.5 * 3600.0
        val game = FakeGame(zoneOpened().let { it.copy(progress = it.progress.copy(turboSeconds = left)) })
        show(game, ads = FakeAdService())
        repeat(40) { compose.mainClock.advanceTimeByFrame() }
        compose.onRoot().captureRoboImage(File(dir, "pantalla_21_turbo_hud.png").path)
        compose.onNodeWithContentDescription(context.getString(R.string.turbo_active_cd, turboMult, Fmt.duration(left))).performClick()
        repeat(30) { compose.mainClock.advanceTimeByFrame() }
        captureScreenRoboImage(File(dir, "pantalla_22_turbo.png").path)
    }

    @OptIn(ExperimentalRoborazziApi::class)
    @Test
    fun capturaOfflineDoblar() {
        compose.mainClock.autoAdvance = false
        show(FakeGame(zoneOpened(), offlineReport()), ads = FakeAdService())
        repeat(40) { compose.mainClock.advanceTimeByFrame() }
        captureScreenRoboImage(File(dir, "pantalla_23_offline_doblar.png").path)
    }

    @OptIn(ExperimentalRoborazziApi::class)
    @Test
    fun capturaCierreConAnuncio() {
        show(FakeGame(summit()), ads = FakeAdService())
        compose.onNodeWithContentDescription(context.getString(R.string.progress)).performClick()
        compose.onNodeWithText(context.getString(R.string.season_close)).performScrollTo().performClick()
        compose.waitForIdle()
        captureScreenRoboImage(File(dir, "pantalla_24_cierre_anuncio.png").path)
    }

    // --- Pop-ups del HUD ---

    /** Toca la cifra del HUD que abre el pop-up de [info]. */
    private fun openInfo(s: GameState, info: HudInfo) {
        val eco = Economy.of(s)
        val cd = when (info) {
            HudInfo.MONEY -> context.getString(R.string.hud_money_cd, Fmt.money(s.money))
            HudInfo.SKIERS -> context.getString(R.string.hud_skiers_cd, Fmt.compact(eco.served))
            HudInfo.REPUTATION -> context.getString(R.string.hud_reputation_cd, Fmt.oneDecimal(s.reputation))
        }
        compose.onNodeWithContentDescription(cd).performClick()
    }

    private fun closeInfo() {
        compose.onNodeWithText(context.getString(R.string.close)).performClick()
        compose.waitForIdle()
    }

    @Test
    fun tocarElDineroLosEsquiadoresOLaEstrellaExplicaDeDondeSale() {
        // Con la Megafonía (aguantan un 10 % más de cola) y los Cañones (satisfacción mínima).
        val game = FakeGame(zoneReady().copy(upgrades = setOf("megafonia", "canones")))
        show(game)
        val s = game.state
        val eco = Economy.of(s)
        // El dinero: la cifra exacta y los ingresos por segundo.
        openInfo(s, HudInfo.MONEY)
        compose.onNodeWithText(context.getString(R.string.info_money_title)).assertExists()
        compose.onNodeWithText(context.getString(R.string.info_money_value, Fmt.exact(s.money))).assertExists()
        compose.onNodeWithText(context.getString(R.string.info_income_value, Fmt.exact(eco.incomePerSecond))).assertExists()
        closeInfo()
        // Los esquiadores: la menor de demanda y capacidad. Aquí mandan las pistas, así que esa cifra
        // sale en el HUD, en grande, en las pistas y en la capacidad; la demanda sale una sola vez.
        openInfo(s, HudInfo.SKIERS)
        compose.onNodeWithText(context.getString(R.string.info_skiers_value, Fmt.exact(eco.demand))).assertExists()
        compose.onNodeWithText(context.getString(R.string.info_capacity)).assertExists()
        closeInfo()
        // La barra de demanda abre el mismo.
        compose.onNodeWithText(context.getString(R.string.hud_demand_capacity, Fmt.compact(eco.demand), Fmt.compact(eco.capacity)))
            .performClick()
        compose.onNodeWithText(context.getString(R.string.info_capacity)).assertExists()
        closeInfo()
        // La estrella: la reputación exacta y hacia dónde va.
        openInfo(s, HudInfo.REPUTATION)
        compose.onNodeWithText(context.getString(R.string.info_rep_value, Fmt.fixed(s.reputation, 2))).assertExists()
        val target = Fmt.fixed(eco.satisfaction * Balance.REP_MAX, 2)
        compose.onNodeWithText(context.getString(R.string.info_rep_target_value, target)).assertExists()
        // Las mejoras salen en la cuenta, y la nota da la fórmula con su margen.
        compose.onNodeWithText(context.getString(R.string.info_tolerance)).assertExists()
        compose.onNodeWithText(context.getString(R.string.info_floor)).assertExists()
        val tolerance = eco.modifiers.queueTolerance
        compose.onNodeWithText(context.getString(R.string.info_rep_formula_tolerance, Fmt.percent(tolerance), Fmt.exact(tolerance)))
            .assertExists()
        closeInfo()
        compose.onNodeWithText(context.getString(R.string.info_rep_title)).assertDoesNotExist()
    }

    @OptIn(ExperimentalRoborazziApi::class)
    private fun infoShot(name: String, game: FakeGame, info: HudInfo) {
        compose.mainClock.autoAdvance = false
        show(game)
        repeat(20) { compose.mainClock.advanceTimeByFrame() }
        openInfo(game.state, info)
        repeat(30) { compose.mainClock.advanceTimeByFrame() }
        captureScreenRoboImage(File(dir, "$name.png").path)
    }

    /** Con Cristales, logros y Turbo, para que salgan las filas de los multiplicadores. */
    @Test
    fun capturaInfoDinero() = infoShot(
        "pantalla_25_info_dinero",
        FakeGame(summit().let { it.copy(progress = it.progress.copy(turboSeconds = 3600.0)) }),
        HudInfo.MONEY,
    )

    @Test
    fun capturaInfoEsquiadores() = infoShot("pantalla_26_info_esquiadores", FakeGame(zoneReady()), HudInfo.SKIERS)

    @Test
    fun capturaInfoReputacion() = infoShot("pantalla_27_info_reputacion", FakeGame(zoneReady()), HudInfo.REPUTATION)

    // --- Zonas de toque ---

    /** Lo que se puede tocar y se ve entero, si mide menos de 48 dp de ancho o de alto. */
    private fun smallTargets(where: String): List<String> {
        val min = with(compose.density) { 48.dp.toPx() } - 1f
        return compose.onAllNodes(hasClickAction()).fetchSemanticsNodes()
            .filter { n ->
                // Lo que asoma por el borde de una lista con scroll mide menos solo en pantalla.
                val whole = n.boundsInRoot.width >= n.size.width - 1 && n.boundsInRoot.height >= n.size.height - 1
                val t = n.touchBoundsInRoot
                whole && (t.width < min || t.height < min)
            }
            .map { n ->
                val label = n.config.getOrElseNullable(SemanticsProperties.Text) { null }?.joinToString()
                    ?: n.config.getOrElseNullable(SemanticsProperties.ContentDescription) { null }?.joinToString()
                "$where: «$label»"
            }
    }

    @Test
    fun todoLoQueSeTocaMideAlMenos48dp() {
        val small = ArrayList<String>()
        val game = FakeGame(summit().let { it.copy(progress = it.progress.copy(turboSeconds = 3600.0)) }, offlineReport())
        show(game, ads = FakeAdService(privacy = true))
        small += smallTargets("offline")
        game.dismissOffline()
        compose.waitForIdle()
        for (tab in ShopTab.entries) {
            tabNode(tab).performClick()
            compose.waitForIdle()
            small += smallTargets("pestaña ${tab.name}")
        }
        compose.onNodeWithContentDescription(context.getString(R.string.settings)).performClick()
        compose.waitForIdle()
        small += smallTargets("ajustes")
        compose.onNodeWithText(context.getString(R.string.close)).performClick()
        compose.waitForIdle()
        compose.onNodeWithContentDescription(context.getString(R.string.turbo_active_cd, turboMult, Fmt.duration(3600.0))).performClick()
        compose.waitForIdle()
        small += smallTargets("turbo")
        compose.onNodeWithText(context.getString(R.string.not_now)).performClick()
        compose.waitForIdle()
        for (info in HudInfo.entries) {
            openInfo(game.state, info)
            compose.waitForIdle()
            small += smallTargets("pop-up ${info.name}")
            closeInfo()
        }
        compose.onNodeWithContentDescription(context.getString(R.string.progress)).performClick()
        compose.waitForIdle()
        small += smallTargets("progreso")
        compose.onNodeWithText(context.getString(R.string.season_close)).performScrollTo().performClick()
        compose.waitForIdle()
        small += smallTargets("cierre")
        assertEquals(emptyList<String>(), small)
    }

    // ------------------------------------------------------------------ Claridad: mensajes y letra

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `una partida nueva empieza con el mensaje de inicio, que deja jugar y se cierra`() {
        val game = FakeGame(GameEngine.newGame())
        show(game)
        compose.onNodeWithText(context.getString(R.string.intro_goal)).assertIsDisplayed()
        assertEquals(emptyList<String>(), smallTargets("inicio"))
        // Con el mensaje abierto, la taquilla vende.
        compose.onNodeWithContentDescription(context.getString(R.string.a11y_mountain))
            .performCustomAccessibilityActionWithLabel(context.getString(R.string.a11y_sell))
        assertTrue(game.state.money > 0.0)
        compose.onNodeWithText(context.getString(R.string.intro_ok)).performClick()
        assertTrue(game.state.introSeen)
        compose.waitForIdle()
        compose.onNodeWithText(context.getString(R.string.intro_goal)).assertDoesNotExist()
    }

    @Test
    fun `el mensaje de inicio se aparta mientras sale un aviso`() {
        show(FakeGame(GameEngine.newGame()), notice = Notice.SaveUnreadable)
        compose.onNodeWithText(context.getString(R.string.notice_save_unreadable)).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.intro_goal)).assertDoesNotExist()
    }

    @Test
    fun capturaMensajeInicio() = shot("pantalla_31_mensaje_inicio", FakeGame(GameEngine.newGame()))

    /** La Cumbre recién abierta en la primera temporada: su mensaje aún no se ha visto. */
    private fun firstSummit() = summit().let {
        it.copy(progress = it.progress.copy(seasons = 0, crystals = 0, crystalsEarned = 0, perks = emptySet()), summitTipSeen = false)
    }

    @OptIn(ExperimentalRoborazziApi::class)
    @Test
    fun `la primera vez que se abre la Cumbre se explica cerrar la temporada`() {
        val game = FakeGame(firstSummit())
        compose.mainClock.autoAdvance = false
        show(game)
        repeat(40) { compose.mainClock.advanceTimeByFrame() }
        val crystals = GameEngine.seasonCrystals(game.state)
        for (text in listOf(
            context.getString(R.string.summit_tip_title),
            context.getString(R.string.summit_tip_close),
            context.getString(R.string.summit_tip_bonus, Fmt.percent(Balance.CRYSTAL_BONUS)),
            context.getString(R.string.summit_tip_more, crystals),
            context.getString(R.string.summit_tip_goal, Balance.GREAT_STATION_CRYSTALS),
        )) {
            compose.onNodeWithText(text).assertIsDisplayed()
        }
        captureScreenRoboImage(File(dir, "pantalla_32_mensaje_cumbre.png").path)
        compose.onNodeWithText(context.getString(R.string.summit_tip_ok)).performClick()
        repeat(20) { compose.mainClock.advanceTimeByFrame() }
        assertTrue(game.state.summitTipSeen)
        compose.onNodeWithText(context.getString(R.string.summit_tip_title)).assertDoesNotExist()
    }

    @Test
    fun `el mensaje de la Cumbre espera a que pase el aviso de la zona`() {
        show(FakeGame(firstSummit()), notice = Notice.ZoneOpened(3, 5_400.0, record = false))
        compose.onNodeWithText(context.getString(R.string.summit_tip_title)).assertDoesNotExist()
    }

    @Test
    fun `las tarjetas dicen cuanto cambian los ingresos al comprar`() {
        val game = FakeGame(slopesShort())
        show(game)
        val s = game.state
        val eco = Economy.of(s)
        // Faltan pistas: más afluencia baja los ingresos y otra pista los sube.
        val flow = Preview.incomeChange(s, eco, Purchase.Generator("taquillero", BuyMode.ONE))!!
        assertTrue("$flow", flow < 0.0)
        val taquillero = context.getString(ContentNames.generator("taquillero"))
        compose.onNode(hasText(taquillero) and hasText(context.getString(R.string.income_now, Fmt.change(flow)))).assertExists()
        tabNode(ShopTab.SLOPES).performClick()
        compose.waitForIdle()
        val slope = Preview.incomeChange(s, eco, Purchase.Slope("ardilla", BuyMode.ONE))!!
        assertTrue("$slope", slope > 0.0)
        val ardilla = context.getString(ContentNames.slope("ardilla"))
        compose.onNode(hasText(ardilla) and hasText(context.getString(R.string.income_now, Fmt.change(slope)))).assertExists()
    }

    // Letra grande: el HUD, las pestañas, el selector, el aviso de cuello de botella y los textos de
    // la montaña llegan como mucho a 1,15×; el resto crece con la letra del sistema, sin cortarse.

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun `letra al 100 % en 360x640, sin textos cortados`() = bigFont("letra_100_360x640")

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi", fontScale = 1.3f)
    fun `letra al 130 % en 360x640, sin textos cortados`() = bigFont("letra_130_360x640")

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi", fontScale = 2f)
    fun `letra al 200 % en 360x640, sin textos cortados`() = bigFont("letra_200_360x640")

    @Test
    fun `letra al 100 % en 392x850, sin textos cortados`() = bigFont("letra_100_392x850")

    @Test
    @Config(fontScale = 1.3f)
    fun `letra al 130 % en 392x850, sin textos cortados`() = bigFont("letra_130_392x850")

    @Test
    @Config(fontScale = 2f)
    fun `letra al 200 % en 392x850, sin textos cortados`() = bigFont("letra_200_392x850")

    /**
     * Los textos que se ven y no caben enteros. No sirve `hasVisualOverflow`: con esta versión de
     * Compose compara la caja con el ancho máximo que se le ofrece y da «cortado» casi siempre. Se
     * mira lo que se ve: que no falte altura, que ninguna línea lleve «…», que se llegue al final
     * del texto y que ninguna línea sea más ancha que su caja.
     */
    private fun overflowing(where: String): List<String> =
        compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true)
            .fetchSemanticsNodes()
            .mapNotNull { node ->
                val layout = ArrayList<TextLayoutResult>()
                node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layout)
                val l = layout.firstOrNull()
                if (l != null && l.isCut()) "$where: «${l.layoutInput.text}»" else null
            }

    private fun TextLayoutResult.isCut(): Boolean {
        if (didOverflowHeight) return true
        val lines = 0 until lineCount
        if (lines.any { isLineEllipsized(it) }) return true
        if (getLineEnd(lineCount - 1, visibleEnd = true) < layoutInput.text.text.trimEnd().length) return true
        return lines.any { getLineRight(it) - getLineLeft(it) > size.width + 1f }
    }

    /**
     * La Cumbre con las cifras más largas de la partida (el HUD con «999 mil B €») y el cuello de
     * botella a la vista. Guarda una captura y mira todas las pestañas, también con ×10 y Máx:
     * ningún texto se corta.
     */
    private fun bigFont(name: String) {
        val game = FakeGame(summit().copy(money = 999.4e15))
        compose.mainClock.autoAdvance = false
        show(game)
        repeat(40) { compose.mainClock.advanceTimeByFrame() }
        compose.onRoot().captureRoboImage(File(dir, "$name.png").path)
        compose.mainClock.autoAdvance = true
        compose.onNodeWithText(Fmt.money(game.state.money)).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.bottleneck_slopes)).assertIsDisplayed()
        val cut = ArrayList<String>()
        for (tab in ShopTab.entries) {
            tabNode(tab).performClick()
            compose.waitForIdle()
            cut += overflowing(tab.name)
        }
        tabNode(ShopTab.FLOW).performClick()
        for (mode in listOf(R.string.buy_x10, R.string.buy_max)) {
            compose.onNodeWithText(context.getString(mode)).performClick()
            compose.waitForIdle()
            cut += overflowing("${ShopTab.FLOW} ${context.getString(mode)}")
        }
        assertEquals(emptyList<String>(), cut)
    }
}
