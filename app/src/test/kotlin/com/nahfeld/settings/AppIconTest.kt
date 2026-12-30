package com.nahfeld.settings

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Test
import org.w3c.dom.Element

class AppIconTest {
    /** Alias name to its enabled state. A mismatch would crash the picker or hide the app. */
    private val aliases = DocumentBuilderFactory.newInstance().newDocumentBuilder()
        .parse(File("src/main/AndroidManifest.xml"))
        .getElementsByTagName("activity-alias")
        .let { nodes -> List(nodes.length) { nodes.item(it) as Element } }
        .associate { "com.nahfeld" + it.getAttribute("android:name") to it.getAttribute("android:enabled").toBoolean() }

    @Test
    fun everyIconHasAnAlias() = assertEquals(AppIcon.entries.map { it.alias }.toSet(), aliases.keys)

    @Test
    fun onlyTheDefaultStartsEnabled() =
        assertEquals(listOf(AppIcon.DEFAULT.alias), aliases.filterValues { it }.keys.toList())
}
