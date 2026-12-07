package com.skiapp.notify

import android.Manifest
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.annotation.ChecksSdkIntAtLeast
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.skiapp.MainActivity
import com.skiapp.R
import com.skiapp.engine.GameEngine
import com.skiapp.engine.GameState

/**
 * Aviso local «Tu estación está a tope: vuelve a cobrar». Al pasar a segundo plano se programa una
 * alarma para cuando se llene el tope offline; al volver se cancela, y se quita el aviso si ya había
 * salido. Sin servidor: lo programa el propio móvil.
 */
object FullReminder {
    const val CHANNEL = "estacion_a_tope"
    const val NOTIFICATION_ID = 1

    /** La app pasa a segundo plano: avisa cuando se llene el tope, si toca ([GameEngine.offlineFullAt]). */
    fun schedule(context: Context, s: GameState, nowMs: Long) {
        val at = GameEngine.offlineFullAt(s, nowMs) ?: return
        // Alarma inexacta: puede llegar algo tarde (Android agrupa las alarmas), pero no pide permisos.
        context.getSystemService(AlarmManager::class.java)?.set(AlarmManager.RTC, at, alarm(context))
    }

    /** La app vuelve: ya no hace falta el aviso. */
    fun cancel(context: Context) {
        context.getSystemService(AlarmManager::class.java)?.cancel(alarm(context))
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
    }

    /** Desde Android 13 hay que pedir permiso para avisar; antes, no. */
    @ChecksSdkIntAtLeast(api = Build.VERSION_CODES.TIRAMISU)
    fun needsPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED

    /** Saca el aviso (lo llama la alarma). Sin permiso, nada. */
    fun show(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val manager = NotificationManagerCompat.from(context)
        manager.createNotificationChannel(
            NotificationChannelCompat.Builder(CHANNEL, NotificationManagerCompat.IMPORTANCE_DEFAULT)
                .setName(context.getString(R.string.notify_channel))
                .build(),
        )
        // Como el icono de la app: vuelve a la partida abierta en vez de abrir otra pantalla.
        val launch = Intent(context, MainActivity::class.java)
            .setAction(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val open = PendingIntent.getActivity(
            context,
            0,
            launch,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentText(context.getString(R.string.notify_full))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        manager.notify(NOTIFICATION_ID, notification)
    }

    private fun alarm(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context,
        0,
        Intent(context, FullReceiver::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}

/** Recibe la alarma de [FullReminder] y saca el aviso. */
class FullReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = FullReminder.show(context)
}
