package com.skiapp.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.skiapp.engine.GameState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.IOException

/** Dónde vive la partida guardada. El ViewModel solo conoce esta interfaz (los tests usan memoria). */
interface SaveStore {
    /** La partida guardada, o null si no hay ninguna válida. */
    suspend fun load(): GameState?

    /** Guarda sin esperar. La escritura no depende de la pantalla: termina aunque esta se cierre. */
    fun persist(state: GameState)
}

/**
 * Guardado en DataStore (Preferences): la partida entera como JSON versionado ([SaveCodec]) bajo una
 * sola clave. Las escrituras pasan por un StateFlow: si llegan varias seguidas solo se escribe la
 * última, y nunca en desorden.
 */
class SaveRepository(private val dataStore: DataStore<Preferences>, scope: CoroutineScope) : SaveStore {

    private val pending = MutableStateFlow<GameState?>(null)

    init {
        scope.launch {
            pending.filterNotNull().collect {
                try {
                    save(it)
                } catch (e: IOException) {
                    // Disco lleno o similar: se reintenta con el siguiente guardado.
                }
            }
        }
    }

    override suspend fun load(): GameState? {
        val prefs = dataStore.data.catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }.first()
        return prefs[KEY]?.let(SaveCodec::decode)
    }

    override fun persist(state: GameState) {
        pending.value = state
    }

    /** Escritura inmediata (la usan los tests). */
    suspend fun save(state: GameState) {
        val text = SaveCodec.encode(state)
        dataStore.edit { it[KEY] = text }
    }

    companion object {
        internal val KEY = stringPreferencesKey("save_json")

        @Volatile private var instance: SaveRepository? = null

        /** Un único repositorio por proceso (DataStore no admite dos instancias sobre el mismo archivo). */
        fun get(context: Context): SaveRepository = instance ?: synchronized(this) {
            instance ?: SaveRepository(
                context.applicationContext.saveDataStore,
                CoroutineScope(SupervisorJob() + Dispatchers.IO),
            ).also { instance = it }
        }
    }
}

/** Si el archivo se corrompe, se empieza de cero en lugar de cerrar la app. */
private val Context.saveDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "skiapp",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)
