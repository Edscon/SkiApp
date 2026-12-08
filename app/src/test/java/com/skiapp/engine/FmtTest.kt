package com.skiapp.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class FmtTest {
    /** Las cifras llevan espacios que no se parten: aquí se escriben con espacios normales. */
    private fun nb(s: String) = s.replace(" ", Fmt.NB)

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
    fun `sufijos en español, con la escala larga`() {
        assertEquals(nb("1,0 K"), Fmt.compact(999.96))
        assertEquals(nb("1,2 K"), Fmt.compact(1_234.0))
        assertEquals(nb("12,3 K"), Fmt.compact(12_345.0))
        assertEquals(nb("123 K"), Fmt.compact(123_456.0))
        assertEquals(nb("1,0 M"), Fmt.compact(999_950.0))
        assertEquals(nb("3,4 M"), Fmt.compact(3.4e6))
        // Mil millones, billones (10¹²), trillones (10¹⁸), cuatrillones (10²⁴), quintillones (10³⁰).
        assertEquals(nb("5,6 mil M"), Fmt.compact(5.6e9))
        assertEquals(nb("999 mil M"), Fmt.compact(999.4e9))
        assertEquals(nb("7,8 B"), Fmt.compact(7.8e12))
        assertEquals(nb("1,0 mil B"), Fmt.compact(1e15))
        assertEquals(nb("25,0 T"), Fmt.compact(2.5e19))
        assertEquals(nb("1,0 mil T"), Fmt.compact(1e21))
        assertEquals(nb("1,0 Ct"), Fmt.compact(1e24))
        assertEquals(nb("1,0 mil Ct"), Fmt.compact(1e27))
        assertEquals(nb("1,0 Qt"), Fmt.compact(1e30))
        assertEquals(nb("1,0 mil Qt"), Fmt.compact(1e33))
        assertEquals(nb("999 mil Qt"), Fmt.compact(999e33))
        // Después, notación científica.
        assertEquals("1,00e36", Fmt.compact(1e36))
    }

    @Test
    fun `el redondeo pasa al sufijo siguiente`() {
        assertEquals(nb("1,0 mil M"), Fmt.compact(999.96e6))
        assertEquals(nb("1,0 B"), Fmt.compact(999.96e9))
        assertEquals(nb("1,0 T"), Fmt.compact(999.96e15))
        assertEquals("1,00e36", Fmt.compact(999.96e33))
    }

    @Test
    fun `extremos`() {
        assertEquals(nb("-1,5 K"), Fmt.compact(-1_500.0))
        assertEquals(nb("-2,5 mil M"), Fmt.compact(-2.5e9))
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
        assertEquals(nb("1 M"), Fmt.whole(1e6))
        assertEquals(nb("20 M"), Fmt.whole(2e7))
        assertEquals(nb("1,5 M"), Fmt.whole(1.5e6))
        assertEquals(nb("5 mil M"), Fmt.whole(5e9))
        assertEquals(nb("1 B"), Fmt.whole(1e12))
        assertEquals(nb("21 mil B"), Fmt.whole(2.1e16))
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
        assertEquals(nb("1,2 mil B"), Fmt.exact(1.2e15))
        assertEquals("×1,38", Fmt.factor(1.375))
        assertEquals("×3", Fmt.factor(3.0))
        assertEquals("×0,5", Fmt.factor(0.5))
        assertEquals("×1,1", Fmt.factor(1.1))
    }

    @Test
    fun `lo que sube la capacidad de la estacion, en la ficha`() {
        assertEquals(nb("+0 %"), Fmt.gain(0.0))
        assertEquals(nb("+0 %"), Fmt.gain(1e-12))
        assertEquals(nb("+<0,1 %"), Fmt.gain(0.0004))
        assertEquals(nb("+0,4 %"), Fmt.gain(0.004))
        assertEquals(nb("+7,5 %"), Fmt.gain(0.075))
        assertEquals(nb("+7 %"), Fmt.gain(0.07))
        assertEquals(nb("+16 %"), Fmt.gain(0.16))
        assertEquals(nb("+20 %"), Fmt.gain(0.2))
        assertEquals(nb("+1.500 %"), Fmt.gain(15.0))
    }

    @Test
    fun `lo que cambian los ingresos, con su signo`() {
        assertEquals(nb("+0 %"), Fmt.change(0.0))
        assertEquals(nb("+0 %"), Fmt.change(-1e-12))
        assertEquals(nb("+0 %"), Fmt.change(Double.NaN))
        assertEquals(nb("+<0,1 %"), Fmt.change(0.0004))
        assertEquals(nb("+12 %"), Fmt.change(0.12))
        assertEquals(nb("+7,5 %"), Fmt.change(0.075))
        assertEquals(nb("−<0,1 %"), Fmt.change(-0.0004))
        assertEquals(nb("−0,4 %"), Fmt.change(-0.004))
        assertEquals(nb("−7,8 %"), Fmt.change(-0.078))
        assertEquals(nb("−12 %"), Fmt.change(-0.12))
        assertEquals(nb("−100 %"), Fmt.change(-1.0))
    }

    @Test
    fun `unidades y duraciones`() {
        assertEquals(nb("1,2 K €"), Fmt.money(1_200.0))
        assertEquals(nb("82 %"), Fmt.percent(0.82))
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

    @Test
    fun `las cifras no se parten en dos lineas`() {
        val all = listOf(
            Fmt.compact(5.6e9), Fmt.whole(5e9), Fmt.money(98.2e9), Fmt.perSecond(7.9e6),
            Fmt.skiersPerMin(57_500.0), Fmt.gain(0.5), Fmt.change(-0.002), Fmt.percent(0.82),
        )
        for (s in all) assertFalse(s, s.contains(' '))
        // Ni por la barra de «esq/min»: entre «esq/» y «min» va un signo que une sin espacio.
        assertEquals("57,5${Fmt.NB}K${Fmt.NB}esq/${Fmt.WJ}min", Fmt.skiersPerMin(57_500.0))
    }
}
