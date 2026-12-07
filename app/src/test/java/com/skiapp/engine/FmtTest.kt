package com.skiapp.engine

import org.junit.Assert.assertEquals
import org.junit.Test

class FmtTest {
    @Test
    fun `numeros pequenos`() {
        assertEquals("0", Fmt.compact(0.0))
        assertEquals("0,17", Fmt.compact(0.1666))
        assertEquals("5", Fmt.compact(5.0))
        assertEquals("5,5", Fmt.compact(5.5))
        assertEquals("12,5", Fmt.compact(12.5))
        assertEquals("100", Fmt.compact(99.97))
        assertEquals("999", Fmt.compact(999.4))
    }

    @Test
    fun `sufijos`() {
        assertEquals("1,0 K", Fmt.compact(999.96))
        assertEquals("1,2 K", Fmt.compact(1_234.0))
        assertEquals("12,3 K", Fmt.compact(12_345.0))
        assertEquals("123 K", Fmt.compact(123_456.0))
        assertEquals("1,0 M", Fmt.compact(999_950.0))
        assertEquals("3,4 M", Fmt.compact(3.4e6))
        assertEquals("5,6 B", Fmt.compact(5.6e9))
        assertEquals("7,8 T", Fmt.compact(7.8e12))
        assertEquals("1,0 Qa", Fmt.compact(1e15))
    }

    @Test
    fun `extremos`() {
        assertEquals("-1,5 K", Fmt.compact(-1_500.0))
        assertEquals("1,23e40", Fmt.compact(1.234e40))
        assertEquals("∞", Fmt.compact(Double.POSITIVE_INFINITY))
        assertEquals("—", Fmt.compact(Double.NaN))
    }

    @Test
    fun `cantidades redondas`() {
        assertEquals("1", Fmt.whole(1.0))
        assertEquals("500", Fmt.whole(500.0))
        assertEquals("1.000", Fmt.whole(1_000.0))
        assertEquals("20.000", Fmt.whole(20_000.0))
        assertEquals("500.000", Fmt.whole(500_000.0))
        assertEquals("1 M", Fmt.whole(1e6))
        assertEquals("20 M", Fmt.whole(2e7))
        assertEquals("1,5 M", Fmt.whole(1.5e6))
        assertEquals("5 B", Fmt.whole(5e9))
    }

    @Test
    fun `cifras exactas y multiplicadores de los pop-ups del HUD`() {
        assertEquals("0", Fmt.exact(0.0))
        assertEquals("15,37", Fmt.exact(15.3749))
        assertEquals("12,5", Fmt.exact(12.5))
        assertEquals("5", Fmt.exact(5.0))
        assertEquals("100", Fmt.exact(99.999))
        assertEquals("375", Fmt.exact(374.62))
        assertEquals("104.321", Fmt.exact(104_321.4))
        assertEquals("725.031.234.567.890", Fmt.exact(725_031_234_567_890.0))
        assertEquals("-1.200", Fmt.exact(-1_200.0))
        // Desde mil billones un Double ya no guarda todas las cifras: forma compacta.
        assertEquals("1,2 Qa", Fmt.exact(1.2e15))
        assertEquals("×1,38", Fmt.factor(1.375))
        assertEquals("×3", Fmt.factor(3.0))
        assertEquals("×0,5", Fmt.factor(0.5))
        assertEquals("×1,1", Fmt.factor(1.1))
    }

    @Test
    fun `lo que sube la capacidad de la estacion, en la ficha`() {
        assertEquals("+0 %", Fmt.gain(0.0))
        assertEquals("+0 %", Fmt.gain(1e-12))
        assertEquals("+<0,1 %", Fmt.gain(0.0004))
        assertEquals("+0,4 %", Fmt.gain(0.004))
        assertEquals("+7,5 %", Fmt.gain(0.075))
        assertEquals("+7 %", Fmt.gain(0.07))
        assertEquals("+16 %", Fmt.gain(0.16))
        assertEquals("+20 %", Fmt.gain(0.2))
        assertEquals("+1.500 %", Fmt.gain(15.0))
    }

    @Test
    fun `unidades y duraciones`() {
        assertEquals("1,2 K €", Fmt.money(1_200.0))
        assertEquals("82 %", Fmt.percent(0.82))
        assertEquals("2 h 13 min", Fmt.duration(2 * 3600 + 13 * 60 + 5.0))
        assertEquals("45 min", Fmt.duration(45 * 60.0))
        assertEquals("4 h", Fmt.duration(4 * 3600.0))
        assertEquals("30 s", Fmt.duration(30.0))
        // Cuenta atrás del Turbo: h:mm, con el minuto empezado contado entero.
        assertEquals("4:00", Fmt.clock(4 * 3600.0))
        assertEquals("3:59", Fmt.clock(4 * 3600.0 - 61.0))
        assertEquals("0:01", Fmt.clock(0.4))
        assertEquals("0:00", Fmt.clock(0.0))
        assertEquals("0:00", Fmt.clock(Double.NaN))
    }
}
