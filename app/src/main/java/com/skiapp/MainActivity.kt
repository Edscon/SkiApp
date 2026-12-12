package com.skiapp

import android.graphics.Color
import android.media.AudioManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.lifecycleScope
import com.skiapp.notify.FullReminder
import com.skiapp.sound.AndroidAudio
import com.skiapp.sound.Sound
import com.skiapp.ui.GameRoute
import com.skiapp.ui.GameViewModel
import com.skiapp.ui.theme.SkiTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val vm: GameViewModel by viewModels { GameViewModel.Factory }

    /** El sonido de esta pantalla: se crea con ella y se suelta al cerrarla. */
    private lateinit var sound: Sound

    override fun onCreate(savedInstanceState: Bundle?) {
        // Fondo siempre claro: iconos oscuros en las barras del sistema.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        val app = application as SkiApp
        // Las teclas de volumen mueven el volumen multimedia, el de la música y los efectos.
        volumeControlStream = AudioManager.STREAM_MUSIC
        sound = Sound(AndroidAudio(this))
        // Mientras sale un anuncio, ni música ni efectos (su volumen no se toca).
        lifecycleScope.launch { app.ads.showing.collect { sound.ad(it) } }
        setContent { SkiTheme { GameRoute(vm, app.ads, app.store, sound) } }
    }

    override fun onStart() {
        super.onStart()
        FullReminder.cancel(this)
        vm.onStart()
        sound.foreground(true)
    }

    override fun onStop() {
        // En segundo plano no suena nada: la música se pausa con un fundido y los efectos se paran.
        sound.foreground(false)
        vm.onStop()
        // El aviso de estación a tope, para cuando se llene el tope offline.
        FullReminder.schedule(this, vm.state.value, System.currentTimeMillis())
        super.onStop()
    }

    override fun onDestroy() {
        sound.release()
        super.onDestroy()
    }
}
