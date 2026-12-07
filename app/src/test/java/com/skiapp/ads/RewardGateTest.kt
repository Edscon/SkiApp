package com.skiapp.ads

import org.junit.Assert.assertEquals
import org.junit.Test

/** El premio de un anuncio llega solo con la confirmación del SDK, y una sola vez. */
class RewardGateTest {

    @Test
    fun `sin confirmacion no hay premio`() {
        var rewards = 0
        RewardGate { rewards++ }
        // El anuncio se ha cerrado antes de tiempo, o ha fallado: nadie llama a earned().
        assertEquals(0, rewards)
    }

    @Test
    fun `con confirmacion llega una sola vez`() {
        var rewards = 0
        val gate = RewardGate { rewards++ }
        gate.earned()
        gate.earned()
        assertEquals(1, rewards)
    }

    @Test
    fun `el anuncio falso solo premia si se ve entero`() {
        val ads = FakeAdService(completes = false)
        var rewards = 0
        ads.watch { rewards++ }
        assertEquals(0, rewards)
        ads.completes = true
        ads.watch { rewards++ }
        assertEquals(1, rewards)
        assertEquals(2, ads.shown)
    }
}
