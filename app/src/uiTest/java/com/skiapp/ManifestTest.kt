package com.skiapp

import android.content.Context
import android.content.pm.ApplicationInfo
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Lo que Android lee del manifiesto. Solo con `./gradlew test -PuiTests`. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ManifestTest {

    /** Android la trata como un juego (p. ej. en el uso de batería y en los modos de juego). */
    @Test
    fun esUnJuego() {
        val info = ApplicationProvider.getApplicationContext<Context>().applicationInfo
        assertEquals(ApplicationInfo.CATEGORY_GAME, info.category)
    }
}
