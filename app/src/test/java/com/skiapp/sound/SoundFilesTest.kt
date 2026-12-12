package com.skiapp.sound

import com.skiapp.R
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Los archivos de sonido de `res/raw`: que estén todos y con su nombre, que cada efecto dure lo
 * que el juego espera y que quepan en el tope de tamaño. La duración sale de las cabeceras Ogg,
 * sin descodificar nada. La sonoridad y el empalme del bucle se miden con ffmpeg, en los scripts
 * que los generan (`tools/sound/music.py --check` y el informe de `effects.py`).
 */
class SoundFilesTest {
    private val raw = File("src/main/res/raw")

    private fun file(sfx: Sfx) = File(raw, "sfx_${sfx.name.lowercase()}.ogg")

    @Test
    fun `cada efecto tiene su archivo, con su nombre`() {
        for (sfx in Sfx.entries) {
            val name = file(sfx).nameWithoutExtension
            assertTrue("falta ${file(sfx)}", file(sfx).isFile)
            assertEquals("$sfx va a $name", R.raw::class.java.getField(name).getInt(null), SoundFiles.effect(sfx))
        }
        assertTrue(File(raw, "music_loop.ogg").isFile)
        // Y nada más: un archivo de sobra solo ocuparía sitio.
        val used = Sfx.entries.map { file(it).name } + "music_loop.ogg"
        assertEquals(used.sorted(), raw.list()!!.sorted())
    }

    @Test
    fun `los efectos son mono y cortos, y los grandes acaban antes de que vuelva la musica`() {
        for (sfx in Sfx.entries) {
            val ogg = Ogg.read(file(sfx))
            assertEquals("$sfx en mono", 1, ogg.channels)
            assertEquals(44_100, ogg.rate)
            if (sfx.duckMillis > 0) {
                // La música baja mientras suena lo fuerte y ha vuelto del todo cuando acaba la cola.
                assertTrue("$sfx dura ${ogg.millis} ms", ogg.millis >= sfx.duckMillis)
                assertTrue("$sfx dura ${ogg.millis} ms", ogg.millis <= sfx.duckMillis + MusicLevel.DUCK_RELEASE)
            } else {
                assertTrue("$sfx dura ${ogg.millis} ms", ogg.millis <= 2_000)
            }
        }
        // La Taquilla, lo que más suena: acaba antes de lo que el tope cuenta como «a la vez».
        for (tap in Sfx.TAPS) assertTrue(Ogg.read(file(tap)).millis <= Sound.TAP_MILLIS)
    }

    @Test
    fun `la musica es un bucle estereo de 40 compases a 118 ppm`() {
        val ogg = Ogg.read(File(raw, "music_loop.ogg"))
        assertEquals(2, ogg.channels)
        assertEquals(44_100, ogg.rate)
        // 40 compases de 4 pulsos: 160 × 60 / 118 s, a la muestra (el bucle no puede ni sobrar
        // ni faltar: el final empalma con el principio).
        assertEquals(Math.round(160 * 60.0 / 118 * 44_100), ogg.samples)
    }

    @Test
    fun `todo el sonido cabe en el tope de 1,5 MB`() {
        val bytes = raw.listFiles()!!.sumOf { it.length() }
        assertTrue("$bytes bytes", bytes <= 1_500_000)
        // La música es casi todo: los efectos, unos 230 KB.
        val effects = Sfx.entries.sumOf { file(it).length() }
        assertTrue("$effects bytes", effects <= 300_000)
    }

    /** Lo que dicen las cabeceras de un Ogg Vorbis: canales, frecuencia y muestras. */
    private class Ogg(val channels: Int, val rate: Int, val samples: Long) {
        val millis: Long get() = samples * 1_000 / rate

        companion object {
            fun read(file: File): Ogg {
                val bytes = file.readBytes()
                val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
                check(String(bytes, 0, 4, Charsets.US_ASCII) == "OggS") { "$file no es Ogg" }
                // La primera página lleva la cabecera de identificación de Vorbis.
                val segments = bytes[26].toInt() and 0xff
                val packet = 27 + segments
                check(bytes[packet].toInt() == 1 && String(bytes, packet + 1, 6, Charsets.US_ASCII) == "vorbis")
                val channels = bytes[packet + 11].toInt() and 0xff
                val rate = buf.getInt(packet + 12)
                // La posición de la última página es el número de muestras.
                val last = lastPage(bytes)
                return Ogg(channels, rate, buf.getLong(last + 6))
            }

            /** La página que cierra el flujo: «OggS», versión 0 y la marca de final. */
            private fun lastPage(bytes: ByteArray): Int {
                for (i in bytes.size - 27 downTo 0) {
                    val oggs = String(bytes, i, 4, Charsets.US_ASCII) == "OggS"
                    if (oggs && bytes[i + 4].toInt() == 0 && bytes[i + 5].toInt() and 0x04 != 0) return i
                }
                error("sin la página final")
            }
        }
    }
}
