package com.skiapp.ui

import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runners.model.Statement
import org.robolectric.RuntimeEnvironment

/**
 * Tamaño de pantalla de las capturas. Con `-Pscreen=w360dp-h640dp`, los tests que llevan esta regla
 * se dibujan a ese tamaño (se suma a lo que diga su `@Config`, así que la densidad no cambia) y
 * guardan sus capturas en app/screenshots/w360dp-h640dp/. Sin la propiedad, no cambia nada.
 *
 * Tiene que ir antes que la regla de Compose (`@get:Rule(order = 0)`), que es la que abre la
 * actividad: la actividad ya abierta no cambia de tamaño.
 */
class ScreenSizeRule : TestRule {
    override fun apply(base: Statement, description: Description): Statement = object : Statement() {
        override fun evaluate() {
            screen?.let { RuntimeEnvironment.setQualifiers("+$it") }
            base.evaluate()
        }
    }

    companion object {
        /** Los calificadores de `-Pscreen`, o null. */
        val screen: String? = System.getProperty("skiapp.screen")?.takeIf { it.isNotBlank() }
    }
}
