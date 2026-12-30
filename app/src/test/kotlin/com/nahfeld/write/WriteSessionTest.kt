package com.nahfeld.write

import com.nahfeld.nfc.WriteResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WriteSessionTest {
    @Test
    fun singleWriteStopsAfterSuccess() {
        val session = WriteSession(1, WriteOperation.Erase)
        assertTrue(session.after("A", WriteResult.TagLost).armed)
        assertFalse(session.after("A", WriteResult.Success).armed)
    }

    @Test
    fun continuousWriteCountsTags() {
        val session = WriteSession(1, WriteOperation.Erase, continuous = true)
            .after("A", WriteResult.Success)
            .after("B", WriteResult.ReadOnly)
            .after("C", WriteResult.Success)
        assertTrue(session.armed)
        assertEquals(2, session.count)
        assertEquals(setOf("A", "C"), session.written)
    }

    @Test
    fun lockNeverContinues() {
        val session = WriteSession(1, WriteOperation.Lock, continuous = true)
        assertFalse(session.canContinue)
        assertFalse(session.after("A", WriteResult.Success).armed)
    }
}
