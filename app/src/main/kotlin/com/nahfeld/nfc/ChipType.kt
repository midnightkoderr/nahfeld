package com.nahfeld.nfc

enum class ChipFamily { TYPE2, CLASSIC, DESFIRE, OTHER }

/** [pages] is the total page count of a type 2 chip, or null if it has to be found by reading. */
enum class ChipType(val label: String, val family: ChipFamily, val pages: Int? = null) {
    NTAG210("NXP NTAG210", ChipFamily.TYPE2, 20),
    NTAG212("NXP NTAG212", ChipFamily.TYPE2, 41),
    NTAG213("NXP NTAG213", ChipFamily.TYPE2, 45),
    NTAG215("NXP NTAG215", ChipFamily.TYPE2, 135),
    NTAG216("NXP NTAG216", ChipFamily.TYPE2, 231),
    NTAG_I2C_1K("NXP NTAG I2C 1K", ChipFamily.TYPE2),
    NTAG_I2C_2K("NXP NTAG I2C 2K", ChipFamily.TYPE2),
    ULTRALIGHT("MIFARE Ultralight or compatible", ChipFamily.TYPE2),
    ULTRALIGHT_C("MIFARE Ultralight C", ChipFamily.TYPE2, 48),
    ULTRALIGHT_EV1_48("MIFARE Ultralight EV1 (48 bytes)", ChipFamily.TYPE2, 20),
    ULTRALIGHT_EV1_128("MIFARE Ultralight EV1 (128 bytes)", ChipFamily.TYPE2, 41),
    CLASSIC_MINI("MIFARE Classic Mini", ChipFamily.CLASSIC),
    CLASSIC_1K("MIFARE Classic 1K", ChipFamily.CLASSIC),
    CLASSIC_2K("MIFARE Classic 2K", ChipFamily.CLASSIC),
    CLASSIC_4K("MIFARE Classic 4K", ChipFamily.CLASSIC),
    DESFIRE("MIFARE DESFire", ChipFamily.DESFIRE),
    ISO_DEP_A("ISO 14443-4 (type A)", ChipFamily.OTHER),
    ISO_B("ISO 14443 (type B)", ChipFamily.OTHER),
    FELICA("FeliCa", ChipFamily.OTHER),
    ISO_15693("ISO 15693", ChipFamily.OTHER),
    UNKNOWN("Unknown tag", ChipFamily.OTHER),
}
