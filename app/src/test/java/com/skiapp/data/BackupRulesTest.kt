package com.skiapp.data

import org.junit.Assert.assertEquals
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * La copia de seguridad de Android (Auto Backup) solo lleva la partida, tal y como dice la política
 * de privacidad: ni los datos de los SDK de anuncios ni nada más. Lee los XML de `res/xml` y el
 * manifiesto.
 */
class BackupRulesTest {

    /** El archivo de la partida, relativo a `files/`. */
    private val save = "datastore/${SaveRepository.NAME}.preferences_pb"

    private fun parse(path: String): Element = DocumentBuilderFactory.newInstance()
        .apply { isNamespaceAware = true }
        .newDocumentBuilder()
        .parse(File("src/main/$path"))
        .documentElement

    private fun Element.children(): List<Element> =
        (0 until childNodes.length).map { childNodes.item(it) }.filterIsInstance<Element>()

    private fun Element.rules() = children().map { "${it.tagName} ${it.getAttribute("domain")} ${it.getAttribute("path")}" }

    @Test
    fun `en Android 12 o mas, la nube y el paso a otro movil solo llevan la partida`() {
        val root = parse("res/xml/data_extraction_rules.xml")
        assertEquals("data-extraction-rules", root.tagName)
        val sections = root.children()
        assertEquals(listOf("cloud-backup", "device-transfer"), sections.map { it.tagName })
        for (section in sections) {
            assertEquals(section.tagName, listOf("include file $save"), section.rules())
        }
    }

    @Test
    fun `en Android 8 a 11 la copia solo lleva la partida`() {
        val root = parse("res/xml/backup_rules.xml")
        assertEquals("full-backup-content", root.tagName)
        assertEquals(listOf("include file $save"), root.rules())
    }

    @Test
    fun `el manifiesto usa las dos reglas`() {
        val app = parse("AndroidManifest.xml").children().single { it.tagName == "application" }
        val android = "http://schemas.android.com/apk/res/android"
        assertEquals("true", app.getAttributeNS(android, "allowBackup"))
        assertEquals("@xml/data_extraction_rules", app.getAttributeNS(android, "dataExtractionRules"))
        assertEquals("@xml/backup_rules", app.getAttributeNS(android, "fullBackupContent"))
    }
}
