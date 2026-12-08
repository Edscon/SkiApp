package com.skiapp

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.skiapp.notify.FullReminder
import com.skiapp.ui.GameRoute
import com.skiapp.ui.GameViewModel
import com.skiapp.ui.theme.SkiTheme

class MainActivity : ComponentActivity() {

    private val vm: GameViewModel by viewModels { GameViewModel.Factory }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Fondo siempre claro: iconos oscuros en las barras del sistema.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        val app = application as SkiApp
        setContent { SkiTheme { GameRoute(vm, app.ads, app.store) } }
    }

    override fun onStart() {
        super.onStart()
        FullReminder.cancel(this)
        vm.onStart()
    }

    override fun onStop() {
        vm.onStop()
        // El aviso de estación a tope, para cuando se llene el tope offline.
        FullReminder.schedule(this, vm.state.value, System.currentTimeMillis())
        super.onStop()
    }
}
