package com.skiapp.engine

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToLong

/**
 * Formato compacto de números en español (coma decimal): 5 · 12,5 · 1,2 K · 3,4 M · 5,6 B · 7,8 T…
 * No depende del Locale del sistema, así el resultado es siempre el mismo.
 */
object Fmt {
    private val SUFFIXES = arrayOf("", "K", "M", "B", "T", "Qa", "Qi", "Sx", "Sp", "Oc", "No", "Dc")

    fun compact(value: Double): String {
        if (value.isNaN()) return "—"
        if (value.isInfinite()) return if (value > 0) "∞" else "-∞"
        val sign = if (value < 0) "-" else ""
        val v = abs(value)
        if (v < 1000.0) {
            val small = when {
                v < 1.0 -> trimmed(v, 2)
                v < 10.0 -> trimmed(v, 1)
                v < 100.0 -> trimmed(v, 1)
                else -> fixed(v, 0)
            }
            // 999,96 se redondea a "1000": pasa a la notación con sufijo.
            if (small != "1000") return sign + small
        }
        var tier = floor(log10(maxOf(v, 1000.0)) / 3.0).toInt().coerceAtLeast(1)
        var mantissa = v / 1000.0.pow(tier)
        // Redondeo que salta de 999,96 K a "1000 K": súbelo a 1,0 M.
        if (roundedFor(mantissa) >= 1000.0) {
            tier++
            mantissa /= 1000.0
        }
        if (tier >= SUFFIXES.size) return sign + scientific(v)
        val decimals = if (mantissa < 100.0) 1 else 0
        return sign + fixed(mantissa, decimals) + " " + SUFFIXES[tier]
    }

    fun money(value: Double): String = compact(value) + " €"

    /**
     * Cantidades redondas (la escala de los puntos): 1 · 1.000 · 20.000 · 500.000 · 1 M · 1,5 M.
     * Por debajo del millón se escriben enteras con punto de millares; después, compactas y sin «,0».
     */
    fun whole(value: Double): String {
        if (value.isNaN() || value.isInfinite()) return compact(value)
        val v = abs(value)
        if (v >= 1e6) return compact(value).replace(",0 ", " ")
        return (if (value < 0) "-" else "") + grouped(v.roundToLong())
    }

    /**
     * La cifra entera, sin abreviar (los pop-ups del HUD): 15,37 · 104.321 · 725.031.234.567.890.
     * Por debajo de 100 lleva hasta dos decimales. Desde mil billones (1e15), donde un Double ya no
     * guarda todas las cifras, vuelve a la forma compacta.
     */
    fun exact(value: Double): String {
        if (value.isNaN() || value.isInfinite()) return compact(value)
        val v = abs(value)
        if (v >= 1e15) return compact(value)
        val digits = if (v < 100.0) trimmed(v, 2) else grouped(v.roundToLong())
        return (if (value < 0 && digits != "0") "-" else "") + digits
    }

    /** Un multiplicador, con hasta dos decimales: ×1,38 · ×3 · ×0,5. */
    fun factor(value: Double): String = "×" + trimmed(value, 2)

    /**
     * Lo que sube algo, en tanto por ciento (la capacidad de la estación, en la ficha): +16 % · +1.500 % ·
     * +7,5 % · +0,4 % · +0 %. Por debajo del 10 % lleva un decimal, y lo que no llega al 0,1 % es
     * «+<0,1 %»: así una subida pequeña no parece nada.
     */
    fun gain(fraction: Double): String = when {
        fraction.isNaN() || fraction <= Preview.MIN_GAIN -> "+0 %"
        fraction < 0.001 -> "+<0,1 %"
        fraction < 0.1 -> "+" + trimmed(fraction * 100.0, 1) + " %"
        else -> "+" + whole(fraction * 100.0) + " %"
    }

    fun perSecond(value: Double): String = compact(value) + " €/s"

    fun skiersPerMin(value: Double): String = compact(value) + " esq/min"

    fun percent(fraction: Double): String = fixed(fraction * 100.0, 0) + " %"

    /** 1,5 (una cifra decimal, para la reputación). */
    fun oneDecimal(value: Double): String = fixed(value, 1)

    /** Cuenta atrás compacta para el HUD (h:mm): "3:59", "0:07". El minuto se redondea hacia arriba. */
    fun clock(seconds: Double): String {
        val minutes = if (seconds > 0.0) ceil(seconds / 60.0).toLong() else 0L
        return "${minutes / 60}:${(minutes % 60).toString().padStart(2, '0')}"
    }

    /** "2 h 13 min", "45 min", "30 s". */
    fun duration(seconds: Double): String {
        val total = seconds.roundToLong().coerceAtLeast(0)
        val h = total / 3600
        val m = (total % 3600) / 60
        val s = total % 60
        return when {
            h > 0 && m > 0 -> "$h h $m min"
            h > 0 -> "$h h"
            m > 0 -> "$m min"
            else -> "$s s"
        }
    }

    private fun roundedFor(mantissa: Double): Double {
        val decimals = if (mantissa < 100.0) 1 else 0
        val f = 10.0.pow(decimals)
        return (mantissa * f).roundToLong() / f
    }

    private fun scientific(v: Double): String {
        val exp = floor(log10(v)).toInt()
        val m = v / 10.0.pow(exp)
        return fixed(m, 2) + "e" + exp
    }

    /** Número con [decimals] decimales exactos y coma decimal. */
    fun fixed(v: Double, decimals: Int): String {
        if (decimals <= 0) return v.roundToLong().toString()
        val factor = 10.0.pow(decimals).toLong()
        val r = (v * factor).roundToLong()
        val intPart = r / factor
        val frac = (r % factor).toString().padStart(decimals, '0')
        return "$intPart,$frac"
    }

    /** 1234567 → "1.234.567". */
    private fun grouped(n: Long): String {
        val digits = n.toString()
        val sb = StringBuilder()
        for ((i, c) in digits.withIndex()) {
            if (i > 0 && (digits.length - i) % 3 == 0) sb.append('.')
            sb.append(c)
        }
        return sb.toString()
    }

    /** Como [fixed] pero sin ceros decimales sobrantes: 5,0 → 5; 2,50 → 2,5. */
    private fun trimmed(v: Double, decimals: Int): String {
        val s = fixed(v, decimals)
        if (!s.contains(',')) return s
        return s.trimEnd('0').trimEnd(',')
    }
}
