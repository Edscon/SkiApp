package com.skiapp.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import com.skiapp.engine.GameEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** El guardado real (DataStore en un archivo temporal), sin Android. */
class SaveRepositoryTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun withRepo(block: suspend (SaveRepository, DataStore<Preferences>) -> Unit) = runBlocking {
        val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        try {
            val store = PreferenceDataStoreFactory.create(scope = scope) { File(tmp.root, "save.preferences_pb") }
            block(SaveRepository(store, scope), store)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `guarda y carga exactamente la misma partida`() = withRepo { repo, _ ->
        assertNull(repo.load())
        val s = GameEngine.newGame(123L).copy(
            money = 42.5, totalEarned = 1_234.5, zone = 2, taps = 77, reputation = 3.25,
            generators = mapOf("taquillero" to 3), lifts = mapOf("debutantes" to 2, "prado" to 1),
            upgrades = setOf("tpv"), revealed = setOf("gen:taquillero", "tab:lifts"), vibration = false,
        )
        repo.save(s)
        assertEquals(s, repo.load())
    }

    @Test
    fun `los guardados en segundo plano acaban escribiendo el ultimo`() = withRepo { repo, _ ->
        val s = GameEngine.newGame(1L)
        for (i in 1..20) repo.persist(s.copy(money = i.toDouble()))
        withTimeout(5_000) {
            while (repo.load()?.money != 20.0) delay(10)
        }
    }

    @Test
    fun `un guardado ilegible se ignora`() = withRepo { repo, store ->
        store.edit { it[SaveRepository.KEY] = "{esto no es una partida" }
        assertNull(repo.load())
    }
}
