package com.skiapp.engine

import com.skiapp.data.SaveCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Los dos mensajes de ayuda: el de inicio y el de la Cumbre, uno por partida. */
class TipsTest {
    /** La Cumbre recién abierta en la primera temporada. */
    private val summit = GameEngine.newGame().copy(zone = 3, totalEarned = 3e10)

    @Test
    fun `el mensaje de inicio sale en cada partida nueva y no vuelve al cerrarlo`() {
        val fresh = GameEngine.newGame(123L)
        assertTrue(GameEngine.showsIntro(fresh))
        assertFalse(GameEngine.showsIntro(fresh.copy(introSeen = true)))
        // Reiniciar es empezar otra partida: vuelve a salir.
        val reset = GameEngine.reset(fresh.copy(introSeen = true, money = 5e3), 456L)
        assertTrue(GameEngine.showsIntro(reset))
    }

    @Test
    fun `cerrar la temporada no es empezar partida`() {
        val closed = GameEngine.closeSeason(summit.copy(introSeen = true, summitTipSeen = true), 0L)!!
        assertFalse(GameEngine.showsIntro(closed))
        assertFalse(GameEngine.showsSummitTip(closed))
    }

    @Test
    fun `el mensaje de la Cumbre sale la primera vez que se puede cerrar la temporada`() {
        assertFalse(GameEngine.showsSummitTip(GameEngine.newGame()))
        assertFalse(GameEngine.showsSummitTip(summit.copy(zone = 2)))
        assertTrue(GameEngine.showsSummitTip(summit))
        // Una sola vez por partida.
        assertFalse(GameEngine.showsSummitTip(summit.copy(summitTipSeen = true)))
        // Y no si ya se ha cerrado alguna temporada.
        assertFalse(GameEngine.showsSummitTip(summit.copy(progress = summit.progress.copy(seasons = 1))))
    }

    @Test
    fun `una partida guardada antes de los mensajes no los enseña`() {
        // Una partida a medias, guardada sin los campos nuevos: ni inicio ni Cumbre.
        val old = SaveCodec.decode("""{"version":2,"money":64000.0,"zone":3,"generators":{"taquillero":20}}""")!!
        assertFalse(GameEngine.showsIntro(old))
        assertFalse(GameEngine.showsSummitTip(old))
        // Una partida nueva guarda que aún no los ha visto.
        val fresh = SaveCodec.decode(SaveCodec.encode(GameEngine.newGame()))!!
        assertTrue(GameEngine.showsIntro(fresh))
        assertEquals(false, fresh.summitTipSeen)
    }
}
