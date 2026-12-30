package com.nahfeld.nfc

import org.junit.Assert.assertEquals
import org.junit.Test

class ChipDetectorTest {
    private fun type2(version: String?, ultralightC: Boolean = false) =
        ChipDetector.detect(listOf("NfcA"), sak = 0, version = version?.hexToBytes(), ultralightC = ultralightC)

    @Test
    fun ntagVariants() {
        assertEquals(ChipType.NTAG213, type2("0004040201000F03"))
        assertEquals(ChipType.NTAG215, type2("0004040201001103"))
        assertEquals(ChipType.NTAG216, type2("0004040201001303"))
        assertEquals(ChipType.NTAG_I2C_1K, type2("0004040502011303"))
    }

    @Test
    fun ultralightVariants() {
        assertEquals(ChipType.ULTRALIGHT_EV1_48, type2("0004030101000B03"))
        assertEquals(ChipType.ULTRALIGHT_EV1_128, type2("0004030101000E03"))
        assertEquals(ChipType.ULTRALIGHT_C, type2(null, ultralightC = true))
        assertEquals(ChipType.ULTRALIGHT, type2(null))
    }

    @Test
    fun unknownVendorOrShortAnswerIsGeneric() {
        assertEquals(ChipType.ULTRALIGHT, type2("0053040201000F03"))
        assertEquals(ChipType.ULTRALIGHT, type2("00"))
    }

    @Test
    fun classicBySak() {
        assertEquals(ChipType.CLASSIC_1K, ChipDetector.detect(listOf("NfcA"), sak = 0x08))
        assertEquals(ChipType.CLASSIC_4K, ChipDetector.detect(listOf("NfcA"), sak = 0x18))
    }

    @Test
    fun desfireNeedsItsVersionAnswer() {
        val techs = listOf("NfcA", "IsoDep")
        val answer = "0401010100180591AF".hexToBytes()
        assertEquals(ChipType.DESFIRE, ChipDetector.detect(techs, sak = 0x20, desfireVersion = answer))
        assertEquals(ChipType.ISO_DEP_A, ChipDetector.detect(techs, sak = 0x20))
    }

    @Test
    fun otherTechnologies() {
        assertEquals(ChipType.FELICA, ChipDetector.detect(listOf("NfcF")))
        assertEquals(ChipType.ISO_15693, ChipDetector.detect(listOf("NfcV")))
        assertEquals(ChipType.ISO_B, ChipDetector.detect(listOf("NfcB", "IsoDep")))
    }
}
