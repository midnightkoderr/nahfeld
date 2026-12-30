package com.nahfeld.nfc

/** Identifies a chip from what the tag answered. Technologies are simple names such as "NfcA". */
object ChipDetector {
    private const val VENDOR_NXP = 0x04
    private const val PRODUCT_DESFIRE = 0x01
    private const val PRODUCT_ULTRALIGHT = 0x03
    private const val PRODUCT_NTAG = 0x04
    private const val SUBTYPE_I2C = 0x05

    /**
     * @param version the 8 byte answer to GET_VERSION of a type 2 tag, or null if it has none
     * @param ultralightC whether the tag answered the Ultralight C authentication command
     * @param desfireVersion the answer to DESFire GetVersion, including the status bytes
     */
    fun detect(
        techs: Collection<String>,
        sak: Int? = null,
        version: ByteArray? = null,
        ultralightC: Boolean = false,
        desfireVersion: ByteArray? = null,
    ): ChipType = when {
        "NfcA" in techs -> detectA(techs, sak, version, ultralightC, desfireVersion)
        "NfcB" in techs -> ChipType.ISO_B
        "NfcF" in techs -> ChipType.FELICA
        "NfcV" in techs -> ChipType.ISO_15693
        else -> ChipType.UNKNOWN
    }

    private fun detectA(
        techs: Collection<String>,
        sak: Int?,
        version: ByteArray?,
        ultralightC: Boolean,
        desfireVersion: ByteArray?,
    ): ChipType = when (sak) {
        0x00 -> fromVersion(version) ?: if (ultralightC) ChipType.ULTRALIGHT_C else ChipType.ULTRALIGHT
        0x09 -> ChipType.CLASSIC_MINI
        0x08, 0x28, 0x88 -> ChipType.CLASSIC_1K
        0x19 -> ChipType.CLASSIC_2K
        0x18, 0x38 -> ChipType.CLASSIC_4K
        else -> when {
            isDesfire(desfireVersion) -> ChipType.DESFIRE
            "IsoDep" in techs -> ChipType.ISO_DEP_A
            else -> ChipType.UNKNOWN
        }
    }

    private fun fromVersion(version: ByteArray?): ChipType? {
        if (version == null || version.size != 8 || version[1].toInt() != VENDOR_NXP) return null
        val subtype = version[3].toInt()
        val storage = version[6].toInt()
        return when (version[2].toInt()) {
            PRODUCT_NTAG -> when (storage) {
                0x0B -> ChipType.NTAG210
                0x0E -> ChipType.NTAG212
                0x0F -> ChipType.NTAG213
                0x11 -> ChipType.NTAG215
                0x13 -> if (subtype == SUBTYPE_I2C) ChipType.NTAG_I2C_1K else ChipType.NTAG216
                0x15 -> ChipType.NTAG_I2C_2K
                else -> null
            }
            PRODUCT_ULTRALIGHT -> when (storage) {
                0x0B -> ChipType.ULTRALIGHT_EV1_48
                0x0E -> ChipType.ULTRALIGHT_EV1_128
                else -> null
            }
            else -> null
        }
    }

    /** A first GetVersion frame: 7 bytes of hardware data, then status 91 AF ("more to come"). */
    private fun isDesfire(answer: ByteArray?): Boolean =
        answer != null && answer.size == 9 &&
            answer[0].toInt() == VENDOR_NXP && answer[1].toInt() == PRODUCT_DESFIRE &&
            answer[7] == 0x91.toByte() && answer[8] == 0xAF.toByte()
}
