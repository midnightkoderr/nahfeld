package com.nahfeld.write

import com.nahfeld.ndef.NdefContent
import com.nahfeld.ndef.NdefMessageCodec
import com.nahfeld.ndef.WifiSecurity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class RecordDraftTest {
    @Test
    fun linkNeedsSchemeAndRest() {
        assertNull(RecordDraft.Link("").content)
        assertNull(RecordDraft.Link("example.com").content)
        assertNull(RecordDraft.Link("https://").content)
        assertNull(RecordDraft.Link("upi://pay?").content)
        assertEquals(NdefContent.Uri("tel:123"), RecordDraft.Link(" tel:123 ").content)
    }

    @Test
    fun prefixReplacesPrefix() {
        assertEquals("https://example.com", applyUriPrefix("example.com", "https://"))
        assertEquals("https://example.com", applyUriPrefix("http://example.com", "https://"))
        assertEquals("tel:123", applyUriPrefix("mailto:123", "tel:"))
        assertEquals("geo:", applyUriPrefix("", "geo:"))
    }

    @Test
    fun textNeedsTextAndLanguage() {
        assertNull(RecordDraft.PlainText("").content)
        assertNull(RecordDraft.PlainText("Hi", language = "").content)
        assertEquals(NdefContent.Text("Hi", "de", true), RecordDraft.PlainText("Hi", "de ", true).content)
    }

    @Test
    fun wifiChecksPassword() {
        assertNull(RecordDraft.Wifi("Home", password = "short").content)
        assertNull(RecordDraft.Wifi("", password = "longenough").content)
        assertNotNull(RecordDraft.Wifi("Home", password = "longenough").content)
        assertNotNull(RecordDraft.Wifi("Cafe", WifiSecurity.OPEN).content)
    }

    @Test
    fun contactLeavesOutEmptyFields() {
        assertNull(RecordDraft.Contact(phone = "1").content)
        assertEquals(NdefContent.Contact("Ada"), RecordDraft.Contact("Ada", phone = " ").content)
    }

    @Test
    fun appNeedsPackageName() {
        assertNull(RecordDraft.App("firefox").content)
        assertEquals(NdefContent.App("org.mozilla.firefox"), RecordDraft.App("org.mozilla.firefox").content)
    }

    @Test
    fun automationNeedsKey() {
        assertNull(RecordDraft.Automation().content)
        assertNotNull(RecordDraft.Automation("0011223344556677").content)
    }

    @Test
    fun messageHoldsAllRecordsInOrder() {
        val message = messageOf(listOf(RecordDraft.Link("https://example.com"), RecordDraft.App("com.example")))!!
        assertEquals(listOf("U", "android.com:pkg"), NdefMessageCodec.decode(message).map { it.typeName })
    }

    @Test
    fun noMessageWhileIncomplete() {
        assertNull(messageOf(emptyList()))
        assertNull(messageOf(listOf(RecordDraft.Link("https://example.com"), RecordDraft.App())))
    }
}
