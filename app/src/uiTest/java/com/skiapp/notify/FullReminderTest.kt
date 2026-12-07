package com.skiapp.notify

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.app.NotificationManager
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.skiapp.R
import com.skiapp.engine.GameEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * El aviso «Tu estación está a tope»: la alarma al salir, que se cancela al volver, y el aviso que
 * saca (solo con permiso). Solo con `./gradlew test -PuiTests`.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class FullReminderTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val alarms = shadowOf(app.getSystemService(AlarmManager::class.java))
    private val notifications = shadowOf(app.getSystemService(NotificationManager::class.java))

    private val now = 1_000_000_000_000L
    private val playing = GameEngine.newGame(now).copy(generators = mapOf("taquillero" to 3))

    private fun grant() = shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

    @Test
    fun `al salir se programa para cuando se llene el tope`() {
        FullReminder.schedule(app, playing, now)
        val alarm = alarms.peekNextScheduledAlarm()!!
        assertEquals(GameEngine.offlineFullAt(playing, now), alarm.triggerAtMs)
        assertEquals(AlarmManager.RTC, alarm.type)
    }

    @Test
    fun `con el aviso apagado no se programa nada`() {
        FullReminder.schedule(app, playing.copy(notifyFull = false), now)
        assertNull(alarms.peekNextScheduledAlarm())
    }

    @Test
    fun `al volver se cancela la alarma y se quita el aviso`() {
        grant()
        FullReminder.schedule(app, playing, now)
        FullReminder.show(app)
        FullReminder.cancel(app)
        assertNull(alarms.peekNextScheduledAlarm())
        assertTrue(notifications.allNotifications.isEmpty())
    }

    @Test
    fun `la alarma saca el aviso`() {
        grant()
        FullReceiver().onReceive(app, Intent())
        val n = notifications.allNotifications.single()
        assertEquals(app.getString(R.string.notify_full), shadowOf(n).contentText)
        assertEquals(FullReminder.CHANNEL, n.channelId)
        assertEquals(
            app.getString(R.string.notify_channel),
            app.getSystemService(NotificationManager::class.java).getNotificationChannel(FullReminder.CHANNEL).name,
        )
    }

    @Test
    fun `sin permiso no sale el aviso`() {
        assertTrue(FullReminder.needsPermission(app))
        FullReminder.show(app)
        assertTrue(notifications.allNotifications.isEmpty())
    }
}
