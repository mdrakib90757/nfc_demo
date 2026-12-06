package com.cardify.hcedemo

import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.cardemulation.HostApduService
import android.os.Bundle
import java.nio.charset.StandardCharsets
import kotlin.math.min

class CardifyHceService : HostApduService() {

    private enum class SelectedFile {
        NONE,
        CC,
        NDEF
    }

    private var selectedFile: SelectedFile = SelectedFile.NONE

    override fun processCommandApdu(commandApdu: ByteArray?, extras: Bundle?): ByteArray {
        if (commandApdu == null || commandApdu.size < 4) {
            return SW_UNKNOWN
        }

        return when {
            commandApdu.contentEquals(SELECT_NDEF_APP) -> {
                selectedFile = SelectedFile.NONE
                SW_OK
            }
            commandApdu.contentEquals(SELECT_CC_FILE) -> {
                selectedFile = SelectedFile.CC
                SW_OK
            }
            commandApdu.contentEquals(SELECT_NDEF_FILE) -> {
                selectedFile = SelectedFile.NDEF
                SW_OK
            }
            isReadBinary(commandApdu) -> handleReadBinary(commandApdu)
            else -> SW_FILE_NOT_FOUND
        }
    }

    override fun onDeactivated(reason: Int) {
        selectedFile = SelectedFile.NONE
    }

    private fun isReadBinary(apdu: ByteArray): Boolean {
        return apdu.size >= 5 && apdu[0] == 0x00.toByte() && apdu[1] == 0xB0.toByte()
    }

    private fun handleReadBinary(apdu: ByteArray): ByteArray {
        val offset = ((apdu[2].toInt() and 0xFF) shl 8) or (apdu[3].toInt() and 0xFF)
        val rawLe = apdu[4].toInt() and 0xFF
        val le = if (rawLe == 0) 256 else rawLe

        val sourceBytes = when (selectedFile) {
            SelectedFile.CC -> CC_FILE
            SelectedFile.NDEF -> buildNdefFileBytes()
            SelectedFile.NONE -> return SW_FILE_NOT_FOUND
        }

        if (offset >= sourceBytes.size) {
            return SW_OK
        }

        val end = min(offset + le, sourceBytes.size)
        val slice = sourceBytes.copyOfRange(offset, end)
        return slice + SW_OK
    }

    internal fun buildNdefFileBytes(): ByteArray {
        val prefs = CardifyPrefs(applicationContext)
        val record = when (prefs.getMode()) {
            NfcMode.URL -> NdefRecord.createUri(prefs.getUrl())
            NfcMode.VCARD -> NdefRecord.createMime(
                "text/vcard",
                prefs.getVCardProfile().toVCard3String().toByteArray(StandardCharsets.UTF_8)
            )
        }
        val ndefMessage = NdefMessage(arrayOf(record))
        val payload = ndefMessage.toByteArray()
        val lengthBytes = byteArrayOf(
            ((payload.size shr 8) and 0xFF).toByte(),
            (payload.size and 0xFF).toByte()
        )
        return lengthBytes + payload
    }

    companion object {
        val SW_OK = byteArrayOf(0x90.toByte(), 0x00.toByte())
        val SW_FILE_NOT_FOUND = byteArrayOf(0x6A.toByte(), 0x82.toByte())
        val SW_UNKNOWN = byteArrayOf(0x6F.toByte(), 0x00.toByte())

        val SELECT_NDEF_APP = byteArrayOf(
            0x00, 0xA4.toByte(), 0x04, 0x00, 0x07,
            0xD2.toByte(), 0x76, 0x00, 0x00, 0x85.toByte(), 0x01, 0x01,
            0x00
        )

        val SELECT_CC_FILE = byteArrayOf(
            0x00, 0xA4.toByte(), 0x00, 0x0C, 0x02,
            0xE1.toByte(), 0x03
        )

        val SELECT_NDEF_FILE = byteArrayOf(
            0x00, 0xA4.toByte(), 0x00, 0x0C, 0x02,
            0xE1.toByte(), 0x04
        )

        // 15-byte Capability Container (CC) with max NDEF size = 0x0400 (1024 bytes)
        val CC_FILE = byteArrayOf(
            0x00, 0x0F, // CCLEN = 15 bytes
            0x20,       // Mapping Version 2.0
            0x00, 0x3B, // MLe = 59 bytes
            0x00, 0x34, // MLc = 52 bytes
            0x04,       // T = NDEF File Control TLV
            0x06,       // L = 6 bytes
            0xE1.toByte(), 0x04, // NDEF File ID
            0x04, 0x00, // Max NDEF size = 1024 bytes (0x0400)
            0x00,       // Read access = free
            0xFF.toByte() // Write access = denied (read-only)
        )
    }
}
