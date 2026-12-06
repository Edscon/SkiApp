package com.skiapp.data

import com.skiapp.engine.BuyMode
import com.skiapp.engine.GameEngine
import com.skiapp.engine.GameState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SaveCodecTest {
    @Test
    fun `guardar y cargar devuelve la misma partida`() {
        var s = GameEngine.newGame(123L).copy(money = 1e6, taps = 77, reputation = 3.7)
        s = GameEngine.buyGenerator(s, "taquillero", BuyMode.TEN)!!
        s = GameEngine.buyLift(s, "prado")!!
        s = s.copy(upgrades = setOf("tpv"), revealed = s.revealed + "tab:lifts")
        assertEquals(s, SaveCodec.decode(SaveCodec.encode(s)))
    }

    @Test
    fun `ignora campos desconocidos y rellena los que faltan`() {
        val s = SaveCodec.decode("""{"version":1,"money":42.0,"campoDelFuturo":true}""")!!
        assertEquals(42.0, s.money, 0.0)
        assertEquals(1, s.liftLevel("debutantes"))
        assertEquals(GameState.CURRENT_VERSION, s.version)
    }

    @Test
    fun `texto corrupto no rompe nada`() {
        assertNull(SaveCodec.decode("no es json"))
    }

    @Test
    fun `sanea valores imposibles`() {
        val s = SaveCodec.decode("""{"money":NaN,"zone":9}""")!!
        assertEquals(0.0, s.money, 0.0)
        assertEquals(3, s.zone)
    }
}
