package com.skiapp.data

import android.content.Context
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import com.skiapp.engine.GameState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.io.IOException
import java.util.concurrent.atomic.AtomicLong

/** Lo que hay guardado al abrir la app. */
sealed interface LoadResult {
    /** No hay ninguna partida: se empieza una nueva. */
    data object Empty : LoadResult

    data class Saved(val state: GameState) : LoadResult

    /**
     * Había una partida, pero no se ha podido leer. Antes de empezar una nueva se ha guardado una
     * copia aparte: el texto en [SaveRepository.BAD_KEY] o, si el archivo entero estaba dañado, el
     * archivo en `.bad`.
     */
    data object Unreadable : LoadResult
}

/** Dónde vive la partida guardada. El ViewModel solo conoce esta interfaz (los tests usan memoria). */
interface SaveStore {
    /** La partida guardada. Si no se puede leer, guarda una copia aparte y devuelve [LoadResult.Unreadable]. */
    suspend fun load(): LoadResult

    /** Guarda sin esperar. La escritura no depende de la pantalla: termina aunque esta se cierre. */
    fun persist(state: GameState)

    /**
     * Guarda y espera a que esté escrito. Devuelve false si no se ha podido (disco lleno…). Las
     * compras lo usan: un pack solo se consume en Play con la partida que lo tiene ya guardada.
     */
    suspend fun persistNow(state: GameState): Boolean {
        persist(state)
        return true
    }
}

/**
 * Guardado en DataStore (Preferences), en [file]: la partida entera como JSON versionado
 * ([SaveCodec]) bajo una sola clave. Las escrituras pasan por un StateFlow: si llegan varias
 * seguidas solo se escribe la última, y nunca en desorden.
 *
 * Nunca se pierde una partida sin dejar copia: si el texto no se puede leer, se copia a [BAD_KEY]
 * (la partida nueva se guarda en [KEY] y no la pisa); si el archivo entero está dañado o no se puede
 * leer, se copia a `<archivo>.bad` antes de empezar de cero. [log] lo apunta (en los tests, sin Android).
 */
class SaveRepository(
    private val file: File,
    scope: CoroutineScope,
    private val log: (String, Throwable) -> Unit = { message, e -> Log.w(TAG, message, e) },
) : SaveStore {

    /** El archivo no se ha podido leer y se ha copiado aparte: lo dice la próxima carga. */
    @Volatile private var fileLost = false

    internal val dataStore: DataStore<Preferences> = PreferenceDataStoreFactory.create(
        corruptionHandler = ReplaceFileCorruptionHandler { e ->
            backupFile("El archivo de la partida está dañado", e)
            emptyPreferences()
        },
        scope = scope,
        produceFile = { file },
    )

    /** Una partida por guardar con su número de orden: nunca se escribe una más vieja encima de otra más nueva. */
    private class Pending(val seq: Long, val state: GameState)

    private val pending = MutableStateFlow<Pending?>(null)
    private val seq = AtomicLong()
    private val writing = Mutex()
    private var written = 0L

    init {
        scope.launch {
            pending.filterNotNull().collect {
                try {
                    write(it)
                } catch (e: IOException) {
                    // Disco lleno o similar: se reintenta con el siguiente guardado.
                }
            }
        }
    }

    /** Escribe [p] salvo que ya haya escrita una más nueva. */
    private suspend fun write(p: Pending) = writing.withLock {
        if (p.seq <= written) return@withLock
        save(p.state)
        written = p.seq
    }

    override suspend fun load(): LoadResult {
        val prefs = dataStore.data.catch { e ->
            if (e !is IOException) throw e
            // Sin poder leerlo, la partida nueva acabaría pisándolo: antes, una copia.
            backupFile("No se ha podido leer el archivo de la partida", e)
            emit(emptyPreferences())
        }.first()
        // Si el archivo se ha vaciado al leerlo, la partida se ha perdido (y está en la copia). Si
        // se dañó con la app abierta, la siguiente escritura ya ha vuelto a guardar la partida.
        val lost = fileLost
        fileLost = false
        val text = prefs[KEY] ?: return if (lost) LoadResult.Unreadable else LoadResult.Empty
        return SaveCodec.tryDecode(text).fold(
            onSuccess = { LoadResult.Saved(it) },
            onFailure = { e ->
                log("No se ha podido leer la partida guardada: copia en ${BAD_KEY.name} y partida nueva", e)
                try {
                    dataStore.edit { it[BAD_KEY] = text }
                } catch (io: IOException) {
                    log("No se ha podido guardar la copia de la partida", io)
                }
                LoadResult.Unreadable
            },
        )
    }

    override fun persist(state: GameState) {
        pending.value = Pending(seq.incrementAndGet(), state)
    }

    override suspend fun persistNow(state: GameState): Boolean {
        val p = Pending(seq.incrementAndGet(), state)
        pending.value = p
        return try {
            write(p)
            true
        } catch (e: IOException) {
            log("No se ha podido guardar la partida", e)
            false
        }
    }

    /** Escritura inmediata (la usan los tests). */
    suspend fun save(state: GameState) {
        val text = SaveCodec.encode(state)
        dataStore.edit { it[KEY] = text }
    }

    /** Copia el archivo tal cual a `.bad` (la última copia gana) y lo apunta para la próxima carga. */
    private fun backupFile(why: String, e: Throwable) {
        val bad = File(file.path + BAD_SUFFIX)
        try {
            if (file.exists()) file.copyTo(bad, overwrite = true)
        } catch (io: IOException) {
            log("No se ha podido copiar ${file.name} a ${bad.name}", io)
        }
        log("$why: copia en ${bad.name} y partida nueva", e)
        fileLost = true
    }

    companion object {
        private const val TAG = "SkiApp"
        /** El archivo es `datastore/skiapp.preferences_pb`: lo único que va en la copia de seguridad de Android. */
        internal const val NAME = "skiapp"
        internal const val BAD_SUFFIX = ".bad"
        internal val KEY = stringPreferencesKey("save_json")
        /** Copia de una partida que no se ha podido leer. La partida nueva no la pisa. */
        internal val BAD_KEY = stringPreferencesKey("save_json_bad")

        @Volatile private var instance: SaveRepository? = null

        /**
         * Un único repositorio por proceso (DataStore no admite dos instancias sobre el mismo archivo):
         * `datastore/skiapp.preferences_pb`.
         */
        fun get(context: Context): SaveRepository = instance ?: synchronized(this) {
            instance ?: SaveRepository(
                context.applicationContext.preferencesDataStoreFile(NAME),
                CoroutineScope(SupervisorJob() + Dispatchers.IO),
            ).also { instance = it }
        }
    }
}
