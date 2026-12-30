package com.nahfeld.ndef

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer

/**
 * Wi-Fi Simple Configuration has no value for WPA3. Write a WPA3 network as [WPA2]: phones that know WPA3
 * use the same password for it.
 */
enum class WifiSecurity(internal val authType: Int, internal val encryptionType: Int) {
    OPEN(0x0001, 0x0001),
    WPA(0x0002, 0x0004),
    WPA2(0x0020, 0x0008),
    WPA_WPA2(0x0022, 0x000C),

    /** WEP or enterprise. Only for reading. */
    OTHER(0, 0),
}

/** `application/vnd.wfa.wsc`: big-endian attributes, each with a two byte ID and a two byte length. */
internal object WifiCodec {
    const val MIME_TYPE = "application/vnd.wfa.wsc"

    private const val CREDENTIAL = 0x100E
    private const val NETWORK_INDEX = 0x1026
    private const val SSID = 0x1045
    private const val AUTH_TYPE = 0x1003
    private const val ENCRYPTION_TYPE = 0x100F
    private const val NETWORK_KEY = 0x1027
    private const val MAC_ADDRESS = 0x1020

    fun encode(wifi: NdefContent.Wifi): RawRecord {
        require(wifi.validSsid) { "SSID must have 1 to 32 bytes" }
        require(wifi.validPassword) { "Password does not fit the security type" }
        // Android rejects an open network that has a key.
        val key = if (wifi.security == WifiSecurity.OPEN) "" else wifi.password
        val credential = attribute(NETWORK_INDEX, byteArrayOf(1)) +
            attribute(SSID, wifi.ssid.toByteArray()) +
            attribute(AUTH_TYPE, short(wifi.security.authType)) +
            attribute(ENCRYPTION_TYPE, short(wifi.security.encryptionType)) +
            attribute(NETWORK_KEY, key.toByteArray()) +
            // Broadcast address: the credential is for any device.
            attribute(MAC_ADDRESS, ByteArray(6) { 0xFF.toByte() })
        return RawRecord(RawRecord.TNF_MIME, MIME_TYPE.toByteArray(), attribute(CREDENTIAL, credential))
    }

    /** Reads the first network. Returns null if there is none or if the data is damaged. */
    fun decode(payload: ByteArray): NdefContent.Wifi? {
        val credential = attributes(payload)?.get(CREDENTIAL)?.let { attributes(it) } ?: return null
        val ssid = credential[SSID] ?: return null
        val authType = credential[AUTH_TYPE]?.takeIf { it.size == 2 }?.let { ByteBuffer.wrap(it).short.toInt() }
        return NdefContent.Wifi(
            ssid = ssid.toString(Charsets.UTF_8),
            security = WifiSecurity.entries.firstOrNull { it.authType == authType } ?: WifiSecurity.OTHER,
            password = credential[NETWORK_KEY]?.toString(Charsets.UTF_8).orEmpty(),
        )
    }

    /** The first value of each attribute, or null if a length runs past the end. */
    private fun attributes(bytes: ByteArray): Map<Int, ByteArray>? {
        val input = ByteBuffer.wrap(bytes)
        val found = mutableMapOf<Int, ByteArray>()
        while (input.hasRemaining()) {
            if (input.remaining() < 4) return null
            val id = input.short.toInt() and 0xFFFF
            val length = input.short.toInt() and 0xFFFF
            if (length > input.remaining()) return null
            val value = ByteArray(length).also { input.get(it) }
            found.putIfAbsent(id, value)
        }
        return found
    }

    private fun attribute(id: Int, value: ByteArray): ByteArray = ByteArrayOutputStream().apply {
        write(short(id))
        write(short(value.size))
        write(value)
    }.toByteArray()

    private fun short(value: Int): ByteArray = byteArrayOf((value shr 8).toByte(), value.toByte())
}
