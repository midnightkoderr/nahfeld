package com.nahfeld.automation

import com.nahfeld.ndef.NdefMessageCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AutomationTriggerTest {
    @Test
    fun tagLeadsBackToTheKey() {
        val key = AutomationTrigger.newKey()
        assertTrue(AutomationTrigger.isKey(key))
        val record = NdefMessageCodec.decode(AutomationTrigger.message(key)).single()
        assertEquals(AutomationTrigger.MIME_TYPE, record.typeName)
        assertEquals(key, AutomationTrigger.keyOf(record.payload))
    }

    @Test
    fun otherPayloadsHaveNoKey() {
        assertNull(AutomationTrigger.keyOf(ByteArray(0)))
        assertNull(AutomationTrigger.keyOf(ByteArray(9)))
        assertNull(AutomationTrigger.keyOf(byteArrayOf(1, 2, 3)))
    }

    @Test
    fun draftKeepsEntriesApart() {
        var draft = AutomationDraft(name = "Desk")
        assertNotEquals(true, draft.complete)
        draft = draft.add(Action.OpenApp("com.a")).add(Action.StartTimer(60))
        val timer = draft.entries[1].id
        draft = draft.moveUp(timer).remove(draft.entries[0].id).add(Action.SetAlarm())
        assertEquals(listOf(Action.StartTimer(60), Action.SetAlarm()), draft.entries.map { it.action })
        assertEquals(2, draft.entries.map { it.id }.distinct().size)
        assertTrue(draft.complete)

        val loaded = AutomationDraft.of(draft.toEntity())
        assertEquals(draft.key, loaded.key)
        assertEquals(draft.entries.map { it.action }, loaded.entries.map { it.action })
        assertEquals(2, loaded.add(Action.OpenApp()).entries.last().id)
    }
}
