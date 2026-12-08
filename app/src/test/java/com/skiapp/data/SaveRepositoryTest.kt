package com.skiapp.data

import androidx.datastore.preferences.core.edit
import com.skiapp.engine.GameEngine
import com.skiapp.engine.Purchases
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** El guardado real (DataStore en un archivo temporal), sin Android. */
class SaveRepositoryTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private val file get() = File(tmp.root, "skiapp.preferences_pb")

    /** Lo que el repositorio apunta en el registro (en la app, `Log.w`). */
    private val logged = ArrayList<String>()

    private fun withRepo(block: suspend (SaveRepository) -> Unit) = runBlocking {
        val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        try {
            block(SaveRepository(file, scope) { message, _ -> logged += message })
        } finally {
            // Hasta que no se cierra del todo, DataStore no deja abrir otro sobre el mismo archivo.
            scope.coroutineContext[Job]!!.cancelAndJoin()
        }
    }

    @Test
    fun `guarda y carga exactamente la misma partida`() = withRepo { repo ->
        assertEquals(LoadResult.Empty, repo.load())
        val s = GameEngine.newGame(123L).copy(
            money = 42.5, totalEarned = 1_234.5, zone = 2, taps = 77, reputation = 3.25,
            generators = mapOf("taquillero" to 3), lifts = mapOf("debutantes" to 2, "prado" to 1),
            upgrades = setOf("tpv"), revealed = setOf("gen:taquillero", "tab:lifts"), vibration = false,
        )
        repo.save(s)
        assertEquals(LoadResult.Saved(s), repo.load())
        assertTrue("sin nada que apuntar: $logged", logged.isEmpty())
    }

    @Test
    fun `los guardados en segundo plano acaban escribiendo el ultimo`() = withRepo { repo ->
        val s = GameEngine.newGame(1L)
        for (i in 1..20) repo.persist(s.copy(money = i.toDouble()))
        withTimeout(5_000) {
            while ((repo.load() as? LoadResult.Saved)?.state?.money != 20.0) delay(10)
        }
    }

    @Test
    fun `guardar ya espera a que este escrito y nada mas viejo lo pisa despues`() = withRepo { repo ->
        val s = GameEngine.newGame(1L)
        // Muchos guardados en segundo plano y, en medio, uno que hay que esperar (el de una compra).
        for (i in 1..50) repo.persist(s.copy(money = i.toDouble()))
        val bought = s.copy(money = 1_000.0, purchases = Purchases(crystalsBought = 80, tokens = setOf("t")))
        assertTrue(repo.persistNow(bought))
        assertEquals(LoadResult.Saved(bought), repo.load())
        // Los de antes que aún estuvieran en cola ya no se escriben encima.
        delay(200)
        assertEquals(LoadResult.Saved(bought), repo.load())
        // Y lo que se guarde después sí.
        repo.persist(bought.copy(money = 2_000.0))
        withTimeout(5_000) {
            while ((repo.load() as? LoadResult.Saved)?.state?.money != 2_000.0) delay(10)
        }
    }

    @Test
    fun `una partida ilegible se copia aparte, se avisa y la partida nueva no pisa la copia`() = withRepo { repo ->
        val bad = "{esto no es una partida"
        repo.dataStore.edit { it[SaveRepository.KEY] = bad }

        assertEquals(LoadResult.Unreadable, repo.load())
        assertEquals(bad, repo.dataStore.data.first()[SaveRepository.BAD_KEY])
        assertEquals(1, logged.size)

        // La partida nueva se guarda en su sitio y la copia sigue ahí.
        val fresh = GameEngine.newGame(5L)
        repo.save(fresh)
        assertEquals(LoadResult.Saved(fresh), repo.load())
        assertEquals(bad, repo.dataStore.data.first()[SaveRepository.BAD_KEY])
    }

    @Test
    fun `un archivo danado se copia a bad antes de vaciarlo`() {
        // Un protobuf cortado: el campo 1 dice que trae 127 bytes y no trae ninguno.
        val broken = byteArrayOf(0x0A, 0x7F, 0x01, 0x02)
        file.writeBytes(broken)
        val copy = File(file.path + SaveRepository.BAD_SUFFIX)
        val fresh = GameEngine.newGame(7L)
        withRepo { repo ->
            assertEquals(LoadResult.Unreadable, repo.load())
            assertArrayEquals(broken, copy.readBytes())
            assertTrue(logged.single(), logged.single().contains(copy.name))

            // Se juega con una partida nueva, que se guarda bien. La copia no se toca y no se vuelve a avisar.
            repo.save(fresh)
            assertEquals(LoadResult.Saved(fresh), repo.load())
            assertArrayEquals(broken, copy.readBytes())
        }
        // Al volver a abrir la app, la partida nueva se carga sin aviso.
        withRepo { repo -> assertEquals(LoadResult.Saved(fresh), repo.load()) }
    }
}
