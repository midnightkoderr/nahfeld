package com.nahfeld.write

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SharedTextTest {
    @Test
    fun linksStayLinks() {
        assertEquals(RecordDraft.Link("https://example.com/a"), draftOfShared(" https://example.com/a\n"))
        assertEquals(RecordDraft.Link("tel:123"), draftOfShared("tel:123"))
    }

    @Test
    fun everythingElseIsText() {
        assertEquals(RecordDraft.PlainText("Note:this"), draftOfShared("Note:this"))
        assertEquals(RecordDraft.PlainText("Look https://example.com"), draftOfShared("Look https://example.com"))
    }

    @Test
    fun blankIsIgnored() {
        assertNull(draftOfShared("  "))
    }
}
